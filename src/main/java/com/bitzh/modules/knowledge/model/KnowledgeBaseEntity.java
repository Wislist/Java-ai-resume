package com.bitzh.modules.knowledge.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 知识库文档实体（含 SHA-256 去重 + 向量化状态）
 */
@Getter
@Setter
@Entity
@Table(name = "knowledge_bases", indexes = {
        @Index(name = "idx_kb_hash", columnList = "file_hash", unique = true),
        @Index(name = "idx_kb_category", columnList = "category")
})
public class KnowledgeBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 文件 SHA-256（去重） */
    @Column(name = "file_hash", nullable = false, unique = true, length = 64)
    private String fileHash;

    /** 用户自定义名称 */
    @Column(nullable = false)
    private String name;

    /** 分类（如"Java面试"、"系统设计"） */
    @Column(length = 100)
    private String category;

    @Column(nullable = false)
    private String originalFilename;

    private Long fileSize;

    private String contentType;

    /** 向量化状态 */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private VectorStatus vectorStatus = VectorStatus.PENDING;

    @Column(length = 500)
    private String vectorError;

    /** 向量分块数量 */
    private Integer chunkCount = 0;

    /** 查询次数 */
    private Integer queryCount = 0;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    private LocalDateTime lastAccessedAt;

    @PrePersist
    protected void onCreate() {
        uploadedAt = LocalDateTime.now();
        lastAccessedAt = LocalDateTime.now();
    }

    public void incrementQueryCount() {
        this.queryCount++;
        this.lastAccessedAt = LocalDateTime.now();
    }

    public enum VectorStatus {
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }
}
