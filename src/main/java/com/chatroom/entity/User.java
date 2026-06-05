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
@Table(name = "t_user")
public class User {
    @Id
    @Column(name = "user_id", length = 64)
    private String userId; // Primary key (UUID)

    @Column(name = "username", length = 50, nullable = false, unique = true)
    private String username; // Login username

    @Column(name = "password", length = 100, nullable = false)
    private String password; // BCrypt password hash

    @Column(name = "avatar", length = 255)
    private String avatar; // Avatar URL (optional)

    @Column(name = "nickname", length = 50)
    private String nickname; // Nickname (optional)

    @Column(name = "create_time", nullable = false)
    private Long createTime; // Create timestamp (ms)

    @Column(name = "last_login_time")
    private Long lastLoginTime; // Last login timestamp (ms)

    @PrePersist
    public void prePersist() {
        if (this.createTime == null) {
            this.createTime = Instant.now().toEpochMilli();
        }
    }
}