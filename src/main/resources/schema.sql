-- 启用 pgvector 扩展
CREATE EXTENSION IF NOT EXISTS vector;

-- 简历表
CREATE TABLE IF NOT EXISTS resumes (
    id BIGSERIAL PRIMARY KEY,
    file_hash VARCHAR(64) NOT NULL UNIQUE,
    original_filename VARCHAR(255) NOT NULL,
    file_size BIGINT,
    content_type VARCHAR(100),
    resume_text TEXT,
    analyze_status VARCHAR(20) DEFAULT 'PENDING',
    analyze_error VARCHAR(500),
    uploaded_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_accessed_at TIMESTAMP,
    access_count INT DEFAULT 1
);

-- 简历分析结果表
CREATE TABLE IF NOT EXISTS resume_analyses (
    id BIGSERIAL PRIMARY KEY,
    resume_id BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    overall_score INT,
    content_score INT,
    structure_score INT,
    skill_match_score INT,
    expression_score INT,
    project_score INT,
    summary TEXT,
    strengths_json TEXT,
    suggestions_json TEXT,
    analyzed_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 面试会话表
CREATE TABLE IF NOT EXISTS interview_sessions (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(36) NOT NULL UNIQUE,
    position VARCHAR(100),
    difficulty VARCHAR(16) DEFAULT 'mid',
    resume_id BIGINT,
    total_questions INT,
    current_question_index INT DEFAULT 0,
    status VARCHAR(20) DEFAULT 'CREATED',
    questions_json TEXT,
    overall_score INT,
    overall_feedback TEXT,
    strengths_json TEXT,
    improvements_json TEXT,
    reference_answers_json TEXT,
    evaluate_status VARCHAR(20),
    evaluate_error VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_interview_status_created ON interview_sessions(status, created_at);
CREATE INDEX IF NOT EXISTS idx_interview_resume_created ON interview_sessions(resume_id, created_at);

-- 面试答案表
CREATE TABLE IF NOT EXISTS interview_answers (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT NOT NULL REFERENCES interview_sessions(id) ON DELETE CASCADE,
    question_index INT,
    question TEXT,
    category VARCHAR(50),
    user_answer TEXT,
    score INT,
    feedback TEXT,
    answered_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_answer_session ON interview_answers(session_id, question_index);

-- 知识库文档表
CREATE TABLE IF NOT EXISTS knowledge_bases (
    id BIGSERIAL PRIMARY KEY,
    file_hash VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(100),
    original_filename VARCHAR(255) NOT NULL,
    file_size BIGINT,
    content_type VARCHAR(100),
    vector_status VARCHAR(20) DEFAULT 'PENDING',
    vector_error VARCHAR(500),
    chunk_count INT DEFAULT 0,
    query_count INT DEFAULT 0,
    uploaded_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_accessed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_kb_hash ON knowledge_bases(file_hash);
CREATE INDEX IF NOT EXISTS idx_kb_category ON knowledge_bases(category);
