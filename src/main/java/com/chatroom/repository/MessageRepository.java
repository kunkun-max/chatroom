package com.chatroom.repository;

import com.chatroom.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageRepository extends JpaRepository<Message, String> {
    List<Message> findByRoomIdOrderBySendTimeDesc(String roomId, Pageable pageable);

    List<Message> findByRoomIdAndContentContainingIgnoreCaseOrderBySendTimeDesc(String roomId, String keyword, Pageable pageable);

    Page<Message> findPageByRoomIdAndContentContainingIgnoreCaseOrderBySendTimeDesc(String roomId, String keyword, Pageable pageable);

    List<Message> findByRoomIdAndSendTimeGreaterThanOrderBySendTimeAsc(String roomId, Long sendTime, Pageable pageable);

    List<Message> findByRoomIdAndSendTimeLessThanEqualOrderBySendTimeDesc(String roomId, Long sendTime, Pageable pageable);

    List<Message> findByRoomIdAndSendTimeGreaterThanEqualOrderBySendTimeAsc(String roomId, Long sendTime, Pageable pageable);

    Optional<Message> findTopByRoomIdOrderBySendTimeDesc(String roomId);

    @Query(
            value = """
                    SELECT m.*
                    FROM t_message m
                    INNER JOIN (
                        SELECT room_id, MAX(send_time) AS max_time
                        FROM t_message
                        WHERE room_id IN (:roomIds)
                        GROUP BY room_id
                    ) t ON t.room_id = m.room_id AND t.max_time = m.send_time
                    """,
            nativeQuery = true
    )
    List<Message> findLastMessagesByRoomIds(List<String> roomIds);

    @Query(
            value = """
                    SELECT m.room_id AS roomId, COUNT(1) AS unreadCount
                    FROM t_message m
                    INNER JOIN t_room_user ru
                        ON ru.room_id = m.room_id
                        AND ru.user_id = :userId
                        AND ru.quit_time IS NULL
                    WHERE m.room_id IN (:roomIds)
                      AND m.send_time > IFNULL(ru.last_read_time, IFNULL(ru.join_time, 0))
                      AND m.sender_id <> :userId
                    GROUP BY m.room_id
                    """,
            nativeQuery = true
    )
    List<Object[]> countUnreadByUserForRooms(String userId, List<String> roomIds);
}
