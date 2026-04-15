package com.bitzh.model.req;

import lombok.Data;

@Data
public class ChatRequest {

    /**
     * 会话 ID，用于多轮对话记忆隔离
     */
    private String sessionId;

    /**
     * 用户消息内容
     */
    private String message;
}
