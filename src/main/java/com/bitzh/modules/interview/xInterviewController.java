package com.bitzh.modules.interview;

import com.bitzh.common.result.Result;
import com.bitzh.modules.interview.model.*;
import com.bitzh.modules.interview.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 模拟面试接口
 */
@RestController
@RequestMapping("/api/interview")
@RequiredArgsConstructor
public class xInterviewController {

    private final InterviewService interviewService;

    /**
     * 创建面试会话（生成问题列表）
     *
     * 请求体：{"position": "Java后端工程师", "questionCount": 8, "difficulty": "mid"}
     */
    @PostMapping("/sessions")
    public Result<InterviewSessionDTO> createSession(@Valid @RequestBody CreateInterviewRequest request) {
        return Result.success(interviewService.createSession(request));
    }

    /**
     * 获取面试会话详情（含所有问题）
     */
    @GetMapping("/sessions/{sessionId}")
    public Result<InterviewSessionDTO> getSession(@PathVariable String sessionId) {
        return Result.success(interviewService.getSession(sessionId));
    }

    /**
     * 列出所有面试会话
     */
    @GetMapping("/sessions")
    public Result<List<InterviewSessionDTO>> listSessions() {
        return Result.success(interviewService.listSessions());
    }

    /**
     * 获取当前问题（流式，SSE）
     */
    @GetMapping(value = "/sessions/{sessionId}/question", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> getCurrentQuestion(@PathVariable String sessionId) {
        return interviewService.getCurrentQuestion(sessionId);
    }

    /**
     * 提交回答并获取 AI 评价（流式，SSE）
     *
     * 请求体：{"sessionId": "xxx", "questionIndex": 0, "answer": "我认为..."}
     */
    @PostMapping(value = "/sessions/answer", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> submitAnswer(@Valid @RequestBody SubmitAnswerRequest request) {
        return interviewService.submitAnswer(request);
    }

    /**
     * 结束面试并生成综合评估报告（流式，SSE）
     */
    @PostMapping(value = "/sessions/{sessionId}/complete", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> completeInterview(@PathVariable String sessionId) {
        return interviewService.completeInterview(sessionId);
    }
}
