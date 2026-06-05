package com.chatroom.dto.response;

import lombok.Data;

@Data
public class UserProfileDTO {
    private String userId;
    private String username;
    private String nickname;
    private String avatar;
}

