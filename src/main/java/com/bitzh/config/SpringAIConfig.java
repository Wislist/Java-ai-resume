package com.bitzh.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SpringAIConfig {

    /**
     * 通用对话 ChatClient（带对话记忆）
     */
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder, ChatMemory chatMemory) {
        return builder
                .defaultSystem("你是一个专业的 AI 助手，擅长技术问题解答、简历分析和面试辅导。请用中文回答。")
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    /**
     * 简历分析专用 ChatClient
     */
    @Bean
    public ChatClient resumeChatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                        你是一位资深的技术 HR 和面试官，拥有丰富的简历评估经验。
                        请对候选人的简历进行全面、客观、专业的分析评估，用中文输出详细报告。
                        """)
                .build();
    }

    /**
     * 模拟面试 ChatClient（带对话记忆）
     */
    @Bean
    public ChatClient interviewChatClient(ChatClient.Builder builder, ChatMemory chatMemory) {
        return builder
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    /**
     * 文本切分器（用于 RAG 文档分块）
     */
    @Bean
    public TokenTextSplitter tokenTextSplitter() {
        return new TokenTextSplitter();
    }
}
