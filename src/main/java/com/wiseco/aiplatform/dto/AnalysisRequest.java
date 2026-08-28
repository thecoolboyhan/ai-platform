package com.wiseco.aiplatform.dto;

/**
 * 分析请求参数
 *
 * 【新特性：record + 紧凑构造器校验】
 * record 支持"紧凑构造器"（compact constructor）——省略参数列表的形式，
 * 在构造器主体里可以做校验和规范化，无需手动赋值给字段（编译器自动完成）。
 * 这是替代 Bean Validation 的轻量方案：不可变对象在构造时就保证合法。
 *
 * 【新特性：sealed interface + switch 模式匹配】
 * 用 sealed interface 建模"分析周期"这一封闭概念：只允许 daily / monthly 两种。
 * sealed 的价值在于：编译器知道所有可能的子类型，配合 switch 模式匹配可以
 * **穷尽性检查**——若将来新增一种周期而忘了处理，switch 会编译报错（无需 default）。
 *
 * 【学习要点】
 * - `sealed interface X permits A, B` 限定实现类只能是 A 和 B（同包或显式声明）
 * - 实现类必须是 final / sealed / record（record 隐式 final，天然适配）
 * - Java 21+ 的 switch 模式匹配：`case Daily d -> ...`，用箭头语法且可穷尽
 * - record 实现接口：用 `implements`，直接写类型名（本例 Daily）
 */
public record AnalysisRequest(
        /** 日报: daily, 月报: monthly */
        String type,

        /** 日期(yyyyMMdd) 或 月份(yyyyMM) */
        String date,

        /** 自定义分析问题（可选，默认分析整体经营状况） */
        String query) {

    /**
     * 紧凑构造器：校验并规范化入参
     * 注意无参数列表、无显式赋值——return 时编译器自动把参数赋给同名字段。
     */
    public AnalysisRequest {
        if (type == null || type.isBlank()) {
            type = "daily";
        }
        type = type.toLowerCase();
        if (!type.equals("daily") && !type.equals("monthly")) {
            throw new IllegalArgumentException("type 只能是 daily 或 monthly，实际值: " + type);
        }
        if (date == null || date.isBlank()) {
            throw new IllegalArgumentException("date 不能为空");
        }
    }

    /**
     * 分析周期（sealed 建模：只有两种可能）
     *
     * 【学习要点】sealed + record 是绝配：record 隐式 final，
     * 无需再写 final 关键字即可作为 sealed 的许可实现。
     */
    public sealed interface AnalysisPeriod permits Daily, Monthly {

        /** 该周期在历史文件中的目录名 / type 参数值 */
        String typeCode();

        /**
         * 计算上一期的日期字符串
         *
         * 【新特性：switch 模式匹配】
         * 这里用 `case Daily d -> d.previous(date)` 形式，根据运行时类型分派。
         * 因为 AnalysisPeriod 是 sealed 且 permits 只有两个，switch 是穷尽的，
         * 所以**不需要 default 分支**——这是 sealed 最大的实用价值：
         * 将来若新增 Quarterly 而忘记在此处理，编译期就会报错。
         */
        String previousDate(String date);
    }

    public record Daily() implements AnalysisPeriod {
        @Override
        public String typeCode() {
            return "daily";
        }

        @Override
        public String previousDate(String date) {
            var current = java.time.LocalDate.parse(date, java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
            return current.minusDays(1).format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        }
    }

    public record Monthly() implements AnalysisPeriod {
        @Override
        public String typeCode() {
            return "monthly";
        }

        @Override
        public String previousDate(String date) {
            var ym = java.time.YearMonth.parse(date, java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
            return ym.minusMonths(1).format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
        }
    }

    /**
     * 根据 type 解析出对应的周期实现
     *
     * 【新特性：switch 表达式 + 模式匹配】
     * 这里演示 switch 表达式（直接返回值）+ 穷尽性。
     */
    public static AnalysisPeriod periodOf(String type) {
        return switch (type == null ? "daily" : type.toLowerCase()) {
            case "monthly" -> new Monthly();
            case "daily" -> new Daily();
            default -> throw new IllegalArgumentException("未知的周期类型: " + type);
        };
    }
}
