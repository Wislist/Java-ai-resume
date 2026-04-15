package com.bitzh.modules.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatClient chatClient;

    /**
     * 流式多轮对话
     *
     * @param sessionId 会话 ID（用于隔离对话历史）
     * @param message   用户输入
     */
    public Flux<String> chat(String sessionId, String message) {
        return chatClient.prompt()
                .user(message)
                .advisors(advisor -> advisor.param("chat_memory_conversation_id", sessionId))
                .stream()
                .content();
    }
}
