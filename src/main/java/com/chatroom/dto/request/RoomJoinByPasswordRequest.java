package com.chatroom.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RoomJoinByPasswordRequest {
    @NotBlank(message = "password cannot be blank")
    private String password;
}
