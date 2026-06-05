package com.chatroom.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class JwtAuthResponse {
    private String token;
    private String tokenType;
    private String userId;
    private String username;
    private String nickname;
    private String avatar;
}

