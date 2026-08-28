package com.wiseco.aiplatform.controller;

import com.wiseco.aiplatform.dto.ApiResponse;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查
 */
@RestController
public class HealthController {

    private final OllamaChatModel ollamaChatModel;

    public HealthController(OllamaChatModel ollamaChatModel) {
        this.ollamaChatModel = ollamaChatModel;
    }

    /**
     * 服务健康检查
     */
    @GetMapping("/api/ping")
    public ApiResponse<String> ping() {
        return ApiResponse.success("pong");
    }

    /**
     * AI 模型健康检查 - 测试 Ollama 连接
     */
    @GetMapping("/api/ai/health")
    public ApiResponse<String> aiHealth() {
        try {
            String response = ollamaChatModel.call("ping");
            return ApiResponse.success("Ollama 连接正常: " + (response != null ? "ok" : "no response"));
        } catch (Exception e) {
            return ApiResponse.error(503, "Ollama 连接失败: " + e.getMessage());
        }
    }
}