package com.wiseco.aiplatform.client;

import com.wiseco.aiplatform.config.BillingHttpInterface;
import com.wiseco.aiplatform.config.BillingProperties;
import com.wiseco.aiplatform.dto.ApiResponse;
import com.wiseco.aiplatform.dto.DashboardDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.StructuredTaskScope;
import java.util.function.Supplier;

/**
 * Billing 项目 API 客户端
 *
 * 【改造要点】
 * 1. `RestTemplate` → **声明式 HTTP Interface**（Spring 6 新特性），模板代码全部消除
 * 2. 硬编码 URL → 从 `BillingProperties`（record 配置绑定）读取，修复配置不一致问题
 * 3. 引入**结构化并发** `StructuredTaskScope` 并发拉取多个数据源
 *
 * 【新特性：结构化并发 StructuredTaskScope（JEP 505，Java 25 为第五次 preview）】
 * 场景：前端一次请求需要 dashboard + topClients + providerCosts 三份数据。
 * 串行调用耗时 = t1 + t2 + t3；并发调用耗时 = max(t1, t2, t3)。
 *
 * 相比 CompletableFuture 的优势：
 *   - **结构化**：子任务的生命周期被严格限制在 try-with-resources 块内，
 *     try 块结束时**保证**所有子任务已结束（join 或中断），不会像 CompletableFuture
 *     那样"泄漏"出后台线程继续跑
 *   - **自动取消**：任一子任务失败并调用 shutdownOnFailure().throwIfFailed() 时，
 *     其余子任务会被自动中断，不会白跑
 *   - **虚拟线程友好**：fork 的任务默认在虚拟线程上执行，几乎零成本
 *
 * 【学习要点：Scope 策略】
 * - `StructuredTaskScope.open()`：默认策略，全部完成后由调用方自行处理结果
 * - `StructuredTaskScope.open(Joiner.allSuccessfulOrThrow())`：任一失败则整体失败并取消其余
 * - Java 25 中 API 略有变化：可用 `StructuredTaskScope.open()` + `join()`，
 *   或 `open(Joiner.awaitAllSuccessfulOrThrow())`
 *
 * 【注意】StructuredTaskScope 在 Java 25 仍是 **preview 特性**，
 * 需要 `--enable-preview` 编译和运行（本项目 pom 已配置编译参数）。
 */
@Component
public class BillingApiClient {

    private static final Logger log = LoggerFactory.getLogger(BillingApiClient.class);

    private final BillingHttpInterface httpInterface;
    private final BillingProperties properties;

    public BillingApiClient(BillingHttpInterface httpInterface, BillingProperties properties) {
        this.httpInterface = httpInterface;
        this.properties = properties;
    }

    /**
     * 获取大屏数据
     *
     * 【新特性：声明式调用 + 统一拆包】
     * 原本 15 行的手工拼 URL + exchange + 判空，现在一行调用 + 一个统一的拆包方法。
     *
     * @param type 日报: daily, 月报: monthly
     * @param date 日期(yyyyMMdd) 或 月份(yyyyMM)
     */
    public DashboardDTO getDashboardData(String type, String date) {
        log.debug("调用 billing API: {}{}?type={}&date={}", properties.baseUrl(), properties.endpoints().dashboard(), type, date);
        return unwrap(httpInterface.getDashboardData(type, date), "大屏数据");
    }

    /** 获取 Top 客户列表 */
    public List<DashboardDTO.TopClientDTO> getTopClients(String type, String date, String bizType) {
        log.debug("调用 billing API (topClients): type={}, date={}, bizType={}", type, date, bizType);
        return unwrap(httpInterface.getTopClients(type, date, bizType), "Top 客户");
    }

    /** 获取数据源成本构成 */
    public List<DashboardDTO.ProviderCostDTO> getProviderCosts(String type, String date, String bizType) {
        log.debug("调用 billing API (providerCosts): type={}, date={}, bizType={}", type, date, bizType);
        return unwrap(httpInterface.getProviderCosts(type, date, bizType), "数据源成本");
    }

    /**
     * 并发获取大屏全量数据（dashboard + topClients + providerCosts）
     *
     * 【新特性：结构化并发实战】
     * 三个接口互不依赖，并发拉取。用 try-with-resources 保证作用域结构化：
     * 离开 try 块时所有子任务必定已终止，不会出现"请求已返回但后台还在跑"的情况。
     *
     * 【学习要点】
     * - `scope.fork(...)` 在虚拟线程上启动子任务，返回 Subtask（类似 Future 但更轻量）
     * - `scope.join()` 等待所有子任务完成（可被中断）
     * - `subtask.get()` 获取结果（已完成后不会阻塞）
     * - 异常由 unwrap 抛出，本方法不捕获，交由上层的 SSE onErrorResume 或全局异常处理器处理
     */
    public DashboardSnapshot fetchSnapshot(String type, String date, String bizType) {
        try (var scope = StructuredTaskScope.open()) {
            var dashboard = scope.fork(() -> getDashboardData(type, date));
            var topClients = scope.fork(() -> getTopClients(type, date, bizType));
            var providerCosts = scope.fork(() -> getProviderCosts(type, date, bizType));

            scope.join();

            return new DashboardSnapshot(dashboard.get(), topClients.get(), providerCosts.get());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("并发获取 billing 数据被中断", e);
        } catch (Exception e) {
            log.error("并发获取 billing 数据失败: type={}, date={}", type, date, e);
            throw new RuntimeException("获取大屏数据失败: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()), e);
        }
    }

    /**
     * 大屏数据快照（record 聚合三个独立接口的结果）
     *
     * 【学习要点：record 作为多返回值容器】
     * Java 没有多返回值，传统做法是新建一个 class 或用 Object[]/Map。
     * record 一行搞定，且类型安全、可解构（配合 record pattern）。
     */
    public record DashboardSnapshot(
            DashboardDTO dashboard,
            List<DashboardDTO.TopClientDTO> topClients,
            List<DashboardDTO.ProviderCostDTO> providerCosts) {
    }

    /**
     * 统一拆包：校验 billing 响应码并提取 data
     *
     * 【重构价值】原本每个方法都重复 5 行判空代码，现在统一到一处。
     */
    private <T> T unwrap(ApiResponse<T> response, String bizName) {
        if (response == null) {
            throw new RuntimeException("billing API 无响应: " + bizName);
        }
        if (response.code() != 200 || response.data() == null) {
            throw new RuntimeException("billing API 返回异常 [%s]: code=%s, message=%s"
                    .formatted(bizName, response.code(), response.message()));
        }
        return response.data();
    }
}
