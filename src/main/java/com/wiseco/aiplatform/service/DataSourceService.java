package com.wiseco.aiplatform.service;

import com.wiseco.aiplatform.client.BillingApiClient;
import com.wiseco.aiplatform.dto.DashboardDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 数据源服务 - 未来扩展为多数据源直连
 *
 * 当前实现：通过 HTTP 调用 billing 项目 API（声明式 HTTP Interface）
 * 未来扩展：直连数据库（配置 read-only 账号 + SQL 白名单）
 *
 * 【本轮改造】record 访问器 + 新增并发快照方法
 */
@Service
public class DataSourceService {

    private static final Logger log = LoggerFactory.getLogger(DataSourceService.class);

    private final BillingApiClient billingApiClient;

    public DataSourceService(BillingApiClient billingApiClient) {
        this.billingApiClient = billingApiClient;
    }

    /** 获取大屏原始数据 */
    public DashboardDTO getDashboardData(String type, String date) {
        return billingApiClient.getDashboardData(type, date);
    }

    /** 获取 Top 客户 */
    public List<DashboardDTO.TopClientDTO> getTopClients(String type, String date, String bizType) {
        return billingApiClient.getTopClients(type, date, bizType);
    }

    /** 获取数据源成本 */
    public List<DashboardDTO.ProviderCostDTO> getProviderCosts(String type, String date, String bizType) {
        return billingApiClient.getProviderCosts(type, date, bizType);
    }

    /**
     * 并发获取大屏全量数据
     *
     * 【新特性：结构化并发】委托给 BillingApiClient.fetchSnapshot，
     * 内部用 StructuredTaskScope 并发拉取三个接口。
     *
     * 【学习要点】为什么要并发？
     * 本项目的调用链是典型的阻塞 IO（HTTP 请求 billing + 等待 Ollama 推理）。
     * 传统平台线程下，一个阻塞请求就占满一个线程（默认 200 线程池很快耗尽）；
     * 虚拟线程 + 结构化并发让"写同步代码、得异步性能"成为可能。
     */
    public BillingApiClient.DashboardSnapshot fetchSnapshot(String type, String date, String bizType) {
        log.debug("并发获取大屏快照: type={}, date={}, bizType={}", type, date, bizType);
        return billingApiClient.fetchSnapshot(type, date, bizType);
    }
}
