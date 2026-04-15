package com.bitzh.model.req;

import lombok.Data;

@Data
public class KnowledgeQueryRequest {

    /**
     * 查询问题
     */
    private String query;

    /**
     * 检索 top-k 文档数量
     */
    private int topK = 3;
}
