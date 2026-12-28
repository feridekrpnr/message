package dev.message.chat;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;

public interface ChatRepository extends JpaRepository<Chat, Long> {
    Optional<Chat> findByUserOneIdAndUserTwoIdAndGroupChatFalse(Long userOneId, Long userTwoId);

    Optional<Chat> findFirstByGroupChatTrueAndChatName(String chatName);

    @Query("""
            select distinct chat from Chat chat
            left join chat.participants participant
            where participant.username = :username
                or chat.userOne.username = :username
                or chat.userTwo.username = :username
                or (chat.groupChat = true and chat.groupVisibility = 'GLOBAL')
            """)
    List<Chat> findAllVisibleToUser(@Param("username") String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select chat from Chat chat where chat.id = :chatId")
    Optional<Chat> findByIdForUpdate(@Param("chatId") Long chatId);
}
