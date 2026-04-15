package com.bitzh.modules.resume;

import com.bitzh.common.result.Result;
import com.bitzh.modules.resume.model.ResumeEntity;
import com.bitzh.modules.resume.service.ResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * 智能简历分析接口
 */
@RestController
@RequestMapping("/api/resume")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    /**
     * 上传简历（支持 PDF/DOCX/DOC/TXT），返回简历 ID
     *
     * 请求：multipart/form-data，字段名 file
     */
    @PostMapping("/upload")
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        ResumeEntity resume = resumeService.upload(file);
        return Result.success(Map.of(
                "resumeId", resume.getId(),
                "filename", resume.getOriginalFilename(),
                "analyzeStatus", resume.getAnalyzeStatus().name()
        ));
    }

    /**
     * AI 流式分析简历（SSE）
     *
     * 先调用 /upload 获取 resumeId，再调用本接口
     */
    @PostMapping(value = "/{resumeId}/analyze", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> analyze(@PathVariable Long resumeId) {
        return resumeService.analyze(resumeId);
    }

    /**
     * 上传并直接分析（一步完成，SSE 流式返回分析报告）
     *
     * 请求：multipart/form-data，字段名 file
     */
    @PostMapping(value = "/upload-and-analyze", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> uploadAndAnalyze(@RequestParam("file") MultipartFile file) {
        ResumeEntity resume = resumeService.upload(file);
        return resumeService.analyze(resume.getId());
    }

    /**
     * 列出所有简历
     */
    @GetMapping
    public Result<List<Map<String, Object>>> listAll() {
        List<Map<String, Object>> list = resumeService.listAll().stream()
                .map(r -> Map.<String, Object>of(
                        "id", r.getId(),
                        "filename", r.getOriginalFilename(),
                        "fileSize", r.getFileSize(),
                        "analyzeStatus", r.getAnalyzeStatus().name(),
                        "uploadedAt", r.getUploadedAt().toString(),
                        "accessCount", r.getAccessCount()
                ))
                .toList();
        return Result.success(list);
    }

    /**
     * 删除简历
     */
    @DeleteMapping("/{resumeId}")
    public Result<Void> delete(@PathVariable Long resumeId) {
        resumeService.delete(resumeId);
        return Result.success();
    }
}
