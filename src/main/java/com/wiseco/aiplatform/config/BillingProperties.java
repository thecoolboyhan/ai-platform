package com.wiseco.aiplatform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Billing 数据源配置（类型安全绑定）
 *
 * 【新特性：@ConfigurationProperties + record 构造器绑定】
 * 这是 Spring Boot 2.2+ 引入、3.x 起推荐的"构造器绑定"（constructor binding）方式。
 * 相比原来散落在 BillingApiClient 里的两处 @Value，优势明显：
 *   1. **类型安全**：字段名写错会在启动期报错，而 @Value("${xxx}") 拼错只在运行时才发现
 *   2. **集中管理**：一个 record 描述整棵配置树，IDE 可跳转、可自动补全
 *   3. **可校验**：配合 @Validated + jakarta.validation 注解可启动时校验
 *   4. **不可变**：record 天然 final，配置不会被运行时意外修改
 *   5. **可测试**：单元测试里直接 new BillingProperties(...)，无需启动 Spring 上下文
 *
 * 【学习要点】
 * - record 作为 @ConfigurationProperties 载体时，Spring Boot 会自动使用
 *   **构造器绑定**（无需 @ConstructorBinding 注解，Boot 3 起自动推断）
 * - 嵌套配置用嵌套 record 表达（本例 Endpoints），对应 yml 的缩进层级
 * - 通过 `@EnableConfigurationProperties` 或 `@ConfigurationPropertiesScan` 注册；
 *   本项目在 SpringAiConfig 之外单独用 @ConfigurationPropertiesScan 统一扫描
 * - 绑定规则：yml 中 `billing.api.endpoints.dashboard` → record 的
 *   BillingProperties.Endpoints.dashboard()，支持 relaxed binding（kebab-case ↔ camelCase）
 *
 * 【配置示例】（application.yml）
 * billing:
 *   api:
 *     base-url: http://localhost:8080
 *     endpoints:
 *       dashboard: /api/dashboard/data
 *       top-clients: /api/dashboard/topClients
 *       provider-costs: /api/dashboard/providerCosts
 */
@ConfigurationProperties(prefix = "billing.api")
public record BillingProperties(
        String baseUrl,
        Endpoints endpoints,
        int connectTimeoutMs,
        int readTimeoutMs) {

    public record Endpoints(
            String dashboard,
            String topClients,
            String providerCosts) {
    }

    /** 提供默认值，避免 yml 未配置时启动失败 */
    public static BillingProperties defaults() {
        return new BillingProperties(
                "http://localhost:8080",
                new Endpoints("/api/dashboard/data", "/api/dashboard/topClients", "/api/dashboard/providerCosts"),
                10_000,
                30_000);
    }
}
