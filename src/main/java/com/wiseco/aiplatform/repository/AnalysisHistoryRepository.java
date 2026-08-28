package com.wiseco.aiplatform.repository;

import com.wiseco.aiplatform.config.AnalysisProperties;
import com.wiseco.aiplatform.dto.AnalysisReport;
import com.wiseco.aiplatform.dto.AnalysisRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 分析历史仓储
 *
 * P3: 将每次 AI 分析结果持久化到文件系统
 * 后续可切换为数据库存储（替换实现即可，接口不变）
 *
 * 存储路径: {配置目录}/analysis-history/{type}/{date}.json
 * 示例: analysis-history/daily/20260828.json
 *
 * 【本轮改造】
 * 1. **依赖注入 ObjectMapper**：原来在构造器里 new JsonMapper，现在由 Spring 注入，
 *    与 Spring Boot 的 Jackson 配置（如 spring.jackson.*）保持一致
 * 2. **历史目录可配置**：原来硬编码相对路径 "analysis-history"，不同启动目录会写到不同位置；
 *    现在从 AnalysisProperties（record 配置绑定）读取
 * 3. **日期计算委托给 sealed 类型**：原来手写 if/else 判断 daily/monthly 并解析日期，
 *    现在由 AnalysisRequest.AnalysisPeriod（sealed + switch 模式匹配）统一处理，
 *    消除了重复代码，且新增周期类型时编译期就会被提醒
 *
 * 【学习要点：sealed + switch 模式匹配的实际收益】
 * 原来的 calculatePreviousDate 是：
 *   if ("daily".equals(type)) { ...解析 yyyyMMdd... } else if ("monthly".equals(type)) { ...手工算月份... }
 * 问题：新增一种周期（如 quarterly）时，编译器不会提醒你这里要改，容易漏。
 * 改造后由 sealed interface 的 previousDate() 实现，各周期类型自己负责，
 * 且 switch 的穷尽性检查保证不会遗漏。
 */
@Repository
public class AnalysisHistoryRepository {

    private static final Logger log = LoggerFactory.getLogger(AnalysisHistoryRepository.class);

    private final ObjectMapper objectMapper;
    private final String historyDir;
    private final boolean enabled;

    public AnalysisHistoryRepository(ObjectMapper objectMapper, AnalysisProperties properties) {
        this.objectMapper = objectMapper;
        this.historyDir = properties.history().dir();
        this.enabled = properties.history().enabled();

        if (enabled) {
            var dir = new File(historyDir);
            if (!dir.exists() && dir.mkdirs()) {
                log.info("创建分析历史目录: {}", dir.getAbsolutePath());
            }
        }
    }

    /**
     * 保存分析报告到历史
     */
    public void save(String type, String date, AnalysisReport report) {
        if (!enabled) {
            return;
        }
        try {
            var file = getHistoryPath(type, date);
            Files.createDirectories(file.getParent());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), report);
            log.info("分析历史已保存: {} ({} 条关键发现, {} 条异常预警)",
                    file.getFileName(),
                    report.insights() != null ? report.insights().size() : 0,
                    report.anomalies() != null ? report.anomalies().size() : 0);
        } catch (Exception e) {
            log.error("保存分析历史失败: type={}, date={}", type, date, e);
        }
    }

    /**
     * 加载上一次分析报告（用于跨天对比）
     *
     * 【新特性应用】日期计算委托给 sealed 类型 AnalysisPeriod，
     * 见 AnalysisRequest.Daily / Monthly 的实现。
     */
    public AnalysisReport loadLast(String type, String date) {
        if (!enabled) {
            return null;
        }
        try {
            var prevDate = calculatePreviousDate(type, date);
            if (prevDate == null) {
                return null;
            }

            var file = getHistoryPath(type, prevDate);
            if (Files.exists(file)) {
                var report = objectMapper.readValue(file.toFile(), AnalysisReport.class);
                log.info("加载上期分析历史: {} (日期: {})", file.getFileName(), prevDate);
                return report;
            } else {
                log.debug("无上期分析历史: {}", file.getFileName());
                return null;
            }
        } catch (Exception e) {
            log.warn("加载上期分析历史失败: type={}, date={}", type, date, e);
            return null;
        }
    }

    /**
     * 获取历史文件路径
     */
    private Path getHistoryPath(String type, String date) {
        return Path.of(historyDir, type, date + ".json");
    }

    /**
     * 计算上一期日期
     *
     * 【改造】原来 20 行 if/else + 手工月份计算，现在委托给 sealed 类型，
     * 一行搞定，且类型安全。
     */
    private String calculatePreviousDate(String type, String date) {
        try {
            return AnalysisRequest.periodOf(type).previousDate(date);
        } catch (Exception e) {
            log.warn("计算上期日期失败: type={}, date={}", type, date, e);
            return null;
        }
    }
}
