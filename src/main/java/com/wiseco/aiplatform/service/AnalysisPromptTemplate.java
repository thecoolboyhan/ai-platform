package com.wiseco.aiplatform.service;

import com.wiseco.aiplatform.dto.AnalysisReport;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * AI 分析 Prompt 模板
 *
 * P1: 将数据摘要构建为结构化的 Prompt 文本
 * 模板化后，数据字段不遗漏，修改模板不改 Service 业务逻辑
 *
 * 【新特性：文本块 Text Block（Java 15 正式特性）】
 * 改造前：20 次 sb.append(String.format(...))，每行都要手动加 \n，
 *         引号要转义，可读性很差，改一个字段要对着行号找半天。
 * 改造后：一个文本块搞定，所见即所得，和最终发给 AI 的内容完全一致。
 *
 * 【学习要点】
 * - 文本块用 """ 开始，""" 结束；结尾的 """ 位置决定**末尾是否保留换行**
 * - 文本块会自动去掉每行开头的公共缩进（ incidental whitespace ），
 *   因此缩进对齐代码即可，不会影响输出内容
 * - 文本块 + `formatted()` 实例方法（Java 15）是绝配：
 *   `"""...%s...""".formatted(args)` 比 `String.format("""...""", args)` 更顺
 * - 文本块中若要保留尾部空格或换行，可用 `\s` 转义（Java 15 新增转义序列）
 *
 * 【新特性：Optional 处理可空集合】
 * lastReport 及其 insights/anomalies 可能为 null，用 Optional 链式取值，
 * 避免三层嵌套的 if (x != null)。
 */
@Component
public class AnalysisPromptTemplate {

    /**
     * 构建数据 Prompt（不含系统指令，系统指令由 SpringAiConfig 的 defaultSystem 注入）
     *
     * @param summary    数据摘要
     * @param userQuery  用户自定义问题（可选）
     * @param lastReport 上期分析报告（可选，用于对比分析）
     * @return 格式化后的数据 Prompt
     */
    public String createDataPrompt(AnalysisReport.DashboardDataSummary summary,
                                   String userQuery,
                                   AnalysisReport lastReport) {

        // 文本块主干：数据摘要部分
        var base = """
                ## 数据摘要
                - 数据范围: %s
                - 总收入计费量: %d | 收入金额: %s元
                - 总成本计费量: %d | 成本金额: %s元
                - 总调用量: %d | 查得量: %d | 查得率: %s
                - 活跃客户数: %d | 新增客户: %d
                - 计费量环比变化: %s

                ## 业务分类拆分
                - %s
                - %s

                ## 客户排名
                %s

                ## 数据源成本
                %s

                ## 分析要求
                %s
                """.formatted(
                summary.period(),
                summary.totalBilledCount(), summary.totalBilledAmt(),
                summary.totalCostCount(), summary.totalCostAmt(),
                summary.totalCount(), summary.hitCount(), summary.hitRate(),
                summary.activeClients(), summary.newClients(),
                summary.billedChangeRate(),
                summary.puhuiTrendSummary() != null ? summary.puhuiTrendSummary() : "普惠分数据: 无",
                summary.djTrendSummary() != null ? summary.djTrendSummary() : "洞见数据: 无",
                summary.topClientSummary() != null ? summary.topClientSummary() : "客户数据: 无",
                summary.providerCostSummary() != null ? summary.providerCostSummary() : "成本数据: 无",
                userQuery != null ? userQuery : "请分析这份经营数据，指出关键发现、异常点和改进建议。"
        );

        // 上期分析参考：用 Optional 避免 null 判断嵌套
        var lastSection = java.util.Optional.ofNullable(lastReport)
                .map(AnalysisReport::insights)
                .filter(list -> !list.isEmpty())
                .map(insights -> {
                    var sb = new StringBuilder("\n## 上期分析参考\n");
                    sb.append("以下为上一期的分析结论，请参考对比，关注变化趋势：\n");
                    sb.append("关键发现:\n");
                    insights.forEach(i -> sb.append("- ").append(i).append("\n"));

                    var anomalies = lastReport.anomalies();
                    if (anomalies != null && !anomalies.isEmpty()) {
                        sb.append("异常预警:\n");
                        anomalies.forEach(a -> sb.append("- ").append(a).append("\n"));
                    }
                    return sb.toString();
                })
                .orElse("");

        return base + lastSection;
    }

    /**
     * 构建数据 Prompt（无上期参考时调用）
     */
    public String createDataPrompt(AnalysisReport.DashboardDataSummary summary, String userQuery) {
        return createDataPrompt(summary, userQuery, null);
    }

    /**
     * 保留此方法以便将来支持自定义标签
     *
     * 【新特性：List.of() 不可变集合工厂（Java 9）】
     */
    public List<String> defaultSections() {
        return List.of("【关键发现】", "【异常预警】", "【改进建议】", "【详细分析】");
    }
}
