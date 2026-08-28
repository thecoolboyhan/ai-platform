package com.wiseco.aiplatform.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 分析规则 Advisor
 *
 * P2: 在每次 AI 调用前，动态注入时间上下文
 * 与 defaultSystem 互补：defaultSystem 提供静态规则，Advisor 提供动态上下文
 *
 * 【⚠️ 重要陷阱（已修复，勿改回）】
 * 必须使用 `augmentSystemMessage(Function)` 重载并手动拼接原文！
 *
 * `augmentSystemMessage(String)` 内部实现是：
 *   `systemMessage.mutate().text(newSystemText).build()`
 * 而 `Builder.text()` 是**直接赋值**，即整体**替换**而非追加。
 * 若直接用 String 重载，会把 defaultSystem 中的分析规则和输出格式**整个覆盖**，
 * 导致 AI 不再按【关键发现】格式输出，报告解析为空列表——且**静默失效不报错**。
 *
 * 【新特性：文本块 + formatted（Java 15）】
 * 动态上下文用文本块书写，比 String.format 的可读性好很多。
 */
@Component
public class AnalysisRuleAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(AnalysisRuleAdvisor.class);

    @Override
    public String getName() {
        return "AnalysisRuleAdvisor";
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        // 动态注入当前日期上下文，让 AI 能做时间感知分析
        var today = LocalDate.now();
        var yesterday = today.minusDays(1);
        var lastWeek = today.minusDays(7);
        var formatter = DateTimeFormatter.ISO_LOCAL_DATE;

        var dynamicContext = """
                【动态上下文】
                当前分析日期: %s
                对比基准日期: %s（昨日）, %s（上周同期）
                请确保趋势分析以这些日期为基准进行环比对比。
                """.formatted(
                today.format(formatter),
                yesterday.format(formatter),
                lastWeek.format(formatter)
        );

        // 注意：必须使用 augmentSystemMessage(Function) 重载并手动拼接原文。
        // augmentSystemMessage(String) 内部调用 mutate().text(newText)，是"整体替换"而非"追加"，
        // 直接用会把 defaultSystem 中的分析规则和输出格式覆盖掉，导致报告解析为空。
        var modified = request.mutate()
                .prompt(request.prompt().augmentSystemMessage(systemMessage -> {
                    var existing = systemMessage.getText();
                    var merged = (existing == null || existing.isBlank())
                            ? dynamicContext
                            : existing + "\n" + dynamicContext;
                    return systemMessage.mutate().text(merged).build();
                }))
                .build();

        log.debug("AnalysisRuleAdvisor: 注入动态时间上下文完成");
        return chain.nextCall(modified);
    }
}
