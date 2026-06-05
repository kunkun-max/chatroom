package com.chatroom.dto.response;

import lombok.Data;

@Data
public class RoomMemberPrefsDTO {
    private String roomId;
    private String userId;
    private String chatBgUrl;
    private Long chatBgUpdateTime;
}

