package dev.message.chat;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByChatIdOrderBySentAtAsc(Long chatId);

    List<ChatMessage> findByChatIdOrderByIdAsc(Long chatId);

    List<ChatMessage> findByChatIdOrderByIdDesc(Long chatId, Pageable pageable);

    List<ChatMessage> findByChatIdAndIdLessThanOrderByIdDesc(Long chatId, Long beforeId, Pageable pageable);

    Optional<ChatMessage> findFirstByChatIdOrderByIdDesc(Long chatId);

    @Query(value = """
            select count(*)
            from chat_messages message
            left join chat_read_states read_state
              on read_state.chat_id = message.chat_id
             and read_state.user_id = :userId
            where message.chat_id = :chatId
              and message.sender_id <> :userId
              and message.id > coalesce(read_state.last_read_message_id, 0)
            """, nativeQuery = true)
    long countUnreadForUser(@Param("chatId") Long chatId, @Param("userId") Long userId);
}
