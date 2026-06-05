package com.chatroom.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;

import java.time.Instant;

@Data
@Entity
@Table(
        name = "t_room_user",
        uniqueConstraints = @UniqueConstraint(columnNames = {"room_id", "user_id"})
)
public class RoomUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id; // Auto increment id

    @Column(name = "room_id", length = 64, nullable = false)
    private String roomId; // Room id

    @Column(name = "user_id", length = 64, nullable = false)
    private String userId; // User id

    @Column(name = "join_time", nullable = false)
    private Long joinTime; // Join timestamp (ms)

    @Column(name = "quit_time")
    private Long quitTime; // Quit timestamp (null means currently in room)

    @Column(name = "last_read_time")
    private Long lastReadTime; // Last read timestamp

    @Column(name = "pinned", nullable = false)
    private Integer pinned = 0; // Conversation pinned flag: 0/1

    @Column(name = "pin_time")
    private Long pinTime; // Pin timestamp for sorting

    @Column(name = "chat_bg_url", length = 512)
    private String chatBgUrl; // Per-user, per-room chat background URL

    @Column(name = "chat_bg_update_time")
    private Long chatBgUpdateTime; // Background update timestamp

    @PrePersist
    public void prePersist() {
        if (this.joinTime == null) {
            this.joinTime = Instant.now().toEpochMilli();
        }
    }
}

