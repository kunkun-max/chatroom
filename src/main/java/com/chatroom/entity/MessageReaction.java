package com.chatroom.entity;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(
        name = "t_message_reaction",
        uniqueConstraints = @UniqueConstraint(name = "uk_msg_user_emoji", columnNames = {"message_id", "user_id", "emoji"})
)
public class MessageReaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "message_id", length = 64, nullable = false)
    private String messageId;

    @Column(name = "room_id", length = 64, nullable = false)
    private String roomId;

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId;

    @Column(name = "emoji", length = 32, nullable = false)
    private String emoji;

    @Column(name = "create_time", nullable = false)
    private Long createTime;
}

