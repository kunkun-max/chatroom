package com.chatroom.dto.request;

import lombok.Data;

@Data
public class RoomMemberPrefsUpdateRequest {
    // Empty or null means reset to default.
    private String chatBgUrl;
}

