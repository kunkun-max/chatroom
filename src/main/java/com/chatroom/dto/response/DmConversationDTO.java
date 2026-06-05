package com.chatroom.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DmConversationDTO {
    private String roomId;
    private String peerUserId;
    private String peerUsername;
    private String peerAvatar;
    private Boolean peerOnline;
    private String lastMessagePreview;
    private Long lastMessageTime;
    private Long lastActiveTime;
    private Integer unreadCount;
    private Integer pinned;
    private Long pinTime;
}
