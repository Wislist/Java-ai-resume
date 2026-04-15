package com.bitzh.modules.resume.service;

import com.bitzh.common.exception.BusinessException;
import com.bitzh.common.exception.ErrorCode;
import com.bitzh.modules.resume.model.ResumeAnalysisEntity;
import com.bitzh.modules.resume.model.ResumeEntity;
import com.bitzh.modules.resume.repository.ResumeAnalysisRepository;
import com.bitzh.modules.resume.repository.ResumeRepository;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Slf4j
@Service
public class ResumeService {

    private static final List<String> SUPPORTED_TYPES = List.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "text/plain"
    );

    private final ChatClient resumeChatClient;
    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository analysisRepository;
    private final Tika tika = new Tika();

    public ResumeService(
            @Qualifier("resumeChatClient") ChatClient resumeChatClient,
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository analysisRepository) {
        this.resumeChatClient = resumeChatClient;
        this.resumeRepository = resumeRepository;
        this.analysisRepository = analysisRepository;
    }

    /**
     * 上传简历（去重 + 解析）并返回简历 ID
     */
    public ResumeEntity upload(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.RESUME_FILE_EMPTY);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.RESUME_UPLOAD_FAILED, "文件读取失败");
        }

        // 检测内容类型
        String contentType = tika.detect(bytes);
        if (SUPPORTED_TYPES.stream().noneMatch(contentType::startsWith)) {
            throw new BusinessException(ErrorCode.RESUME_FILE_TYPE_NOT_SUPPORTED);
        }

        // SHA-256 去重
        String fileHash = sha256(bytes);
        return resumeRepository.findByFileHash(fileHash).map(existing -> {
            existing.incrementAccessCount();
            return resumeRepository.save(existing);
        }).orElseGet(() -> {
            // 解析文本
            String text = parseText(bytes);

            ResumeEntity entity = new ResumeEntity();
            entity.setFileHash(fileHash);
            entity.setOriginalFilename(file.getOriginalFilename());
            entity.setFileSize(file.getSize());
            entity.setContentType(contentType);
            entity.setResumeText(text);
            entity.setAnalyzeStatus(ResumeEntity.AnalyzeStatus.PENDING);
            return resumeRepository.save(entity);
        });
    }

    /**
     * AI 流式简历分析
     */
    public Flux<String> analyze(Long resumeId) {
        ResumeEntity resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESUME_NOT_FOUND));

        if (resume.getResumeText() == null || resume.getResumeText().isBlank()) {
            throw new BusinessException(ErrorCode.RESUME_PARSE_FAILED, "简历内容为空，无法分析");
        }

        resume.setAnalyzeStatus(ResumeEntity.AnalyzeStatus.IN_PROGRESS);
        resumeRepository.save(resume);

        String prompt = String.format("""
                请对以下简历进行全面、专业的分析评估：

                ---简历内容---
                %s
                ---简历结束---

                请按以下维度输出分析报告：

                ## 一、基本信息概览
                （姓名、求职意向、学历、工作年限等）

                ## 二、技术能力评估
                （技能栈完整度、技术深度、与主流技术的匹配程度）

                ## 三、项目经验亮点
                （最具代表性的项目及其技术价值）

                ## 四、工作经历分析
                （职业发展轨迹、稳定性、成长速度）

                ## 五、多维度评分（100分制）
                - 内容完整性：X/25分
                - 结构清晰度：X/20分
                - 技能匹配度：X/25分
                - 表达专业性：X/15分
                - 项目经验：X/15分
                - **综合评分：X/100分**

                ## 六、简历优化建议
                （按优先级列出3-5条具体建议）

                ## 七、综合评价
                （2-3段总结性评语）
                """, resume.getResumeText());

        return resumeChatClient.prompt()
                .user(prompt)
                .stream()
                .content()
                .doOnComplete(() -> {
                    resume.setAnalyzeStatus(ResumeEntity.AnalyzeStatus.COMPLETED);
                    resumeRepository.save(resume);
                    log.info("简历分析完成: resumeId={}", resumeId);
                })
                .doOnError(e -> {
                    resume.setAnalyzeStatus(ResumeEntity.AnalyzeStatus.FAILED);
                    resume.setAnalyzeError(e.getMessage());
                    resumeRepository.save(resume);
                    log.error("简历分析失败: resumeId={}", resumeId, e);
                });
    }

    /**
     * 获取所有简历列表
     */
    public List<ResumeEntity> listAll() {
        return resumeRepository.findAll().stream()
                .sorted((a, b) -> b.getUploadedAt().compareTo(a.getUploadedAt()))
                .toList();
    }

    /**
     * 获取单个简历
     */
    public ResumeEntity getById(Long id) {
        return resumeRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESUME_NOT_FOUND));
    }

    /**
     * 删除简历
     */
    public void delete(Long id) {
        if (!resumeRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.RESUME_NOT_FOUND);
        }
        resumeRepository.deleteById(id);
    }

    // ===== 私有方法 =====

    private String parseText(byte[] bytes) {
        try {
            return tika.parseToString(new java.io.ByteArrayInputStream(bytes));
        } catch (TikaException | IOException e) {
            log.warn("文档解析失败，返回空文本: {}", e.getMessage());
            return "";
        }
    }

    private String sha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
