package com.wiseco.aiplatform.service;

import com.wiseco.aiplatform.client.BillingApiClient;
import com.wiseco.aiplatform.config.AnalysisProperties;
import com.wiseco.aiplatform.dto.AnalysisReport;
import com.wiseco.aiplatform.dto.DashboardDTO;
import com.wiseco.aiplatform.repository.AnalysisHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 大屏数据 AI 分析服务
 *
 * 核心流程：
 * 1. 获取数据（当前：HTTP → Billing API；未来：直连数据库）
 * P1. 通过 AnalysisPromptTemplate 构建结构化数据 Prompt
 * P0+P2. 通过 ChatClient（含 defaultSystem + Advisor）发送给 AI
 * P3. 分析结果保存到 HistoryRepository，下次分析自动注入上期结论
 * 4. 解析 AI 返回的结构化分析报告
 *
 * 【本轮现代化改造】
 * - record 字段访问：`kpi.getBilledCount()` → `kpi.billedCount()`
 * - `String.format` → `String.formatted`（实例方法，链式可读）
 * - `String.trim` → `String.strip`（Unicode 感知，trim 只处理 ASCII 空白）
 * - 引入 Optional 处理可能为空的趋势数据
 * - 配置从 @Value 改为 AnalysisProperties record 注入
 */
@Service
public class DashboardAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(DashboardAnalysisService.class);

    private final BillingApiClient billingApiClient;
    private final ChatClient chatClient;
    private final AnalysisPromptTemplate promptTemplate;
    private final AnalysisHistoryRepository historyRepository;
    private final ObjectMapper objectMapper;
    private final AnalysisProperties analysisProperties;

    public DashboardAnalysisService(BillingApiClient billingApiClient,
                                    ChatClient chatClient,
                                    AnalysisPromptTemplate promptTemplate,
                                    AnalysisHistoryRepository historyRepository,
                                    ObjectMapper objectMapper,
                                    AnalysisProperties analysisProperties) {
        this.billingApiClient = billingApiClient;
        this.chatClient = chatClient;
        this.promptTemplate = promptTemplate;
        this.historyRepository = historyRepository;
        this.objectMapper = objectMapper;
        this.analysisProperties = analysisProperties;
    }

    /**
     * 分析大屏数据，返回结构化报告
     */
    public AnalysisReport analyze(String type, String date, String query) {
        // 1. 获取原始数据
        DashboardDTO dashboardData = billingApiClient.getDashboardData(type, date);

        // 2. 构建数据摘要
        var summary = buildSummary(type, date, dashboardData);

        // P3: 加载上期分析历史，用于跨期对比
        var lastReport = historyRepository.loadLast(type, date);

        // P1: 使用模板构建数据 Prompt（系统指令由 SpringAiConfig 的 defaultSystem 注入）
        var effectiveQuery = query != null ? query : analysisProperties.defaultQuery();
        var dataPrompt = promptTemplate.createDataPrompt(summary, effectiveQuery, lastReport);
        log.info("发送 AI 分析请求，数据范围: {} {}, 含上期参考: {}", type, date, lastReport != null ? "是" : "否");

        // P0+P2: 通过 ChatClient 调用（defaultSystem + Advisor 自动注入）
        var aiResponse = chatClient.prompt()
                .user(dataPrompt)
                .call()
                .content();

        log.info("AI 分析完成，响应长度: {} 字符", aiResponse != null ? aiResponse.length() : 0);

        // 4. 构建报告
        var report = buildReport(summary, aiResponse);

        // P3: 保存本次分析结果到历史
        historyRepository.save(type, date, report);

        return report;
    }

    /**
     * 流式分析大屏数据（SSE）
     *
     * 只调用一次模型：流式转发 AI 输出的同时累积全文，流结束后就地构建结构化报告，
     * 并以名为 "report" 的 SSE 事件追加返回。前端无需再调同步接口，避免重复推理。
     *
     * 事件序列：
     *   data: <AI 输出分片>   （多次，无 event 名）
     *   event: report
     *   data: {结构化报告 JSON}（最后一次）
     */
    public Flux<ServerSentEvent<String>> analyzeStream(String type, String date, String query) {
        // 整体用 defer 包裹：数据获取阶段的异常也能以 SSE error 事件返回，
        // 否则（在流外同步抛出）会退化成 HTTP 500，前端无法给出可读提示。
        return Flux.defer(() -> {
            var dashboardData = billingApiClient.getDashboardData(type, date);
            var summary = buildSummary(type, date, dashboardData);

            var lastReport = historyRepository.loadLast(type, date);
            var effectiveQuery = query != null ? query : analysisProperties.defaultQuery();
            var dataPrompt = promptTemplate.createDataPrompt(summary, effectiveQuery, lastReport);
            log.info("发送 AI 流式分析请求，数据范围: {} {}, 含上期参考: {}", type, date, lastReport != null ? "是" : "否");

            // 累积全文，用于流结束后解析结构化报告（单订阅，串行流保证线程安全）
            var fullText = new StringBuilder();

            var contentFlux = chatClient.prompt()
                    .user(dataPrompt)
                    .stream()
                    .content()
                    .doOnNext(fullText::append)
                    .map(chunk -> ServerSentEvent.<String>builder().data(chunk).build());

            // 流正常结束后：构建报告 → 保存历史 → 追加 report 事件
            var reportFlux = Flux.<ServerSentEvent<String>>defer(() -> {
                var aiResponse = fullText.toString();
                var report = buildReport(summary, aiResponse);
                historyRepository.save(type, date, report);

                String json;
                try {
                    json = objectMapper.writeValueAsString(report);
                } catch (Exception e) {
                    log.error("序列化流式分析报告失败，前端将仅展示原文", e);
                    json = "{\"error\":\"报告序列化失败\"}";
                }
                log.info("AI 流式分析完成，响应长度: {} 字符", aiResponse.length());
                return Flux.just(ServerSentEvent.<String>builder()
                        .event("report")
                        .data(json)
                        .build());
            });

            return contentFlux.concatWith(reportFlux);
        }).onErrorResume(e -> {
            log.error("AI 流式分析失败: type={}, date={}", type, date, e);
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("AI 分析失败: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()))
                    .build());
        });
    }

    /**
     * 构建数据摘要
     *
     * 【新特性：Optional 链式处理】
     * 趋势数据可能为 null（billing 未返回），用 Optional.ofNullable 包裹后
     * 链式 map/filter，避免 if (x != null) 的嵌套。
     *
     * 【新特性：String.formatted】
     * Java 15 引入的实例方法，`"模板".formatted(args)` 等价于 `String.format("模板", args)`，
     * 但链式调用更符合直觉，且在多行拼接时可读性更好。
     *
     * 【新特性：String.strip】
     * Java 11 引入，与 trim() 的区别：strip() 基于 Unicode 标准判断空白字符
     * （能正确处理中文全角空格等），trim() 只处理 ASCII <= U+0020 的字符。
     */
    private AnalysisReport.DashboardDataSummary buildSummary(String type, String date, DashboardDTO data) {
        var kpi = data.kpi();
        var trend = data.trend();

        // 数据范围
        var period = "monthly".equals(type) ? "月份: " + date : "日期: " + date;

        // KPI 摘要
        var totalBilledAmt = formatAmt(kpi.billedAmt());
        var totalCostAmt = formatAmt(kpi.costAmt());
        var hitRate = formatPercent(kpi.hitRate());
        var billedChangeRate = formatPercent(kpi.billedChg());

        // 趋势摘要（普惠分 vs 洞见）—— Optional 处理 null
        var trendSummary = Optional.ofNullable(trend);
        var puhuiSummary = trendSummary
                .map(t -> "普惠分: 计费量 %d, 成本量 %d, 占比 %.1f%%".formatted(
                        sumOf(t.puhuiBilled()), sumOf(t.puhuiCost()), ratioOf(t.puhuiBilled(), t.djBilled())))
                .orElse(null);
        var djSummary = trendSummary
                .map(t -> "洞见: 计费量 %d, 成本量 %d, 占比 %.1f%%".formatted(
                        sumOf(t.djBilled()), sumOf(t.djCost()), ratioOf(t.djBilled(), t.puhuiBilled())))
                .orElse(null);

        // Top 客户摘要
        var topClientSummary = Optional.ofNullable(data.topClients())
                .filter(list -> !list.isEmpty())
                .map(list -> "Top 5 客户: " + list.stream()
                        .limit(5)
                        .map(c -> "%s(%s) - 计费量:%d, 金额:%s".formatted(
                                c.clientName(), c.bizType(), c.billedCount(), formatAmt(c.billedAmt())))
                        .collect(Collectors.joining("; ")))
                .orElse(null);

        // 数据源成本摘要
        var providerCostSummary = Optional.ofNullable(data.providerCosts())
                .filter(list -> !list.isEmpty())
                .map(list -> "Top 5 数据源: " + list.stream()
                        .limit(5)
                        .map(c -> "%s(%s) - 成本量:%d, 金额:%s".formatted(
                                c.providerName(), c.bizType(), c.costCount(), formatAmt(c.costAmt())))
                        .collect(Collectors.joining("; ")))
                .orElse(null);

        return new AnalysisReport.DashboardDataSummary(
                period,
                kpi.billedCount(),
                totalBilledAmt,
                kpi.costCount(),
                totalCostAmt,
                kpi.totalCount(),
                kpi.hitCount(),
                hitRate,
                kpi.activeClients(),
                kpi.newClients(),
                billedChangeRate,
                puhuiSummary,
                djSummary,
                topClientSummary,
                providerCostSummary);
    }

    /**
     * 构建结构化报告
     */
    private AnalysisReport buildReport(AnalysisReport.DashboardDataSummary summary, String aiResponse) {
        var insights = aiResponse != null ? extractSection(aiResponse, "【关键发现】", "【异常预警】") : List.<String>of();
        var anomalies = aiResponse != null ? extractSection(aiResponse, "【异常预警】", "【改进建议】") : List.<String>of();
        var suggestions = aiResponse != null ? extractSection(aiResponse, "【改进建议】", "【详细分析】") : List.<String>of();

        return new AnalysisReport(
                summary,
                aiResponse,
                insights,
                anomalies,
                suggestions,
                summary.period());
    }

    /**
     * 从 AI 响应中提取指定 section 的内容
     *
     * 【新特性：String.strip() + Arrays.stream】
     */
    private List<String> extractSection(String text, String startMarker, String endMarker) {
        int start = text.indexOf(startMarker);
        if (start < 0) return Collections.emptyList();

        start += startMarker.length();
        int end = text.indexOf(endMarker, start);
        if (end < 0) end = text.length();

        var section = text.substring(start, end).strip();
        return Arrays.stream(section.split("\n"))
                .map(String::strip)          // strip() 而非 trim()：Unicode 感知
                .filter(s -> !s.isEmpty() && !s.startsWith("【"))
                .collect(Collectors.toList());
    }

    /** 求和，null 安全 */
    private long sumOf(List<Long> values) {
        return values == null ? 0L : values.stream().mapToLong(Long::longValue).sum();
    }

    /** 计算 numerator 在 (numerator + other) 中的占比 */
    private double ratioOf(List<Long> numerator, List<Long> other) {
        long a = sumOf(numerator);
        long b = sumOf(other);
        return (a + b) > 0 ? (a * 100.0 / (a + b)) : 0;
    }

    private String formatAmt(BigDecimal amt) {
        if (amt == null) return "0";
        return amt.setScale(2, RoundingMode.HALF_UP).toString();
    }

    private String formatPercent(double value) {
        return "%.2f%%".formatted(value * 100);
    }
}
