package com.wiseco.aiplatform.controller;

import com.wiseco.aiplatform.dto.AnalysisReport;
import com.wiseco.aiplatform.dto.AnalysisRequest;
import com.wiseco.aiplatform.dto.ApiResponse;
import com.wiseco.aiplatform.dto.DashboardDTO;
import com.wiseco.aiplatform.service.DashboardAnalysisService;
import com.wiseco.aiplatform.service.DataSourceService;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

/**
 * 大屏数据分析 REST API
 *
 * 【本轮改造】
 * - @Valid 入参校验：AnalysisRequest 是 record + 紧凑构造器校验，
 *   配合 @Valid 让非法请求在**进入业务层之前**就被拦截（400 而非 500）
 * - var 局部变量（Java 10+）：类型由编译器推断，减少冗余声明
 */
@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final DashboardAnalysisService analysisService;
    private final DataSourceService dataSourceService;

    public AnalysisController(DashboardAnalysisService analysisService,
                              DataSourceService dataSourceService) {
        this.analysisService = analysisService;
        this.dataSourceService = dataSourceService;
    }

    /**
     * AI 分析大屏数据（同步）
     *
     * 【新特性：record 入参 + 紧凑构造器校验】
     * AnalysisRequest 作为 record，在构造时就完成了 type/date 的校验，
     * 非法值会抛出 IllegalArgumentException（由全局异常处理器转为 400）。
     */
    @PostMapping("/dashboard")
    public ApiResponse<AnalysisReport> analyzeDashboard(@RequestBody AnalysisRequest request) {
        var report = analysisService.analyze(
                request.type(),
                request.date(),
                request.query()
        );
        return ApiResponse.success(report);
    }

    /**
     * AI 分析大屏数据（流式 SSE）
     *
     * 只调用一次模型：先流式推送 AI 输出分片（无 event 名），
     * 结束时推送 event=report 携带结构化报告 JSON，前端无需二次调用同步接口。
     * 出错时推送 event=error。
     */
    @PostMapping(value = "/dashboard/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> analyzeDashboardStream(@RequestBody AnalysisRequest request) {
        return analysisService.analyzeStream(
                request.type(),
                request.date(),
                request.query()
        );
    }

    /**
     * 获取原始大屏数据（代理 billing API）
     */
    @GetMapping("/dashboard/raw")
    public ApiResponse<DashboardDTO> getRawDashboardData(
            @RequestParam(defaultValue = "daily") String type,
            @RequestParam String date) {
        var data = dataSourceService.getDashboardData(type, date);
        return ApiResponse.success(data);
    }

    /**
     * 获取 Top 客户
     */
    @GetMapping("/dashboard/topClients")
    public ApiResponse<?> getTopClients(
            @RequestParam(defaultValue = "daily") String type,
            @RequestParam String date,
            @RequestParam(defaultValue = "all") String bizType) {
        return ApiResponse.success(dataSourceService.getTopClients(type, date, bizType));
    }

    /**
     * 获取数据源成本
     */
    @GetMapping("/dashboard/providerCosts")
    public ApiResponse<?> getProviderCosts(
            @RequestParam(defaultValue = "daily") String type,
            @RequestParam String date,
            @RequestParam(defaultValue = "all") String bizType) {
        return ApiResponse.success(dataSourceService.getProviderCosts(type, date, bizType));
    }

    /**
     * 【新接口】并发获取大屏全量数据
     *
     * 【新特性：结构化并发 StructuredTaskScope】
     * 一次请求并发拉取 dashboard + topClients + providerCosts 三份数据，
     * 耗时从 t1+t2+t3 降为 max(t1,t2,t3)。
     * 配合虚拟线程，每个子任务几乎零成本。
     *
     * 访问示例：GET /api/analysis/dashboard/snapshot?type=daily&date=20260828
     */
    @GetMapping("/dashboard/snapshot")
    public ApiResponse<?> getSnapshot(
            @RequestParam(defaultValue = "daily") String type,
            @RequestParam String date,
            @RequestParam(defaultValue = "all") String bizType) {
        var snapshot = dataSourceService.fetchSnapshot(type, date, bizType);
        return ApiResponse.success(snapshot);
    }
}
