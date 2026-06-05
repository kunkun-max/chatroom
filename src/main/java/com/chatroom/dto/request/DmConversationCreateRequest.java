package com.chatroom.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DmConversationCreateRequest {
    @NotBlank(message = "peerUserId cannot be blank")
    private String peerUserId;
}
