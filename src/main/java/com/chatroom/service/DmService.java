package com.chatroom.service;

import com.chatroom.dto.response.DmConversationDTO;

import java.util.List;

public interface DmService {
    DmConversationDTO getOrCreateConversation(String currentUserId, String peerUserId);

    List<DmConversationDTO> listConversations(String currentUserId);

    void pinConversation(String currentUserId, String roomId, Integer pinned);

    void markConversationRead(String currentUserId, String roomId);
}
