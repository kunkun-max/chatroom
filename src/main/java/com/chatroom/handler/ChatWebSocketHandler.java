package com.chatroom.handler;

import com.chatroom.dto.response.MessageDTO;
import com.chatroom.presence.PresenceTracker;
import com.chatroom.service.MessageService;
import com.chatroom.service.RoomService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final MessageService messageService;
    private final RoomService roomService;
    private final PresenceTracker presenceTracker;
    private final Map<String, Set<WebSocketSession>> roomSessions = new ConcurrentHashMap<>();

    public ChatWebSocketHandler(
            ObjectMapper objectMapper,
            MessageService messageService,
            RoomService roomService,
            PresenceTracker presenceTracker
    ) {
        this.objectMapper = objectMapper;
        this.messageService = messageService;
        this.roomService = roomService;
        this.presenceTracker = presenceTracker;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String roomId = getAttributeAsString(session, "roomId");
        String userId = getAttributeAsString(session, "userId");
        String displayName = getAttributeAsString(session, "displayName");
        String avatar = getAttributeAsString(session, "avatar");
        if (roomId == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        roomSessions.computeIfAbsent(roomId, key -> ConcurrentHashMap.newKeySet()).add(session);

        if (userId != null) {
            presenceTracker.join(roomId, userId, displayName, avatar);
            broadcastPresence(roomId);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String roomId = getAttributeAsString(session, "roomId");
        String userId = getAttributeAsString(session, "userId");
        String displayName = getAttributeAsString(session, "displayName");

        if (roomId == null || userId == null || displayName == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        MessageDTO incoming = objectMapper.readValue(message.getPayload(), MessageDTO.class);
        if (incoming.getContent() == null || incoming.getContent().trim().isEmpty()) {
            return;
        }
        String trimmedContent = incoming.getContent().trim();

        int maxTextLength = extractIntConfig(roomId, "maxTextLength", 2000);
        if ("NORMAL".equalsIgnoreCase(incoming.getType()) && trimmedContent.length() > maxTextLength) {
            sendSystemNotice(session, roomId, incoming.getClientMessageId(), "Message too long. Max length is " + maxTextLength + ".");
            return;
        }

        MessageDTO sanitized = MessageDTO.builder()
                .clientMessageId(incoming.getClientMessageId())
                .senderId(userId)
                .senderName(displayName)
                .roomId(roomId)
                .content(trimmedContent)
                .type(incoming.getType() == null || incoming.getType().isBlank() ? "NORMAL" : incoming.getType())
                .sendTime(System.currentTimeMillis())
                .replyToMessageId(incoming.getReplyToMessageId())
                .build();

        var saved = messageService.saveMessage(sanitized);
        sanitized.setMessageId(saved.getMessageId());
        sanitized.setRecalled(saved.getRecalled());

        String payload = objectMapper.writeValueAsString(sanitized);
        broadcastToRoom(roomId, payload);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String roomId = getAttributeAsString(session, "roomId");
        String userId = getAttributeAsString(session, "userId");
        if (roomId == null) {
            return;
        }
        Set<WebSocketSession> sessions = roomSessions.get(roomId);
        if (sessions == null) {
            return;
        }
        sessions.remove(session);
        if (sessions.isEmpty()) {
            roomSessions.remove(roomId);
        }

        if (userId != null) {
            presenceTracker.leave(roomId, userId);
            broadcastPresence(roomId);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    private void broadcastToRoom(String roomId, String payload) {
        Set<WebSocketSession> sessions = roomSessions.get(roomId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }

        for (WebSocketSession wsSession : sessions) {
            if (!wsSession.isOpen()) {
                continue;
            }
            try {
                wsSession.sendMessage(new TextMessage(payload));
            } catch (IOException ignored) {
                // keep delivering to other connections
            }
        }
    }

    private void broadcastPresence(String roomId) {
        try {
            Map<String, Object> event = presenceTracker.snapshotAsPresenceEvent(roomId);
            broadcastToRoom(roomId, objectMapper.writeValueAsString(event));
        } catch (Exception ignored) {
            // ignore presence failures
        }
    }

    public void publishEventToRoom(String roomId, Object event) {
        if (roomId == null || event == null) {
            return;
        }
        try {
            broadcastToRoom(roomId, objectMapper.writeValueAsString(event));
        } catch (Exception ignored) {
            // ignore
        }
    }

    private int extractIntConfig(String roomId, String key, int fallback) {
        try {
            var config = roomService.getRoomConfig(roomId);
            if (config.getModeConfig() == null) {
                return fallback;
            }
            Object value = config.getModeConfig().get(key);
            if (value instanceof Number number) {
                return Math.max(0, number.intValue());
            }
            if (value != null) {
                return Math.max(0, Integer.parseInt(String.valueOf(value)));
            }
        } catch (Exception ignored) {
            // fallback
        }
        return fallback;
    }

    private void sendSystemNotice(WebSocketSession session, String roomId, String clientMessageId, String text) {
        if (session == null || !session.isOpen()) {
            return;
        }
        MessageDTO notice = MessageDTO.builder()
                .clientMessageId(clientMessageId)
                .roomId(roomId)
                .senderId("system")
                .senderName("system")
                .type("SYSTEM")
                .content(text)
                .sendTime(System.currentTimeMillis())
                .build();
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(notice)));
        } catch (IOException ignored) {
            // ignore
        }
    }

    private String getAttributeAsString(WebSocketSession session, String key) {
        Object value = session.getAttributes().get(key);
        return value == null ? null : String.valueOf(value);
    }
}

