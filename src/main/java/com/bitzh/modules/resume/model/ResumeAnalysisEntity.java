package com.bitzh.modules.resume.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 简历分析结果实体（多维度评分）
 */
@Getter
@Setter
@Entity
@Table(name = "resume_analyses")
public class ResumeAnalysisEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id", nullable = false)
    private ResumeEntity resume;

    /** 总分 0-100 */
    private Integer overallScore;

    /** 内容完整性 0-25 */
    private Integer contentScore;

    /** 结构清晰度 0-20 */
    private Integer structureScore;

    /** 技能匹配度 0-25 */
    private Integer skillMatchScore;

    /** 表达专业性 0-15 */
    private Integer expressionScore;

    /** 项目经验 0-15 */
    private Integer projectScore;

    /** 简历摘要 */
    @Column(columnDefinition = "TEXT")
    private String summary;

    /** 优势（JSON 数组） */
    @Column(columnDefinition = "TEXT")
    private String strengthsJson;

    /** 改进建议（JSON 数组，含优先级） */
    @Column(columnDefinition = "TEXT")
    private String suggestionsJson;

    @Column(nullable = false)
    private LocalDateTime analyzedAt;

    @PrePersist
    protected void onCreate() {
        analyzedAt = LocalDateTime.now();
    }
}
