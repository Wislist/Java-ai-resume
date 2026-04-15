package com.bitzh.modules.interview.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 面试单题答案实体
 */
@Getter
@Setter
@Entity
@Table(name = "interview_answers", indexes = {
        @Index(name = "idx_answer_session", columnList = "session_id,question_index")
})
public class InterviewAnswerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private InterviewSessionEntity session;

    /** 问题索引 */
    private Integer questionIndex;

    /** 问题内容 */
    @Column(columnDefinition = "TEXT")
    private String question;

    /** 问题类型（如 "Java基础"） */
    @Column(length = 50)
    private String category;

    /** 用户回答 */
    @Column(columnDefinition = "TEXT")
    private String userAnswer;

    /** AI 评分 0-100 */
    private Integer score;

    /** AI 评价 */
    @Column(columnDefinition = "TEXT")
    private String feedback;

    private LocalDateTime answeredAt = LocalDateTime.now();
}
