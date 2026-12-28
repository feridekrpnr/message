package dev.message.chat;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatReadStateRepository extends JpaRepository<ChatReadState, Long> {
    Optional<ChatReadState> findByChatIdAndUserId(Long chatId, Long userId);
}
