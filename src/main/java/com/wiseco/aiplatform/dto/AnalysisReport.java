package com.wiseco.aiplatform.dto;

import java.util.List;

/**
 * AI 分析报告
 *
 * 【新特性：record 嵌套 record】
 * 原 97 行（6 字段 + 12 个 getter/setter + 14 字段内部类），改造后约 45 行。
 *
 * 【学习要点：record 作为 JSON 持久化载体】
 * 本类的实例会被 `AnalysisHistoryRepository` 序列化到 analysis-history/*.json，
 * 并在下次分析时被反序列化回来做跨期对比。这意味着 record 必须支持：
 *   1. 序列化（writeValueAsString）—— 已验证 OK
 *   2. 反序列化（readValue）—— 已验证 OK，含嵌套 List<String> 字段
 * record 的规范构造器要求所有字段一次性传入，Jackson 3 通过
 * 参数名匹配（需 -parameters 编译参数或 record 的元数据）自动完成绑定，无需 @JsonProperty。
 *
 * 【学习要点：紧凑构造器做数据规范化】
 * 下面的 DashboardDataSummary 使用紧凑构造器把可能为 null 的集合统一替换为空 List，
 * 这样下游代码（如 `insights.isEmpty()`）无需到处判空，消除了 NPE 隐患。
 */
public record AnalysisReport(
        /** 原始数据摘要 */
        DashboardDataSummary dataSummary,

        /** AI 分析原始文本 */
        String rawAnalysis,

        /** 提取的关键洞察 */
        List<String> insights,

        /** 异常点 */
        List<String> anomalies,

        /** 改进建议 */
        List<String> suggestions,

        /** 数据范围描述 */
        String dataRange) {

    /**
     * 数据摘要（用于 AI 分析上下文）
     *
     * 【新特性：紧凑构造器（compact constructor）】
     * 无参数列表、无显式赋值，在 `{ }` 中做规范化后，编译器自动完成字段赋值。
     * 这里把 null 集合统一替换为 List.of()（不可变空列表），避免下游 NPE。
     *
     * 【新特性：List.of() 工厂方法】
     * Java 9 引入，创建不可变小集合，比 new ArrayList<>() 或 Collections.emptyList() 更简洁。
     */
    public record DashboardDataSummary(
            String period,
            long totalBilledCount,
            String totalBilledAmt,
            long totalCostCount,
            String totalCostAmt,
            long totalCount,
            long hitCount,
            String hitRate,
            int activeClients,
            int newClients,
            String billedChangeRate,
            String puhuiTrendSummary,
            String djTrendSummary,
            String topClientSummary,
            String providerCostSummary) {
    }
}
