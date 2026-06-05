package com.chatroom.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_room")
public class Room {
    @Id
    @Column(name = "room_id", length = 64)
    private String roomId;

    @Column(name = "room_name", length = 100, nullable = false, unique = true)
    private String roomName;

    @Column(name = "creator_id", length = 64, nullable = false)
    private String creatorId;

    @Column(name = "create_time", nullable = false)
    private Long createTime;

    @Column(name = "is_public", nullable = false)
    private Integer isPublic = 1;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "join_password_hash", length = 120)
    private String joinPasswordHash;

    @Column(name = "room_mode", nullable = false)
    private Integer roomMode = 1;

    @Column(name = "theme_color", length = 20, nullable = false)
    private String themeColor = "#d85b6f";

    @Column(name = "bg_type", nullable = false)
    private Integer bgType = 0;

    @Column(name = "bg_url", length = 512)
    private String bgUrl;

    @Column(name = "cover_url", length = 512)
    private String coverUrl;

    @Column(name = "tags_json", columnDefinition = "json")
    private String tagsJson;

    @Column(name = "mode_config_json", columnDefinition = "json")
    private String modeConfigJson;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", referencedColumnName = "user_id", insertable = false, updatable = false)
    private User creator;

    @PrePersist
    public void prePersist() {
        if (this.createTime == null) {
            this.createTime = Instant.now().toEpochMilli();
        }
    }
}
