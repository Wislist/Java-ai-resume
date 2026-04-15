package com.bitzh.modules.interview.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 面试会话实体
 */
@Getter
@Setter
@Entity
@Table(name = "interview_sessions", indexes = {
        @Index(name = "idx_interview_status_created", columnList = "status,created_at"),
        @Index(name = "idx_interview_resume_created", columnList = "resume_id,created_at")
})
public class InterviewSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String sessionId;

    /** 面试方向（如 "Java后端"、"前端"） */
    @Column(length = 100)
    private String position;

    /** 难度级别: junior / mid / senior */
    @Column(length = 16)
    private String difficulty = "mid";

    /** 关联简历 ID（可选，无简历时为通用面试） */
    @Column(name = "resume_id")
    private Long resumeId;

    /** 问题总数 */
    private Integer totalQuestions;

    /** 当前问题索引 */
    private Integer currentQuestionIndex = 0;

    /** 会话状态 */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SessionStatus status = SessionStatus.CREATED;

    /** 问题列表（JSON 格式，含用户回答和评分） */
    @Column(columnDefinition = "TEXT")
    private String questionsJson;

    /** 总分 0-100 */
    private Integer overallScore;

    /** 总体评价 */
    @Column(columnDefinition = "TEXT")
    private String overallFeedback;

    /** 优势（JSON 数组） */
    @Column(columnDefinition = "TEXT")
    private String strengthsJson;

    /** 改进建议（JSON 数组） */
    @Column(columnDefinition = "TEXT")
    private String improvementsJson;

    /** 参考答案（JSON） */
    @Column(columnDefinition = "TEXT")
    private String referenceAnswersJson;

    /** 评估状态 */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EvaluateStatus evaluateStatus;

    /** 评估错误信息 */
    @Column(length = 500)
    private String evaluateError;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime completedAt;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InterviewAnswerEntity> answers = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public enum SessionStatus {
        CREATED,
        IN_PROGRESS,
        COMPLETED,
        EVALUATED
    }

    public enum EvaluateStatus {
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }
}
