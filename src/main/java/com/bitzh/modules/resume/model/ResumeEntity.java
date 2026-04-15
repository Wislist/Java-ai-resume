package com.bitzh.modules.resume.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 简历实体（SHA-256 去重）
 */
@Getter
@Setter
@Entity
@Table(name = "resumes", indexes = {
        @Index(name = "idx_resume_hash", columnList = "file_hash", unique = true)
})
public class ResumeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 文件内容 SHA-256 哈希（去重用） */
    @Column(name = "file_hash", nullable = false, unique = true, length = 64)
    private String fileHash;

    @Column(nullable = false)
    private String originalFilename;

    private Long fileSize;

    private String contentType;

    /** 解析后的简历文本 */
    @Column(columnDefinition = "TEXT")
    private String resumeText;

    /** 分析状态 */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private AnalyzeStatus analyzeStatus = AnalyzeStatus.PENDING;

    @Column(length = 500)
    private String analyzeError;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    private LocalDateTime lastAccessedAt;

    private Integer accessCount = 0;

    @PrePersist
    protected void onCreate() {
        uploadedAt = LocalDateTime.now();
        lastAccessedAt = LocalDateTime.now();
        accessCount = 1;
    }

    public void incrementAccessCount() {
        this.accessCount++;
        this.lastAccessedAt = LocalDateTime.now();
    }

    public enum AnalyzeStatus {
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }
}
