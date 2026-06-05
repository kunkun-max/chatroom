package com.chatroom.service.impl;

import com.chatroom.dto.response.DmConversationDTO;
import com.chatroom.entity.Message;
import com.chatroom.entity.Room;
import com.chatroom.entity.RoomUser;
import com.chatroom.entity.User;
import com.chatroom.presence.PresenceTracker;
import com.chatroom.repository.MessageRepository;
import com.chatroom.repository.RoomRepository;
import com.chatroom.repository.RoomUserRepository;
import com.chatroom.repository.UserRepository;
import com.chatroom.service.DmService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class DmServiceImpl implements DmService {

    private static final String DM_ROOM_PREFIX = "dm:";
    private static final String DM_DESC_PREFIX = "DM::";

    private final RoomRepository roomRepository;
    private final RoomUserRepository roomUserRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final PresenceTracker presenceTracker;

    public DmServiceImpl(
            RoomRepository roomRepository,
            RoomUserRepository roomUserRepository,
            UserRepository userRepository,
            MessageRepository messageRepository,
            PresenceTracker presenceTracker
    ) {
        this.roomRepository = roomRepository;
        this.roomUserRepository = roomUserRepository;
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
        this.presenceTracker = presenceTracker;
    }

    @Override
    @Transactional
    public DmConversationDTO getOrCreateConversation(String currentUserId, String peerUserId) {
        String normalizedPeerId = safeId(peerUserId);
        if (normalizedPeerId == null) {
            throw new RuntimeException("peerUserId is required");
        }
        if (normalizedPeerId.equals(currentUserId)) {
            throw new RuntimeException("Cannot start a conversation with yourself");
        }

        User currentUser = userRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new RuntimeException("Current user not found"));
        User peerUser = userRepository.findByUserId(normalizedPeerId)
                .orElseThrow(() -> new RuntimeException("Peer user not found"));

        String roomName = buildDmRoomName(currentUserId, normalizedPeerId);
        Room room = roomRepository.findByRoomName(roomName).orElseGet(() -> createDmRoom(currentUserId, normalizedPeerId, roomName));

        ensureMembership(room.getRoomId(), currentUser.getUserId());
        ensureMembership(room.getRoomId(), peerUser.getUserId());

        Optional<Message> lastMessage = messageRepository.findTopByRoomIdOrderBySendTimeDesc(room.getRoomId());
        RoomUser membership = roomUserRepository.findByRoomIdAndUserId(room.getRoomId(), currentUserId).orElse(null);
        return toDto(room.getRoomId(), peerUser, lastMessage.orElse(null), membership, 0);
    }

    @Override
    public List<DmConversationDTO> listConversations(String currentUserId) {
        userRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new RuntimeException("Current user not found"));

        List<RoomUser> memberships = roomUserRepository.findByUserIdAndQuitTimeIsNull(currentUserId);
        Map<String, RoomUser> membershipMap = new HashMap<>();
        List<String> dmRoomIds = new ArrayList<>();
        Map<String, String> dmRoomPeerMap = new HashMap<>();

        for (RoomUser membership : memberships) {
            Room room = roomRepository.findById(membership.getRoomId()).orElse(null);
            if (room == null || room.getDescription() == null || !room.getDescription().startsWith(DM_DESC_PREFIX)) {
                continue;
            }

            String peerUserId = extractPeerUserId(room.getDescription(), currentUserId);
            if (peerUserId == null) {
                continue;
            }

            String roomId = room.getRoomId();
            membershipMap.put(roomId, membership);
            dmRoomIds.add(roomId);
            dmRoomPeerMap.put(roomId, peerUserId);
        }

        Map<String, Message> lastMessageMap = new HashMap<>();
        if (!dmRoomIds.isEmpty()) {
            for (Message msg : messageRepository.findLastMessagesByRoomIds(dmRoomIds)) {
                lastMessageMap.put(msg.getRoomId(), msg);
            }
        }

        Map<String, Integer> unreadMap = new HashMap<>();
        if (!dmRoomIds.isEmpty()) {
            for (Object[] row : messageRepository.countUnreadByUserForRooms(currentUserId, dmRoomIds)) {
                if (row == null || row.length < 2) {
                    continue;
                }
                String roomId = String.valueOf(row[0]);
                int unread = 0;
                try {
                    unread = ((Number) row[1]).intValue();
                } catch (Exception ignored) {
                }
                unreadMap.put(roomId, unread);
            }
        }

        List<DmConversationDTO> conversations = new ArrayList<>();
        for (String roomId : dmRoomIds) {
            String peerUserId = dmRoomPeerMap.get(roomId);
            if (peerUserId == null) {
                continue;
            }
            User peerUser = userRepository.findByUserId(peerUserId).orElse(null);
            if (peerUser == null) {
                continue;
            }

            RoomUser membership = membershipMap.get(roomId);
            Message lastMessage = lastMessageMap.get(roomId);
            int unread = unreadMap.getOrDefault(roomId, 0);
            conversations.add(toDto(roomId, peerUser, lastMessage, membership, unread));
        }

        conversations.sort((a, b) -> {
            int ap = a.getPinned() == null ? 0 : a.getPinned();
            int bp = b.getPinned() == null ? 0 : b.getPinned();
            if (ap != bp) {
                return Integer.compare(bp, ap);
            }
            Long at = a.getPinTime();
            Long bt = b.getPinTime();
            if (at != null || bt != null) {
                int cmp = Comparator.nullsLast(Long::compareTo).compare(bt, at);
                if (cmp != 0) {
                    return cmp;
                }
            }
            return Comparator.nullsLast(Long::compareTo).compare(b.getLastActiveTime(), a.getLastActiveTime());
        });

        return conversations;
    }

    @Override
    @Transactional
    public void pinConversation(String currentUserId, String roomId, Integer pinned) {
        RoomUser relation = roomUserRepository.findByRoomIdAndUserIdAndQuitTimeIsNull(roomId, currentUserId)
                .orElseThrow(() -> new RuntimeException("You are not in this conversation"));
        int value = pinned != null && pinned == 1 ? 1 : 0;
        relation.setPinned(value);
        relation.setPinTime(value == 1 ? System.currentTimeMillis() : null);
        roomUserRepository.save(relation);
    }

    @Override
    @Transactional
    public void markConversationRead(String currentUserId, String roomId) {
        RoomUser relation = roomUserRepository.findByRoomIdAndUserIdAndQuitTimeIsNull(roomId, currentUserId)
                .orElseThrow(() -> new RuntimeException("You are not in this conversation"));
        Long latest = messageRepository.findTopByRoomIdOrderBySendTimeDesc(roomId)
                .map(Message::getSendTime)
                .orElse(System.currentTimeMillis());
        relation.setLastReadTime(latest);
        roomUserRepository.save(relation);
    }

    private DmConversationDTO toDto(String roomId, User peerUser, Message lastMessage, RoomUser membership, int unread) {
        Long lastMessageTime = lastMessage == null ? null : lastMessage.getSendTime();
        String preview = null;
        if (lastMessage != null) {
            preview = "IMAGE".equalsIgnoreCase(lastMessage.getType()) ? "[Image]" : lastMessage.getContent();
        }
        Long joinTime = membership == null ? null : membership.getJoinTime();
        Long lastActiveTime = lastMessageTime != null ? lastMessageTime : joinTime;
        Integer pinned = membership == null ? 0 : (membership.getPinned() == null ? 0 : membership.getPinned());
        Long pinTime = membership == null ? null : membership.getPinTime();
        return DmConversationDTO.builder()
                .roomId(roomId)
                .peerUserId(peerUser.getUserId())
                .peerUsername(peerUser.getNickname() != null && !peerUser.getNickname().trim().isEmpty()
                        ? peerUser.getNickname().trim()
                        : peerUser.getUsername())
                .peerAvatar(peerUser.getAvatar())
                .peerOnline(presenceTracker.isUserOnline(peerUser.getUserId()))
                .lastMessagePreview(preview)
                .lastMessageTime(lastMessageTime)
                .lastActiveTime(lastActiveTime)
                .unreadCount(unread)
                .pinned(pinned)
                .pinTime(pinTime)
                .build();
    }

    private Room createDmRoom(String currentUserId, String peerUserId, String roomName) {
        Room room = new Room();
        room.setRoomId(UUID.randomUUID().toString());
        room.setRoomName(roomName);
        room.setCreatorId(currentUserId);
        room.setIsPublic(0);
        room.setDescription(buildDmDescription(currentUserId, peerUserId));
        room.setRoomMode(1);
        room.setThemeColor("#d85b6f");
        room.setBgType(0);
        room.setTagsJson("[]");
        room.setModeConfigJson("{\"maxTextLength\":2000,\"maxImageSizeMB\":10}");
        return roomRepository.save(room);
    }

    private void ensureMembership(String roomId, String userId) {
        RoomUser relation = roomUserRepository.findByRoomIdAndUserId(roomId, userId).orElse(null);
        if (relation == null) {
            RoomUser newRelation = new RoomUser();
            newRelation.setRoomId(roomId);
            newRelation.setUserId(userId);
            newRelation.setJoinTime(System.currentTimeMillis());
            newRelation.setLastReadTime(System.currentTimeMillis());
            roomUserRepository.save(newRelation);
            return;
        }
        if (relation.getQuitTime() != null) {
            relation.setQuitTime(null);
            relation.setJoinTime(System.currentTimeMillis());
            relation.setLastReadTime(System.currentTimeMillis());
            roomUserRepository.save(relation);
        }
    }

    private String buildDmDescription(String userA, String userB) {
        List<String> sorted = new ArrayList<>(List.of(userA, userB));
        sorted.sort(String::compareTo);
        return DM_DESC_PREFIX + sorted.get(0) + "::" + sorted.get(1);
    }

    private String extractPeerUserId(String description, String currentUserId) {
        String[] parts = description.split("::");
        if (parts.length != 3) {
            return null;
        }
        String first = parts[1];
        String second = parts[2];
        if (currentUserId.equals(first)) {
            return second;
        }
        if (currentUserId.equals(second)) {
            return first;
        }
        return null;
    }

    private String buildDmRoomName(String userA, String userB) {
        List<String> sorted = new ArrayList<>(List.of(userA, userB));
        sorted.sort(String::compareTo);
        String seed = sorted.get(0) + ":" + sorted.get(1);
        return DM_ROOM_PREFIX + shortSha256(seed);
    }

    private String shortSha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, 24);
        } catch (Exception e) {
            return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
        }
    }

    private String safeId(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
