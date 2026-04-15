package com.bitzh.modules.resume.repository;

import com.bitzh.modules.resume.model.ResumeAnalysisEntity;
import com.bitzh.modules.resume.model.ResumeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysisEntity, Long> {
    Optional<ResumeAnalysisEntity> findTopByResumeOrderByAnalyzedAtDesc(ResumeEntity resume);
}
