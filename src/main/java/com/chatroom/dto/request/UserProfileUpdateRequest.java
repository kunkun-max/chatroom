package com.chatroom.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserProfileUpdateRequest {
    @Size(max = 50, message = "nickname max length is 50")
    private String nickname;

    @Size(max = 255, message = "avatar url max length is 255")
    private String avatar;
}

