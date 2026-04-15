package com.bitzh.modules.interview.repository;

import com.bitzh.modules.interview.model.InterviewSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InterviewSessionRepository extends JpaRepository<InterviewSessionEntity, Long> {
    Optional<InterviewSessionEntity> findBySessionId(String sessionId);
}
