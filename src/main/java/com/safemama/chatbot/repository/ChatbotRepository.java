package com.safemama.chatbot.repository;

import com.safemama.chatbot.model.Chatbot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChatbotRepository extends JpaRepository<Chatbot, UUID> {
    List<Chatbot> findBySessionIdOrderByDateCreationAsc(String sessionId);
}
