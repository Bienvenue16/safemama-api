package com.safemama.chatbot.repository;

import com.safemama.chatbot.model.MessageEducatif;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MessageEducatifRepository extends JpaRepository<MessageEducatif, UUID> {
    List<MessageEducatif> findByPublieTrue();
}
