package com.chatroom.repository;

import com.chatroom.entity.MessageReaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageReactionRepository extends JpaRepository<MessageReaction, Long> {
    boolean existsByMessageIdAndUserIdAndEmoji(String messageId, String userId, String emoji);

    void deleteByMessageIdAndUserIdAndEmoji(String messageId, String userId, String emoji);

    @Query(
            value = """
                    SELECT emoji, COUNT(1) AS cnt
                    FROM t_message_reaction
                    WHERE message_id = :messageId
                    GROUP BY emoji
                    """,
            nativeQuery = true
    )
    List<Object[]> countByEmojiForMessage(String messageId);

    @Query(
            value = """
                    SELECT message_id, emoji, COUNT(1) AS cnt
                    FROM t_message_reaction
                    WHERE message_id IN (:messageIds)
                    GROUP BY message_id, emoji
                    """,
            nativeQuery = true
    )
    List<Object[]> countByEmojiForMessages(List<String> messageIds);
}

