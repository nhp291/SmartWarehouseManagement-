package com.iscms.backend.integration.ai.repository;

import com.iscms.backend.integration.ai.entity.AiRecommendation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiRecommendationRepository extends JpaRepository<AiRecommendation, Long> {

    Page<AiRecommendation> findByRecommendationTypeOrderByCreatedAtDesc(String recommendationType, Pageable pageable);

    Page<AiRecommendation> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
