package safemama.chatbot.repository;

import safemama.chatbot.model.MessageEducatif;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MessageEducatifRepository extends JpaRepository<MessageEducatif, UUID> {
    List<MessageEducatif> findByPublieTrue();
}
