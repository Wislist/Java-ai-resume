package com.bitzh.modules.interview.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * 创建面试会话请求
 */
public record CreateInterviewRequest(

        @NotBlank(message = "面试方向不能为空")
        String position,            // 面试方向，如 "Java后端工程师"

        @Min(value = 3, message = "题目数量最少3题")
        @Max(value = 20, message = "题目数量最多20题")
        int questionCount,          // 问题总数

        String difficulty,          // 难度: junior / mid / senior

        Long resumeId,              // 关联简历 ID（可选）

        String resumeText           // 简历文本（可选，有简历时提供）
) {
}
