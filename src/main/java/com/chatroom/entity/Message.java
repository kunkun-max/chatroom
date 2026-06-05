package com.chatroom.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_message")
public class Message {
    @Id
    @Column(name = "message_id", length = 64)
    private String messageId; // Primary key (UUID)

    @Column(name = "sender_id", length = 64, nullable = false)
    private String senderId; // Sender user id

    @Column(name = "sender_name", length = 50, nullable = false)
    private String senderName; // Sender display name (redundant snapshot)

    @Column(name = "room_id", length = 64, nullable = false)
    private String roomId; // Room id

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content; // Message body or image URL

    @Column(name = "send_time", nullable = false)
    private Long sendTime; // Millisecond timestamp

    @Column(name = "type", length = 20, nullable = false)
    private String type = "NORMAL"; // NORMAL / IMAGE / SYSTEM / RECALLED

    @Column(name = "reply_to_id", length = 64)
    private String replyToId; // Quoted target message id

    @Column(name = "recalled", nullable = false)
    private Integer recalled = 0; // 0 normal, 1 recalled

    @Column(name = "recall_time")
    private Long recallTime; // Recall timestamp (ms)

    @PrePersist
    public void prePersist() {
        if (this.sendTime == null) {
            this.sendTime = Instant.now().toEpochMilli();
        }
    }
}

