package com.bitzh.modules.interview.model;

/**
 * 面试问题 DTO
 */
public record InterviewQuestionDTO(
        int questionIndex,
        String question,
        String category,        // 问题类别，如 "Java基础"、"数据库"
        String userAnswer,
        Integer score,
        String feedback,
        boolean isFollowUp,
        Integer parentQuestionIndex
) {
    public static InterviewQuestionDTO create(int index, String question, String category) {
        return new InterviewQuestionDTO(index, question, category, null, null, null, false, null);
    }

    public InterviewQuestionDTO withAnswer(String answer) {
        return new InterviewQuestionDTO(questionIndex, question, category, answer, score, feedback, isFollowUp, parentQuestionIndex);
    }

    public InterviewQuestionDTO withEvaluation(int score, String feedback) {
        return new InterviewQuestionDTO(questionIndex, question, category, userAnswer, score, feedback, isFollowUp, parentQuestionIndex);
    }
}
