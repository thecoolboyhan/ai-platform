package com.wiseco.aiplatform.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.time.Duration;

/**
 * HTTP 客户端配置
 *
 * 【新特性：RestClient —— RestTemplate 的官方继任者】
 * Spring Framework 6.1 引入 RestClient，它是 RestTemplate 的现代替代品：
 *   - **Fluent API**：链式调用，告别 RestTemplate 一堆重载的 exchange()/getForObject()
 *   - **更好的泛型支持**：`.body(new ParameterizedTypeReference<ApiResponse<T>>() {})` 更直观
 *   - **统一的异常处理**：默认抛出 RestClientResponseException，可链式 .onStatus() 定制
 *   - **同时支持同步与异步**：可返回 ResponseEntity / Mono（配合 WebClient 风格）
 *   - RestTemplate 已进入**维护模式**，Spring 官方明确推荐新代码使用 RestClient
 *
 * 【为什么本项目特别适合迁移】
 * 原 RestTemplateConfig 的注释写着"Spring Boot 4.x 移除了 RestTemplateBuilder 自动配置，
 * 此处手动创建 RestTemplate"——这是绕路而非正解。官方移除自动配置本身就是迁移信号。
 *
 * 【学习要点】
 * - RestClient.builder().baseUrl(...).build()：用 builder 创建，无需手动 new 底层工厂
 * - 超时配置通过 requestFactory(...) 设置（本例用 JdkClientHttpRequestFactory，
 *   基于 Java 11+ 的 java.net.http.HttpClient，比老的 SimpleClientHttpRequestFactory 更现代）
 * - 本项目同时演示了 **HTTP Interface**（见 BillingApiClient 中的声明式客户端），
 *   那是 Spring 6 的另一项新特性：用接口 + 注解声明 HTTP 调用，由动态代理实现
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient billingRestClient(BillingProperties properties) {
        // JdkClientHttpRequestFactory 基于 java.net.http.HttpClient（Java 11+），
        // 支持 HTTP/2，比 SimpleClientHttpRequestFactory（HttpURLConnection）更现代
        var requestFactory = new org.springframework.http.client.JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMs()));

        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * 【新特性：Spring 6 HTTP Interface（声明式 HTTP 客户端）】
     *
     * 类似 Feign / MyBatis 的风格：只声明接口，框架用动态代理生成实现。
     * 相比手写 RestClient 调用，进一步消除模板代码。
     *
     * 【学习要点】
     * - @GetExchange / @PostExchange 等注解（org.springframework.web.service.annotation）
     * - HttpServiceProxyFactory + RestClientAdapter 把 RestClient 适配成接口代理
     * - 返回值可直接是 record，Jackson 自动反序列化
     */
    @Bean
    public BillingHttpInterface billingHttpInterface(RestClient billingRestClient) {
        var factory = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(billingRestClient))
                .build();
        return factory.createClient(BillingHttpInterface.class);
    }
}
