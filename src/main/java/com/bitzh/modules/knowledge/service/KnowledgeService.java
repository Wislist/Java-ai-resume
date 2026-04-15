package com.bitzh.modules.knowledge.service;

import com.bitzh.common.exception.BusinessException;
import com.bitzh.common.exception.ErrorCode;
import com.bitzh.modules.knowledge.model.KnowledgeBaseEntity;
import com.bitzh.modules.knowledge.repository.KnowledgeBaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private static final List<String> SUPPORTED_TYPES = List.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "text/plain",
            "text/markdown"
    );

    private final VectorStore vectorStore;
    private final ChatClient chatClient;
    private final KnowledgeBaseRepository knowledgeRepository;
    private final TokenTextSplitter textSplitter;
    private final Tika tika = new Tika();

    /**
     * 上传文档到知识库（去重 + 向量化）
     */
    public KnowledgeBaseEntity upload(MultipartFile file, String name, String category) {
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_UPLOAD_FAILED, "文件为空");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_UPLOAD_FAILED, "文件读取失败");
        }

        String contentType = tika.detect(bytes);
        if (SUPPORTED_TYPES.stream().noneMatch(contentType::startsWith)) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_UPLOAD_FAILED,
                    "不支持的文件类型，请上传 PDF/DOCX/DOC/TXT/MD 文件");
        }

        // SHA-256 去重
        String fileHash = sha256(bytes);
        if (knowledgeRepository.findByFileHash(fileHash).isPresent()) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_DUPLICATE);
        }

        // 解析文本
        String text = parseText(bytes);
        if (text.isBlank()) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_PARSE_FAILED, "文档内容为空");
        }

        // 保存元数据
        KnowledgeBaseEntity entity = new KnowledgeBaseEntity();
        entity.setFileHash(fileHash);
        entity.setName(name != null && !name.isBlank() ? name : file.getOriginalFilename());
        entity.setCategory(category);
        entity.setOriginalFilename(file.getOriginalFilename());
        entity.setFileSize(file.getSize());
        entity.setContentType(contentType);
        entity.setVectorStatus(KnowledgeBaseEntity.VectorStatus.IN_PROGRESS);
        entity = knowledgeRepository.save(entity);

        // 向量化并入库
        try {
            List<Document> docs = List.of(new Document(text, Map.of(
                    "source", entity.getName(),
                    "kb_id", String.valueOf(entity.getId()),
                    "category", category != null ? category : ""
            )));
            List<Document> chunks = textSplitter.apply(docs);
            vectorStore.add(chunks);

            entity.setVectorStatus(KnowledgeBaseEntity.VectorStatus.COMPLETED);
            entity.setChunkCount(chunks.size());
            log.info("文档向量化完成: name={}, chunks={}", entity.getName(), chunks.size());
        } catch (Exception e) {
            entity.setVectorStatus(KnowledgeBaseEntity.VectorStatus.FAILED);
            entity.setVectorError(e.getMessage());
            log.error("文档向量化失败: name={}", entity.getName(), e);
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_VECTORIZATION_FAILED, e.getMessage());
        } finally {
            knowledgeRepository.save(entity);
        }

        return entity;
    }

    /**
     * RAG 查询（检索增强 + 流式回答）
     *
     * @param query 用户问题
     * @param topK  检索文档块数量
     */
    public Flux<String> query(String query, int topK) {
        // 1. 向量相似度检索
        List<Document> docs = vectorStore.similaritySearch(
                SearchRequest.builder().query(query).topK(topK).similarityThreshold(0.3).build());

        if (docs.isEmpty()) {
            return Flux.just("未在知识库中找到相关内容，请尝试换个问题或上传相关文档后再试。");
        }

        // 2. 拼接上下文
        String context = docs.stream()
                .map(doc -> {
                    String src = (String) doc.getMetadata().getOrDefault("source", "未知来源");
                    return String.format("【来源：%s】\n%s", src, doc.getText());
                })
                .collect(Collectors.joining("\n\n---\n\n"));

        // 3. 更新查询次数（异步不阻塞主流程）
        docs.stream()
                .map(d -> d.getMetadata().get("kb_id"))
                .filter(id -> id != null)
                .map(id -> {
                    try {
                        return Long.parseLong(id.toString());
                    } catch (NumberFormatException e) {
                        return null;
                    }
                })
                .filter(id -> id != null)
                .distinct()
                .forEach(id -> knowledgeRepository.findById(id).ifPresent(kb -> {
                    kb.incrementQueryCount();
                    knowledgeRepository.save(kb);
                }));

        // 4. 构建 RAG prompt
        String prompt = String.format("""
                请根据以下知识库内容回答用户问题。
                如果知识库内容不足以完整回答，可基于你的知识进行补充，但请注明哪部分来自知识库、哪部分是补充。

                【知识库内容】
                %s

                【用户问题】
                %s
                """, context, query);

        return chatClient.prompt()
                .user(prompt)
                .stream()
                .content();
    }

    /**
     * 获取所有文档列表
     */
    public List<KnowledgeBaseEntity> listAll() {
        return knowledgeRepository.findAll().stream()
                .sorted((a, b) -> b.getUploadedAt().compareTo(a.getUploadedAt()))
                .toList();
    }

    /**
     * 获取所有分类
     */
    public List<String> listCategories() {
        return knowledgeRepository.findAllCategories();
    }

    /**
     * 按分类查询文档
     */
    public List<KnowledgeBaseEntity> listByCategory(String category) {
        return knowledgeRepository.findByCategoryOrderByUploadedAtDesc(category);
    }

    /**
     * 删除文档
     */
    public void delete(Long id) {
        KnowledgeBaseEntity entity = knowledgeRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND));
        knowledgeRepository.delete(entity);
        log.info("知识库文档已删除: id={}, name={}", id, entity.getName());
    }

    // ===== 私有方法 =====

    private String parseText(byte[] bytes) {
        try {
            return tika.parseToString(new ByteArrayInputStream(bytes));
        } catch (TikaException | IOException e) {
            log.warn("文档解析失败: {}", e.getMessage());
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
