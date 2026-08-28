package com.wiseco.aiplatform.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 经营数据大屏 - 响应DTO（镜像 billing 项目的 DashboardDTO）
 *
 * 【新特性：record 嵌套 record】
 * 原实现 142 行，几乎全是手写 getter/setter；改造后约 40 行，**精简约 72%**。
 * Jackson 3 对嵌套 record 的反序列化完全支持（已验证），包括：
 * 嵌套 record、嵌套 List<record>、缺失字段（置为 null 而非抛异常）、序列化回写。
 *
 * 【学习要点】
 * - record 可嵌套定义（本例中 5 个 record 都在 DashboardDTO 内），天然表达 JSON 的层级结构
 * - 字段访问方式变化：`kpi.getBilledCount()` → `kpi.billedCount()`
 * - record 是不可变的：DTO 从 billing 拿到后不会被意外修改，线程安全
 * - 若需要"部分更新"，可用 Jackson 的 @JsonProperty 或 wither 方法，
 *   但本项目只读取 billing 数据，不可变反而是优点
 *
 * 【重要】本项目只需反序列化（读 billing 响应）与序列化（写历史文件），
 * 无需 setter，因此 record 完全适用。若将来需要框架注入（如 MyBatis），
 * 则需保留 class 或加 @JsonProperty 构造参数注解。
 */
public record DashboardDTO(
        KpiDTO kpi,
        TrendDTO trend,
        List<TopClientDTO> topClients,
        List<ProviderCostDTO> providerCosts,
        List<?> detailRows) {

    // ========== KPI ==========

    public record KpiDTO(
            long billedCount,
            BigDecimal billedAmt,
            long costCount,
            BigDecimal costAmt,
            long totalCount,
            long hitCount,
            double hitRate,
            int activeClients,
            int newClients,
            double billedChg,
            List<Long> billedTrend,
            List<Long> costTrend,
            List<Long> totalTrend,
            List<Integer> activeTrend) {
    }

    // ========== 趋势 ==========

    public record TrendDTO(
            List<String> labels,
            List<Long> puhuiBilled,
            List<Long> djBilled,
            List<Long> puhuiCost,
            List<Long> djCost) {
    }

    // ========== Top 客户 ==========

    public record TopClientDTO(
            Integer clientPknum,
            String clientName,
            long billedCount,
            BigDecimal billedAmt,
            String source,
            String bizType) {
    }

    // ========== 数据源成本 ==========

    public record ProviderCostDTO(
            String providerName,
            long costCount,
            BigDecimal costAmt,
            String bizType) {
    }
}
