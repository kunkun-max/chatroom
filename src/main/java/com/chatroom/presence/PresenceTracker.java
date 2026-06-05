package com.chatroom.presence;

import com.chatroom.dto.response.RoomUserDTO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks online users per room based on active WebSocket connections.
 * This is "best effort": if a client disconnects ungracefully, the server may
 * keep the session until the underlying WS is closed.
 */
@Component
public class PresenceTracker {

    private static final long HEARTBEAT_TTL_MS = 70_000L;

    private final Map<String, Map<String, PresenceEntry>> roomPresence = new ConcurrentHashMap<>();
    private final Map<String, UserPresenceEntry> userPresence = new ConcurrentHashMap<>();

    public void join(String roomId, String userId, String username, String avatar) {
        if (roomId == null || userId == null) {
            return;
        }
        Map<String, PresenceEntry> byUser = roomPresence.computeIfAbsent(roomId, key -> new ConcurrentHashMap<>());
        byUser.compute(userId, (k, existing) -> {
            if (existing == null) {
                PresenceEntry entry = new PresenceEntry();
                entry.userId = userId;
                entry.username = username != null && !username.isBlank() ? username : userId;
                entry.avatar = avatar;
                entry.connCount = 1;
                entry.lastSeenTs = System.currentTimeMillis();
                return entry;
            }
            existing.connCount = Math.max(1, existing.connCount + 1);
            if (username != null && !username.isBlank()) {
                existing.username = username;
            }
            if (avatar != null && !avatar.isBlank()) {
                existing.avatar = avatar;
            }
            existing.lastSeenTs = System.currentTimeMillis();
            return existing;
        });
        touchUserPresence(userId, username, avatar, true);
    }

    public void leave(String roomId, String userId) {
        if (roomId == null || userId == null) {
            return;
        }
        Map<String, PresenceEntry> byUser = roomPresence.get(roomId);
        if (byUser == null) {
            return;
        }
        byUser.computeIfPresent(userId, (k, entry) -> {
            entry.connCount = entry.connCount - 1;
            entry.lastSeenTs = System.currentTimeMillis();
            return entry.connCount <= 0 ? null : entry;
        });
        if (byUser.isEmpty()) {
            roomPresence.remove(roomId);
        }
        touchUserPresence(userId, null, null, false);
    }

    public void heartbeat(String userId, String username, String avatar) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        userPresence.compute(userId, (k, existing) -> {
            UserPresenceEntry entry = existing == null ? new UserPresenceEntry() : existing;
            entry.userId = userId;
            if (username != null && !username.isBlank()) {
                entry.username = username;
            }
            if (avatar != null && !avatar.isBlank()) {
                entry.avatar = avatar;
            }
            entry.lastHeartbeatTs = System.currentTimeMillis();
            return entry;
        });
    }

    public boolean isUserOnline(String userId) {
        if (userId == null || userId.isBlank()) {
            return false;
        }
        UserPresenceEntry entry = userPresence.get(userId);
        if (entry == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        boolean online = entry.activeSocketCount > 0 || (now - entry.lastHeartbeatTs) <= HEARTBEAT_TTL_MS;
        if (!online && entry.activeSocketCount <= 0 && (now - entry.lastHeartbeatTs) > HEARTBEAT_TTL_MS * 3) {
            userPresence.remove(userId, entry);
        }
        return online;
    }

    public List<RoomUserDTO> snapshot(String roomId) {
        Map<String, PresenceEntry> byUser = roomPresence.get(roomId);
        if (byUser == null || byUser.isEmpty()) {
            return List.of();
        }
        List<RoomUserDTO> list = new ArrayList<>();
        for (PresenceEntry entry : byUser.values()) {
            RoomUserDTO dto = new RoomUserDTO();
            dto.setUserId(entry.userId);
            dto.setUsername(entry.username);
            dto.setAvatar(entry.avatar);
            dto.setJoinTime(null);
            list.add(dto);
        }
        return list;
    }

    public Map<String, Object> snapshotAsPresenceEvent(String roomId) {
        List<RoomUserDTO> users = snapshot(roomId);
        List<Map<String, Object>> payloadUsers = new ArrayList<>();
        for (RoomUserDTO dto : users) {
            Map<String, Object> user = new HashMap<>();
            user.put("userId", dto.getUserId());
            user.put("username", dto.getUsername());
            user.put("avatar", dto.getAvatar());
            payloadUsers.add(user);
        }
        Map<String, Object> event = new HashMap<>();
        event.put("type", "PRESENCE");
        event.put("roomId", roomId);
        event.put("users", payloadUsers);
        event.put("ts", System.currentTimeMillis());
        return event;
    }

    private static class PresenceEntry {
        String userId;
        String username;
        String avatar;
        int connCount;
        long lastSeenTs;
    }

    private void touchUserPresence(String userId, String username, String avatar, boolean connected) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        userPresence.compute(userId, (k, existing) -> {
            UserPresenceEntry entry = existing == null ? new UserPresenceEntry() : existing;
            entry.userId = userId;
            if (username != null && !username.isBlank()) {
                entry.username = username;
            }
            if (avatar != null && !avatar.isBlank()) {
                entry.avatar = avatar;
            }
            int delta = connected ? 1 : -1;
            entry.activeSocketCount = Math.max(0, entry.activeSocketCount + delta);
            entry.lastHeartbeatTs = System.currentTimeMillis();
            return entry;
        });
    }

    private static class UserPresenceEntry {
        String userId;
        String username;
        String avatar;
        int activeSocketCount;
        long lastHeartbeatTs;
    }
}
