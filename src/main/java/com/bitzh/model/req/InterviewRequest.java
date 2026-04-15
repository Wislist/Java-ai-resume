package com.bitzh.model.req;

import lombok.Data;

@Data
public class InterviewRequest {

    /**
     * 面试会话 ID
     */
    private String sessionId;

    /**
     * 候选人回答内容（开始面试时不需要传）
     */
    private String answer;

    /**
     * 目标岗位（开始面试时传入，如"Java后端"）
     */
    private String position;
}
