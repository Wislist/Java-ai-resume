package com.bitzh.modules.interview.service;

import com.bitzh.common.exception.BusinessException;
import com.bitzh.common.exception.ErrorCode;
import com.bitzh.modules.interview.model.*;
import com.bitzh.modules.interview.repository.InterviewSessionRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class InterviewService {

    private final ChatClient interviewChatClient;
    private final InterviewSessionRepository sessionRepository;
    private final ObjectMapper objectMapper;

    public InterviewService(
            @Qualifier("interviewChatClient") ChatClient interviewChatClient,
            InterviewSessionRepository sessionRepository,
            ObjectMapper objectMapper) {
        this.interviewChatClient = interviewChatClient;
        this.sessionRepository = sessionRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 创建面试会话并生成问题列表
     */
    public InterviewSessionDTO createSession(CreateInterviewRequest request) {
        String sessionId = UUID.randomUUID().toString();
        String difficulty = request.difficulty() != null ? request.difficulty() : "mid";

        // 生成面试问题列表
        List<InterviewQuestionDTO> questions = generateQuestions(
                request.position(), request.questionCount(), difficulty, request.resumeText());

        // 保存会话
        InterviewSessionEntity session = new InterviewSessionEntity();
        session.setSessionId(sessionId);
        session.setPosition(request.position());
        session.setDifficulty(difficulty);
        session.setResumeId(request.resumeId());
        session.setTotalQuestions(questions.size());
        session.setStatus(InterviewSessionEntity.SessionStatus.IN_PROGRESS);
        session.setQuestionsJson(toJson(questions));
        sessionRepository.save(session);

        log.info("面试会话已创建: sessionId={}, position={}, questions={}", sessionId, request.position(), questions.size());
        return toDTO(session, questions);
    }

    /**
     * 获取面试会话（含当前问题）
     */
    public InterviewSessionDTO getSession(String sessionId) {
        InterviewSessionEntity session = findSession(sessionId);
        List<InterviewQuestionDTO> questions = fromJson(session.getQuestionsJson());
        return toDTO(session, questions);
    }

    /**
     * 获取当前问题（流式返回当前问题文本）
     */
    public Flux<String> getCurrentQuestion(String sessionId) {
        InterviewSessionEntity session = findSession(sessionId);
        if (session.getStatus() == InterviewSessionEntity.SessionStatus.COMPLETED
                || session.getStatus() == InterviewSessionEntity.SessionStatus.EVALUATED) {
            return Flux.just("面试已结束。");
        }
        List<InterviewQuestionDTO> questions = fromJson(session.getQuestionsJson());
        int idx = session.getCurrentQuestionIndex();
        if (idx >= questions.size()) {
            return Flux.just("所有问题已回答完毕，请调用 /complete 结束面试。");
        }
        InterviewQuestionDTO q = questions.get(idx);
        return Flux.just(String.format("**第 %d 题（%s）**\n\n%s",
                idx + 1, q.category(), q.question()));
    }

    /**
     * 提交答案并流式返回 AI 评价
     */
    public Flux<String> submitAnswer(SubmitAnswerRequest request) {
        InterviewSessionEntity session = findSession(request.sessionId());

        if (session.getStatus() == InterviewSessionEntity.SessionStatus.COMPLETED
                || session.getStatus() == InterviewSessionEntity.SessionStatus.EVALUATED) {
            throw new BusinessException(ErrorCode.INTERVIEW_ALREADY_COMPLETED);
        }

        List<InterviewQuestionDTO> questions = fromJson(session.getQuestionsJson());
        int idx = request.questionIndex();
        if (idx < 0 || idx >= questions.size()) {
            throw new BusinessException(ErrorCode.INTERVIEW_QUESTION_NOT_FOUND);
        }

        // 记录用户答案
        questions.set(idx, questions.get(idx).withAnswer(request.answer()));

        // 更新进度
        int nextIdx = idx + 1;
        session.setCurrentQuestionIndex(nextIdx);
        session.setQuestionsJson(toJson(questions));
        sessionRepository.save(session);

        // AI 流式评价当前答案
        InterviewQuestionDTO q = questions.get(idx);
        String evalPrompt = String.format("""
                你是一位专业的技术面试官，请对以下面试回答进行简洁评价：

                **问题**（%s）：%s

                **候选人回答**：%s

                请给出：
                1. 评分（0-100分）
                2. 简要点评（优点和不足）
                3. 如果还有下一题，用"---"分隔后给出第 %d 题的问题

                %s
                """,
                q.category(), q.question(), request.answer(),
                nextIdx + 1,
                nextIdx < questions.size()
                        ? "下一题（" + questions.get(nextIdx).category() + "）：" + questions.get(nextIdx).question()
                        : "本题是最后一题，评价完后提示候选人调用 /complete 结束面试。");

        return interviewChatClient.prompt()
                .system("你是专业的技术面试官，回答简洁专业，用中文回复。")
                .user(evalPrompt)
                .advisors(advisor -> advisor.param("chat_memory_conversation_id", request.sessionId()))
                .stream()
                .content();
    }

    /**
     * 结束面试并生成评估报告
     */
    public Flux<String> completeInterview(String sessionId) {
        InterviewSessionEntity session = findSession(sessionId);

        if (session.getStatus() == InterviewSessionEntity.SessionStatus.EVALUATED) {
            throw new BusinessException(ErrorCode.INTERVIEW_ALREADY_COMPLETED);
        }

        List<InterviewQuestionDTO> questions = fromJson(session.getQuestionsJson());

        // 构建所有问答的摘要
        StringBuilder qa = new StringBuilder();
        for (InterviewQuestionDTO q : questions) {
            qa.append(String.format("【%s】%s\n回答：%s\n\n",
                    q.category(), q.question(),
                    q.userAnswer() != null ? q.userAnswer() : "（未回答）"));
        }

        String reportPrompt = String.format("""
                请对以下面试（岗位：%s，难度：%s）进行综合评估：

                %s

                请输出以下内容：
                1. **综合评分**（0-100分）及等级
                2. **各方向得分**（列出每个知识点的得分）
                3. **候选人优势**（3-5点）
                4. **改进建议**（3-5点，优先级排序）
                5. **总体评价**（2-3段）
                6. **每题参考答案要点**
                """,
                session.getPosition(), session.getDifficulty(), qa);

        // 更新状态
        session.setStatus(InterviewSessionEntity.SessionStatus.COMPLETED);
        session.setEvaluateStatus(InterviewSessionEntity.EvaluateStatus.IN_PROGRESS);
        session.setCompletedAt(LocalDateTime.now());
        sessionRepository.save(session);

        return interviewChatClient.prompt()
                .system("你是专业的技术面试官，给出客观、详细的面试评估报告，用中文回复。")
                .user(reportPrompt)
                .stream()
                .content()
                .doOnComplete(() -> {
                    session.setEvaluateStatus(InterviewSessionEntity.EvaluateStatus.COMPLETED);
                    session.setStatus(InterviewSessionEntity.SessionStatus.EVALUATED);
                    sessionRepository.save(session);
                    log.info("面试评估完成: sessionId={}", sessionId);
                });
    }

    /**
     * 列出所有面试会话（最近20条）
     */
    public List<InterviewSessionDTO> listSessions() {
        return sessionRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(20)
                .map(s -> toDTO(s, fromJson(s.getQuestionsJson())))
                .toList();
    }

    // ===== 私有方法 =====

    private List<InterviewQuestionDTO> generateQuestions(
            String position, int count, String difficulty, String resumeText) {

        String prompt = String.format("""
                你是一位资深%s面试官，请为【%s难度】的候选人生成 %d 道面试题。

                要求：
                1. 覆盖多个知识方向（基础、数据库、框架、系统设计、项目经验等）
                2. 难度与 %s 级别匹配（junior=初级、mid=中级、senior=高级）
                3. 严格按以下 JSON 数组格式输出，不要有其他任何文字：

                [
                  {"questionIndex": 0, "question": "问题内容", "category": "Java基础"},
                  {"questionIndex": 1, "question": "问题内容", "category": "数据库"}
                ]

                %s
                """,
                position, difficulty, count, difficulty,
                resumeText != null && !resumeText.isBlank()
                        ? "\n候选人简历信息（请结合简历出题）：\n" + resumeText.substring(0, Math.min(resumeText.length(), 1000))
                        : "");

        try {
            String json = interviewChatClient.prompt()
                    .system("你是专业面试官，只输出 JSON 数组，不输出其他任何内容。")
                    .user(prompt)
                    .call()
                    .content();

            // 提取 JSON 数组
            int start = json.indexOf('[');
            int end = json.lastIndexOf(']');
            if (start >= 0 && end > start) {
                json = json.substring(start, end + 1);
            }
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.error("问题生成失败，使用默认题目: {}", e.getMessage());
            return generateFallbackQuestions(position, count);
        }
    }

    private List<InterviewQuestionDTO> generateFallbackQuestions(String position, int count) {
        List<InterviewQuestionDTO> questions = new ArrayList<>();
        String[][] defaults = {
                {"Java基础", "请介绍 Java 中的 HashMap 的实现原理？"},
                {"Java基础", "说说 JVM 的垃圾回收机制？"},
                {"多线程", "什么是线程安全？如何实现线程安全？"},
                {"数据库", "说说 MySQL 的索引类型及使用场景？"},
                {"数据库", "什么是数据库事务？事务的四大特性是什么？"},
                {"Spring", "Spring IoC 和 AOP 的原理是什么？"},
                {"Spring", "Spring Boot 的自动配置原理是什么？"},
                {"系统设计", "如何设计一个高并发的系统？"},
                {"分布式", "分布式系统中如何保证数据一致性？"},
                {"项目经验", "请介绍你做过的最有挑战的项目？"}
        };
        for (int i = 0; i < Math.min(count, defaults.length); i++) {
            questions.add(InterviewQuestionDTO.create(i, defaults[i][1], defaults[i][0]));
        }
        return questions;
    }

    private InterviewSessionEntity findSession(String sessionId) {
        return sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INTERVIEW_SESSION_NOT_FOUND));
    }

    private InterviewSessionDTO toDTO(InterviewSessionEntity session, List<InterviewQuestionDTO> questions) {
        return new InterviewSessionDTO(
                session.getSessionId(),
                session.getPosition(),
                session.getDifficulty(),
                session.getTotalQuestions(),
                session.getCurrentQuestionIndex(),
                session.getStatus().name(),
                questions,
                session.getCreatedAt(),
                session.getCompletedAt()
        );
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<InterviewQuestionDTO> fromJson(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
