package com.wiseco.aiplatform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 分析相关配置（类型安全绑定）
 *
 * 【新特性：@ConfigurationProperties + record + 嵌套默认值】
 * 替代原来散落在 DashboardAnalysisService 与 SpringAiConfig 中的 @Value 注入。
 *
 * 【学习要点：record 的紧凑构造器做默认值兜底】
 * 下面的紧凑构造器演示了一个实用技巧：当 yml 中未配置某项时，
 * 在构造器里赋予默认值，保证"配置缺失也能启动"。
 * 注意紧凑构造器里对参数重新赋值后，编译器会用**最终的参数值**赋给字段。
 *
 * 【学习要点：嵌套 record 表达配置层级】
 * History 是嵌套 record，对应 yml 的 analysis.history.* 层级。
 */
@ConfigurationProperties(prefix = "analysis")
public record AnalysisProperties(
        int maxTokens,
        String defaultQuery,
        History history) {

    public record History(
            String dir,
            boolean enabled) {
    }

    /**
     * 紧凑构造器：为未配置项提供兜底默认值
     *
     * 【注意】这是 record 的高级用法：在紧凑构造器中修改参数变量，
     * 编译器会在构造器末尾自动把（修改后的）参数值赋给对应字段。
     */
    public AnalysisProperties {
        if (maxTokens <= 0) {
            maxTokens = 2048;
        }
        if (defaultQuery == null || defaultQuery.isBlank()) {
            defaultQuery = "请分析这份经营数据，指出关键发现、异常点和改进建议。";
        }
        if (history == null) {
            history = new History("analysis-history", true);
        }
    }
}
