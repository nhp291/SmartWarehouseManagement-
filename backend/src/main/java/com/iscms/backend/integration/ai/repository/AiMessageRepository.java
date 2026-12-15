package com.iscms.backend.integration.ai.repository;

import com.iscms.backend.integration.ai.entity.AiMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiMessageRepository extends JpaRepository<AiMessage, Long> {

    List<AiMessage> findByConversationIdOrderByCreatedAtAscIdAsc(Long conversationId);

    void deleteByConversationId(Long conversationId);
}
