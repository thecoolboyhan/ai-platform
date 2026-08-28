-- =============================================================
-- AI 分析历史表
-- P3: 持久化分析历史，支持跨天对比和趋势分析
-- 当前使用文件存储，后续可切换为数据库表
-- =============================================================

CREATE TABLE IF NOT EXISTS analysis_history (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    type            VARCHAR(10)  NOT NULL COMMENT '日报: daily, 月报: monthly',
    date            VARCHAR(8)   NOT NULL COMMENT '日期(yyyyMMdd) 或 月份(yyyyMM)',
    data_range      VARCHAR(100) COMMENT '数据范围描述',
    insights        TEXT         COMMENT '关键发现（JSON数组）',
    anomalies       TEXT         COMMENT '异常预警（JSON数组）',
    suggestions     TEXT         COMMENT '改进建议（JSON数组）',
    raw_analysis    TEXT         COMMENT 'AI 原始分析文本',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY uk_type_date (type, date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 分析历史表';

-- 查询最近一次分析记录
-- SELECT * FROM analysis_history WHERE type = 'daily' ORDER BY date DESC LIMIT 1;