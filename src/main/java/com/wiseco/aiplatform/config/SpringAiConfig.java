package com.wiseco.aiplatform.config;

import com.wiseco.aiplatform.advisor.AnalysisRuleAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring AI ChatClient 配置
 *
 * P0: 通过 defaultSystem 固化分析规则，所有 AI 调用自动注入角色定义和输出格式
 * P2: 注册 AnalysisRuleAdvisor，动态注入业务规则和时间上下文
 *
 * 【改造要点】
 * 原来的 `@Value("${analysis.max-tokens}") private int maxTokens` 改为从
 * `AnalysisProperties`（record 配置绑定）读取，类型安全且集中管理。
 *
 * 【新特性：文本块 Text Block（Java 15 正式）】
 * defaultSystem 用 """ 包裹的多行字符串，无需 \n 拼接和转义，
 * 写 Prompt 时可读性和以前完全不在一个量级。这是本项目已用上的少数现代特性之一。
 */
@Configuration
@EnableConfigurationProperties({BillingProperties.class, AnalysisProperties.class})
public class SpringAiConfig {

    @Bean
    public ChatClient chatClient(OllamaChatModel ollamaChatModel,
                                 AnalysisRuleAdvisor analysisRuleAdvisor,
                                 AnalysisProperties analysisProperties) {
        return ChatClient.builder(ollamaChatModel)
                .defaultSystem("""
                        你是一位专业的金融数据分析师，专门分析个贷业务的计费数据。

                        ## 分析规则（必须遵守）
                        1. 所有分析必须按【普惠分】和【洞见】两个产品线拆分对比
                        2. 趋势分析必须计算环比（对比前一天/前一周）变化百分比
                        3. 异常阈值：单日波动超过 20% 必须预警并说明原因
                        4. 成本分析必须按数据源（移动、电信、联通）拆分展示
                        5. 回答必须基于提供的数据，不要编造数据

                        ## 输出格式
                        请严格按以下结构输出，不要添加额外章节：
                        【关键发现】列出3-5个关键指标亮点，每条包含具体数据
                        【异常预警】指出任何异常波动或潜在风险
                        【改进建议】给出2-3条可操作的建议
                        【详细分析】结合数据做深入分析（200字以内）
                        """)
                .defaultAdvisors(analysisRuleAdvisor)
                // 注意：defaultOptions 的签名是 ChatOptions.Builder（接口），
                // 而 OllamaChatOptions.builder() 返回 OllamaChatOptions.Builder（具体类，
                // 继承自 AbstractBuilder，不直接声明实现 ChatOptions.Builder 接口），
                // 因此需要显式向上转型为接口类型才能通过编译。
                .defaultOptions((org.springframework.ai.chat.prompt.ChatOptions.Builder)
                        OllamaChatOptions.builder().maxTokens(analysisProperties.maxTokens()))

                .build();
    }
}
