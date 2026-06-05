package com.chatroom.service.impl;

import com.chatroom.dto.request.RoomConfigUpdateRequest;
import com.chatroom.dto.request.RoomCreateRequest;
import com.chatroom.dto.request.RoomMemberPrefsUpdateRequest;
import com.chatroom.dto.response.RoomConfigDTO;
import com.chatroom.dto.response.RoomDTO;
import com.chatroom.dto.response.RoomMemberPrefsDTO;
import com.chatroom.dto.response.RoomUserDTO;
import com.chatroom.entity.Room;
import com.chatroom.entity.RoomUser;
import com.chatroom.repository.RoomRepository;
import com.chatroom.repository.RoomUserRepository;
import com.chatroom.repository.UserRepository;
import com.chatroom.service.RoomService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RoomServiceImpl implements RoomService {

    private static final TypeReference<List<String>> LIST_STRING_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final RoomRepository roomRepository;
    private final RoomUserRepository roomUserRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final PasswordEncoder passwordEncoder;

    public RoomServiceImpl(
            RoomRepository roomRepository,
            RoomUserRepository roomUserRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper,
            PasswordEncoder passwordEncoder
    ) {
        this.roomRepository = roomRepository;
        this.roomUserRepository = roomUserRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<RoomDTO> getPublicRooms() {
        return getPublicRooms(null, null, null);
    }

    @Override
    public List<RoomDTO> getPublicRooms(Integer mode, String keyword, String tag) {
        List<Room> rooms = mode == null
                ? roomRepository.findByIsPublicOrderByCreateTimeDesc(1)
                : roomRepository.findByIsPublicAndRoomModeOrderByCreateTimeDesc(1, safeRoomMode(mode));

        return rooms.stream()
                .filter(room -> !isSystemDmRoom(room))
                .filter(room -> matchKeyword(room, keyword))
                .filter(room -> matchTag(room, tag))
                .map(this::convertToRoomDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RoomDTO> getDiscoverRooms(Integer mode, String keyword, String tag) {
        List<Room> rooms = mode == null
                ? roomRepository.findAllByOrderByCreateTimeDesc()
                : roomRepository.findByRoomModeOrderByCreateTimeDesc(safeRoomMode(mode));

        return rooms.stream()
                .filter(room -> !isSystemDmRoom(room))
                .filter(room -> matchKeyword(room, keyword))
                .filter(room -> matchTag(room, tag))
                .map(this::convertToRoomDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RoomDTO> getUserJoinedRooms(String userId) {
        return getUserJoinedRooms(userId, null, null, null);
    }

    @Override
    public List<RoomDTO> getUserJoinedRooms(String userId, Integer mode, String keyword, String tag) {
        userRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));

        return roomUserRepository.findByUserIdAndQuitTimeIsNull(userId)
                .stream()
                .map(relation -> roomRepository.findById(relation.getRoomId())
                        .orElseThrow(() -> new RuntimeException("Room not found: " + relation.getRoomId())))
                .filter(room -> !isSystemDmRoom(room))
                .filter(room -> mode == null || safeRoomMode(mode).equals(room.getRoomMode()))
                .filter(room -> matchKeyword(room, keyword))
                .filter(room -> matchTag(room, tag))
                .map(this::convertToRoomDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Room createRoom(RoomCreateRequest request, String creatorId) {
        String roomName = request.getRoomName().trim();
        if (roomName.isEmpty()) {
            throw new RuntimeException("Room name cannot be empty");
        }
        if (roomName.startsWith("dm:")) {
            throw new RuntimeException("Room name cannot start with reserved prefix dm:");
        }
        if (roomRepository.existsByRoomName(roomName)) {
            throw new RuntimeException("Room name already exists: " + roomName);
        }

        userRepository.findByUserId(creatorId)
                .orElseThrow(() -> new RuntimeException("Creator not found: " + creatorId));

        Integer roomMode = safeRoomMode(request.getRoomMode());

        Room newRoom = new Room();
        newRoom.setRoomId(UUID.randomUUID().toString());
        newRoom.setRoomName(roomName);
        newRoom.setCreatorId(creatorId);
        newRoom.setDescription(trimToEmpty(request.getDescription()));
        newRoom.setIsPublic(request.getIsPublic() != null ? request.getIsPublic() : 1);
        newRoom.setJoinPasswordHash(resolveJoinPasswordHash(newRoom.getIsPublic(), request.getJoinPassword()));

        newRoom.setRoomMode(roomMode);
        newRoom.setThemeColor(safeThemeColor(request.getThemeColor()));
        newRoom.setBgType(safeBgType(request.getBgType()));
        newRoom.setBgUrl(trimToNull(request.getBgUrl()));
        newRoom.setCoverUrl(trimToNull(request.getCoverUrl()));
        newRoom.setTagsJson(writeJson(sanitizeTags(request.getTags())));
        newRoom.setModeConfigJson(writeJson(defaultModeConfig(roomMode)));

        Room savedRoom = roomRepository.save(newRoom);

        RoomUser roomUser = new RoomUser();
        roomUser.setRoomId(savedRoom.getRoomId());
        roomUser.setUserId(creatorId);
        roomUser.setJoinTime(System.currentTimeMillis());
        roomUser.setLastReadTime(System.currentTimeMillis());
        roomUserRepository.save(roomUser);

        return savedRoom;
    }

    @Override
    @Transactional
    public void joinRoom(String roomId, String userId) {
        Room targetRoom = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        userRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));

        if (targetRoom.getIsPublic() == 0) {
            throw new RuntimeException("Private room cannot be joined directly");
        }

        joinRoomMembership(roomId, userId);
    }

    @Override
    @Transactional
    public void joinRoomByPassword(String roomId, String userId, String password) {
        Room targetRoom = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        userRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));

        if (targetRoom.getIsPublic() != 0) {
            throw new RuntimeException("This room is public, please use normal join");
        }

        String rawPassword = trimToNull(password);
        if (rawPassword == null) {
            throw new RuntimeException("Password cannot be blank");
        }
        String hash = trimToNull(targetRoom.getJoinPasswordHash());
        if (hash == null || !passwordEncoder.matches(rawPassword, hash)) {
            throw new RuntimeException("Invalid room password");
        }

        joinRoomMembership(roomId, userId);
    }

    @Override
    @Transactional
    public void quitRoom(String roomId, String userId) {
        roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        userRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));

        RoomUser roomUser = roomUserRepository.findByRoomIdAndUserIdAndQuitTimeIsNull(roomId, userId)
                .orElseThrow(() -> new RuntimeException("You are not in this room"));

        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        if (room.getCreatorId().equals(userId)) {
            throw new RuntimeException("Room creator cannot quit the room");
        }

        roomUser.setQuitTime(System.currentTimeMillis());
        roomUserRepository.save(roomUser);
    }

    @Override
    public List<RoomUserDTO> getRoomUsers(String roomId) {
        roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        return roomUserRepository.findByRoomIdAndQuitTimeIsNull(roomId)
                .stream()
                .map(roomUser -> {
                    RoomUserDTO dto = new RoomUserDTO();
                    dto.setUserId(roomUser.getUserId());
                    dto.setJoinTime(roomUser.getJoinTime());
                    userRepository.findByUserId(roomUser.getUserId()).ifPresentOrElse(user -> {
                        dto.setUsername(user.getUsername());
                        dto.setAvatar(user.getAvatar());
                    }, () -> dto.setUsername(roomUser.getUserId()));
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    public RoomConfigDTO getRoomConfig(String roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        RoomConfigDTO dto = new RoomConfigDTO();
        dto.setRoomId(room.getRoomId());
        dto.setRoomMode(safeRoomMode(room.getRoomMode()));
        dto.setThemeColor(safeThemeColor(room.getThemeColor()));
        dto.setBgType(safeBgType(room.getBgType()));
        dto.setBgUrl(room.getBgUrl());
        dto.setTags(parseTags(room.getTagsJson()));
        dto.setModeConfig(parseModeConfig(room.getModeConfigJson(), safeRoomMode(room.getRoomMode())));
        return dto;
    }

    @Override
    @Transactional
    public void updateRoomConfig(String roomId, String operatorUserId, RoomConfigUpdateRequest request) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        if (!operatorUserId.equals(room.getCreatorId())) {
            throw new RuntimeException("Only room owner can update room config");
        }

        boolean modeChanged = false;
        if (request.getRoomMode() != null) {
            room.setRoomMode(safeRoomMode(request.getRoomMode()));
            modeChanged = true;
        }
        if (request.getThemeColor() != null) {
            room.setThemeColor(safeThemeColor(request.getThemeColor()));
        }
        if (request.getBgType() != null) {
            room.setBgType(safeBgType(request.getBgType()));
        }
        if (request.getBgUrl() != null) {
            room.setBgUrl(trimToNull(request.getBgUrl()));
        }
        if (request.getTags() != null) {
            room.setTagsJson(writeJson(sanitizeTags(request.getTags())));
        }

        if (request.getModeConfig() != null) {
            room.setModeConfigJson(writeJson(request.getModeConfig()));
        } else if (modeChanged) {
            room.setModeConfigJson(writeJson(defaultModeConfig(room.getRoomMode())));
        }

        roomRepository.save(room);
    }

    @Override
    public void checkUserInRoom(String roomId, String userId) {
        roomRepository.findById(roomId)
                .orElseThrow(() -> new RuntimeException("Room not found: " + roomId));

        roomUserRepository.findByRoomIdAndUserIdAndQuitTimeIsNull(roomId, userId)
                .orElseThrow(() -> new RuntimeException("You are not in this room"));
    }

    @Override
    public RoomMemberPrefsDTO getRoomMemberPrefs(String roomId, String userId) {
        RoomUser relation = roomUserRepository.findByRoomIdAndUserIdAndQuitTimeIsNull(roomId, userId)
                .orElseThrow(() -> new RuntimeException("You are not in this room"));

        RoomMemberPrefsDTO dto = new RoomMemberPrefsDTO();
        dto.setRoomId(roomId);
        dto.setUserId(userId);
        dto.setChatBgUrl(relation.getChatBgUrl());
        dto.setChatBgUpdateTime(relation.getChatBgUpdateTime());
        return dto;
    }

    @Override
    @Transactional
    public void updateRoomMemberPrefs(String roomId, String userId, RoomMemberPrefsUpdateRequest request) {
        RoomUser relation = roomUserRepository.findByRoomIdAndUserIdAndQuitTimeIsNull(roomId, userId)
                .orElseThrow(() -> new RuntimeException("You are not in this room"));
        String url = request == null ? null : trimToNull(request.getChatBgUrl());
        relation.setChatBgUrl(url);
        relation.setChatBgUpdateTime(System.currentTimeMillis());
        roomUserRepository.save(relation);
    }

    private RoomDTO convertToRoomDTO(Room room) {
        RoomDTO dto = new RoomDTO();
        dto.setRoomId(room.getRoomId());
        dto.setRoomName(room.getRoomName());
        dto.setCreatorId(room.getCreatorId());
        dto.setCreateTime(room.getCreateTime());
        dto.setIsPublic(room.getIsPublic());
        dto.setDescription(room.getDescription() != null ? room.getDescription() : "");
        dto.setCoverUrl(room.getCoverUrl());

        dto.setRoomMode(safeRoomMode(room.getRoomMode()));
        dto.setThemeColor(safeThemeColor(room.getThemeColor()));
        dto.setBgType(safeBgType(room.getBgType()));
        dto.setBgUrl(room.getBgUrl());
        dto.setTags(parseTags(room.getTagsJson()));

        dto.setUserCount((int) roomUserRepository.countByRoomIdAndQuitTimeIsNull(room.getRoomId()));
        return dto;
    }

    private Integer safeRoomMode(Integer mode) {
        return (mode != null && mode == 2) ? 2 : 1;
    }

    private Integer safeBgType(Integer bgType) {
        if (bgType == null) {
            return 0;
        }
        return (bgType >= 0 && bgType <= 2) ? bgType : 0;
    }

    private String safeThemeColor(String themeColor) {
        String color = trimToNull(themeColor);
        if (color == null) {
            return "#d85b6f";
        }
        // Be tolerant to legacy/dirty data to avoid 500s on list APIs.
        if (!color.matches("^#[0-9a-fA-F]{6}$")) {
            return "#d85b6f";
        }
        return color.toLowerCase();
    }

    private String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim();
        return value.isEmpty() ? null : value;
    }

    private String trimToEmpty(String text) {
        String value = trimToNull(text);
        return value == null ? "" : value;
    }

    private List<String> sanitizeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }

        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String tag : tags) {
            String value = trimToNull(tag);
            if (value == null) {
                continue;
            }
            if (value.length() > 20) {
                value = value.substring(0, 20);
            }
            normalized.add(value);
            if (normalized.size() >= 10) {
                break;
            }
        }

        return new ArrayList<>(normalized);
    }

    private Map<String, Object> defaultModeConfig(Integer roomMode) {
        if (safeRoomMode(roomMode) == 2) {
            return Map.of(
                    "maxTextLength", 10000,
                    "maxImageSizeMB", 20
            );
        }

        return Map.of(
                "maxTextLength", 2000,
                "maxImageSizeMB", 10
        );
    }

    private List<String> parseTags(String tagsJson) {
        if (tagsJson == null || tagsJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(tagsJson, LIST_STRING_TYPE);
        } catch (Exception e) {
            return List.of();
        }
    }

    private Map<String, Object> parseModeConfig(String modeConfigJson, Integer roomMode) {
        if (modeConfigJson == null || modeConfigJson.isBlank()) {
            return defaultModeConfig(roomMode);
        }
        try {
            return objectMapper.readValue(modeConfigJson, MAP_TYPE);
        } catch (Exception e) {
            return defaultModeConfig(roomMode);
        }
    }

    private boolean matchKeyword(Room room, String keyword) {
        String value = trimToNull(keyword);
        if (value == null) {
            return true;
        }
        String needle = value.toLowerCase();
        String name = room.getRoomName() == null ? "" : room.getRoomName().toLowerCase();
        String desc = room.getDescription() == null ? "" : room.getDescription().toLowerCase();
        return name.contains(needle) || desc.contains(needle);
    }

    private boolean matchTag(Room room, String tag) {
        String value = trimToNull(tag);
        if (value == null) {
            return true;
        }
        return parseTags(room.getTagsJson()).stream().anyMatch(existing -> existing.equalsIgnoreCase(value));
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize room config", e);
        }
    }

    private boolean isSystemDmRoom(Room room) {
        if (room == null) {
            return false;
        }
        String roomName = trimToNull(room.getRoomName());
        String description = trimToNull(room.getDescription());
        return (roomName != null && roomName.startsWith("dm:"))
                || (description != null && description.startsWith("DM::"));
    }

    private String resolveJoinPasswordHash(Integer isPublic, String joinPassword) {
        if (isPublic == null || isPublic != 0) {
            return null;
        }
        String raw = trimToNull(joinPassword);
        if (raw == null) {
            throw new RuntimeException("Private room must set a join password");
        }
        if (raw.length() < 4 || raw.length() > 32) {
            throw new RuntimeException("Join password length must be 4-32");
        }
        return passwordEncoder.encode(raw);
    }

    private void joinRoomMembership(String roomId, String userId) {
        var relationOpt = roomUserRepository.findByRoomIdAndUserId(roomId, userId);
        if (relationOpt.isPresent()) {
            RoomUser relation = relationOpt.get();
            if (relation.getQuitTime() == null) {
                throw new RuntimeException("You are already in this room");
            }
            relation.setQuitTime(null);
            relation.setJoinTime(System.currentTimeMillis());
            // Re-join clears unread cursor by default.
            relation.setLastReadTime(System.currentTimeMillis());
            roomUserRepository.save(relation);
            return;
        }

        RoomUser roomUser = new RoomUser();
        roomUser.setRoomId(roomId);
        roomUser.setUserId(userId);
        roomUser.setJoinTime(System.currentTimeMillis());
        roomUser.setLastReadTime(System.currentTimeMillis());
        roomUserRepository.save(roomUser);
    }
}
