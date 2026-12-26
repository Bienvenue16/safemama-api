package com.safemama.chatbot.repository;

import com.safemama.chatbot.model.Chatbot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface ChatbotRepository extends JpaRepository<Chatbot, UUID> {
    List<Chatbot> findBySessionIdOrderByDateCreationAsc(String sessionId);

    boolean existsBySessionIdAndUtilisateurIdNot(String sessionId, Long utilisateurId);

    @Query("SELECT COUNT(DISTINCT c.sessionId) FROM Chatbot c")
    long countDistinctSessions();

    long countByOrientationCspsEffectueeTrue();

    @Query("SELECT c.graviteDetectee, COUNT(c) FROM Chatbot c GROUP BY c.graviteDetectee")
    List<Object[]> countGroupByGravite();
}
