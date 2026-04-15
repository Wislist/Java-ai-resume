package com.bitzh.modules.interview.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 面试会话详情 DTO
 */
public record InterviewSessionDTO(
        String sessionId,
        String position,
        String difficulty,
        int totalQuestions,
        int currentQuestionIndex,
        String status,
        List<InterviewQuestionDTO> questions,
        LocalDateTime createdAt,
        LocalDateTime completedAt
) {
}
