package com.bitzh.modules.knowledge;

import com.bitzh.common.result.Result;
import com.bitzh.modules.knowledge.model.KnowledgeBaseEntity;
import com.bitzh.modules.knowledge.service.KnowledgeService;
import com.bitzh.model.req.KnowledgeQueryRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * 知识库 RAG 接口
 */
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    /**
     * 上传文档到知识库（支持 PDF/DOCX/DOC/TXT/MD）
     *
     * 请求：multipart/form-data，字段 file / name / category
     */
    @PostMapping("/upload")
    public Result<Map<String, Object>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "category", required = false) String category) {
        KnowledgeBaseEntity entity = knowledgeService.upload(file, name, category);
        return Result.success(Map.of(
                "id", entity.getId(),
                "name", entity.getName(),
                "category", entity.getCategory() != null ? entity.getCategory() : "",
                "chunkCount", entity.getChunkCount(),
                "vectorStatus", entity.getVectorStatus().name()
        ));
    }

    /**
     * RAG 查询（流式回答，SSE）
     *
     * 请求体：{"query": "Spring AI 如何接入 DeepSeek?", "topK": 5}
     */
    @PostMapping(value = "/query", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> query(@RequestBody KnowledgeQueryRequest request) {
        return knowledgeService.query(request.getQuery(), request.getTopK());
    }

    /**
     * 获取知识库文档列表
     */
    @GetMapping
    public Result<List<Map<String, Object>>> listAll() {
        List<Map<String, Object>> list = knowledgeService.listAll().stream()
                .map(k -> Map.<String, Object>of(
                        "id", k.getId(),
                        "name", k.getName(),
                        "category", k.getCategory() != null ? k.getCategory() : "",
                        "originalFilename", k.getOriginalFilename(),
                        "fileSize", k.getFileSize(),
                        "vectorStatus", k.getVectorStatus().name(),
                        "chunkCount", k.getChunkCount(),
                        "queryCount", k.getQueryCount(),
                        "uploadedAt", k.getUploadedAt().toString()
                ))
                .toList();
        return Result.success(list);
    }

    /**
     * 获取所有分类
     */
    @GetMapping("/categories")
    public Result<List<String>> listCategories() {
        return Result.success(knowledgeService.listCategories());
    }

    /**
     * 按分类筛选文档
     */
    @GetMapping("/category/{category}")
    public Result<List<Map<String, Object>>> listByCategory(@PathVariable String category) {
        List<Map<String, Object>> list = knowledgeService.listByCategory(category).stream()
                .map(k -> Map.<String, Object>of(
                        "id", k.getId(),
                        "name", k.getName(),
                        "chunkCount", k.getChunkCount(),
                        "uploadedAt", k.getUploadedAt().toString()
                ))
                .toList();
        return Result.success(list);
    }

    /**
     * 删除知识库文档
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        knowledgeService.delete(id);
        return Result.success();
    }
}
