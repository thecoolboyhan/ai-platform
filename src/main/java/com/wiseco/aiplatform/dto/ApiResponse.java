package com.wiseco.aiplatform.dto;

/**
 * 统一 API 响应包装
 *
 * 【新特性：record】
 * 原本是 35 行的类（3 字段 + 6 个 getter/setter + 2 个静态工厂），record 一行搞定。
 * record 会自动生成：final 字段、规范构造器、访问器（code() 而非 getCode()）、
 * equals/hashCode/toString。
 *
 * 【学习要点】
 * - record 访问器是 `code()` 而不是 `getCode()`，这是与 JavaBean 的关键差异。
 *   Jackson 3 能正确识别 record 的访问器命名，因此序列化/反序列化无需额外配置。
 * - record 天然不可变（字段 final），线程安全，适合做 DTO。
 * - record 可以声明泛型（本例 ApiResponse<T>），已验证 Jackson 3 配合
 *   TypeFactory.constructParametricType 可正常反序列化。
 * - record 中可定义静态方法与静态工厂（success/error），语法完全允许。
 * - record 可以有紧凑构造器做校验：见本文件的 ApiResponse(int,String,T) 若需校验可写
 *   `ApiResponse { if (code < 0) throw ...; }`
 *
 * 【注意】
 * 原本想加 @JsonInclude(NON_NULL) 让 data 为 null 时不输出该字段，
 * 但 tools.jackson.annotation 模块未随 spring-boot-starter-json 引入，故省略。
 * （这是 Jackson 3 模块化后的变化：注解与 databind 分离，按需引入）
 */
public record ApiResponse<T>(int code, String message, T data) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
