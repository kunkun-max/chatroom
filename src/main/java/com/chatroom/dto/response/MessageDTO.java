package com.chatroom.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MessageDTO {
    private String messageId;
    private String clientMessageId;
    private String senderId;
    private String senderName;
    private String roomId;
    private String content;
    private Long sendTime;
    private String type;
    private String replyToMessageId;
    private Integer recalled;
}
