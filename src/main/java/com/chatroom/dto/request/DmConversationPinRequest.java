package com.chatroom.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DmConversationPinRequest {
    @NotNull(message = "pinned is required")
    private Integer pinned; // 0/1
}

