package com.wiseco.aiplatform.config;

import com.wiseco.aiplatform.dto.ApiResponse;
import com.wiseco.aiplatform.dto.DashboardDTO;
import org.springframework.web.service.annotation.GetExchange;

import java.util.List;

/**
 * Billing 项目 API 的声明式 HTTP 接口
 *
 * 【新特性：Spring 6 HTTP Interface（声明式 HTTP 客户端）】
 * Spring Framework 6.0 引入，风格类似 Feign 和 MyBatis 的 Mapper：
 * **只写接口 + 注解，框架用动态代理生成实现**，彻底消除 HTTP 调用的模板代码。
 *
 * 【对比：改造前后】
 * 改造前（RestTemplate）——每个方法约 15 行：
 *   String url = baseUrl + endpoint + "?type=" + type + "&date=" + date;   // 手工拼 URL
 *   ResponseEntity<ApiResponse<DashboardDTO>> response = restTemplate.exchange(
 *       url, HttpMethod.GET, null,
 *       new ParameterizedTypeReference<ApiResponse<DashboardDTO>>() {});   // 泛型地狱
 *   if (body != null && body.getCode() == 200 && body.getData() != null) { // 手工拆包
 *       return body.getData();
 *   }
 *   throw new RuntimeException(...);
 *
 * 改造后（HTTP Interface）——每个方法 2 行注解搞定，URL 拼接、泛型处理、
 * 反序列化全部由框架完成。
 *
 * 【学习要点】
 * - @GetExchange / @PostExchange / @PutExchange / @DeleteExchange / @HttpExchange
 *   （包路径：org.springframework.web.service.annotation，与 WebFlux 的注解不同）
 * - 参数绑定：@RequestParam（查询参数）、@PathVariable（路径参数）、@RequestBody（请求体）
 * - 返回值可直接是自定义类型，框架自动用 Jackson 反序列化
 * - 接口由 HttpServiceProxyFactory 生成代理（见 RestClientConfig.billingHttpInterface）
 * - 注意：**接口的异常由 RestClient 的转换链处理**，见 BillingApiClient 中的错误处理
 *
 * 【注意】本接口返回 ApiResponse<T> 包装体而非裸数据，
 * 是为了与 billing 项目的响应格式对齐；拆包逻辑放在 BillingApiClient 统一处理。
 */
public interface BillingHttpInterface {

    /**
     * 获取大屏数据
     *
     * @param type 日报: daily, 月报: monthly
     * @param date 日期(yyyyMMdd) 或 月份(yyyyMM)
     */
    @GetExchange("/api/dashboard/data")
    ApiResponse<DashboardDTO> getDashboardData(@org.springframework.web.bind.annotation.RequestParam String type,
                                               @org.springframework.web.bind.annotation.RequestParam String date);

    /** 获取 Top 客户列表 */
    @GetExchange("/api/dashboard/topClients")
    ApiResponse<List<DashboardDTO.TopClientDTO>> getTopClients(
            @org.springframework.web.bind.annotation.RequestParam String type,
            @org.springframework.web.bind.annotation.RequestParam String date,
            @org.springframework.web.bind.annotation.RequestParam String bizType);

    /** 获取数据源成本构成 */
    @GetExchange("/api/dashboard/providerCosts")
    ApiResponse<List<DashboardDTO.ProviderCostDTO>> getProviderCosts(
            @org.springframework.web.bind.annotation.RequestParam String type,
            @org.springframework.web.bind.annotation.RequestParam String date,
            @org.springframework.web.bind.annotation.RequestParam String bizType);
}
