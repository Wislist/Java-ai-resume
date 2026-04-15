package com.bitzh.modules.chat;

import com.bitzh.model.req.ChatRequest;
import com.bitzh.modules.chat.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

/**
 * AI 通用对话接口
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    /**
     * 流式多轮对话（SSE）
     *
     * 请求体：{"sessionId": "session-001", "message": "你好，请介绍 Spring AI"}
     */
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@RequestBody ChatRequest request) {
        return chatService.chat(request.getSessionId(), request.getMessage());
    }
}
