package com.chatroom.controller;

import com.chatroom.dto.request.RoomConfigUpdateRequest;
import com.chatroom.dto.request.RoomCreateRequest;
import com.chatroom.dto.request.RoomJoinByPasswordRequest;
import com.chatroom.dto.request.RoomMemberPrefsUpdateRequest;
import com.chatroom.dto.response.CommonResponse;
import com.chatroom.dto.response.RoomConfigDTO;
import com.chatroom.dto.response.RoomDTO;
import com.chatroom.dto.response.RoomMemberPrefsDTO;
import com.chatroom.dto.response.RoomUserDTO;
import com.chatroom.entity.Room;
import com.chatroom.entity.User;
import com.chatroom.presence.PresenceTracker;
import com.chatroom.service.RoomService;
import com.chatroom.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {
    private final RoomService roomService;
    private final UserService userService;
    private final PresenceTracker presenceTracker;

    public RoomController(RoomService roomService, UserService userService, PresenceTracker presenceTracker) {
        this.roomService = roomService;
        this.userService = userService;
        this.presenceTracker = presenceTracker;
    }

    private String getCurrentUserId() {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userService.findByUsername(userDetails.getUsername());
        return user.getUserId();
    }

    @PostMapping
    public CommonResponse<Room> createRoom(@Valid @RequestBody RoomCreateRequest request) {
        String creatorId = getCurrentUserId();
        Room room = roomService.createRoom(request, creatorId);
        return CommonResponse.success(room);
    }

    @PostMapping("/{roomId}/join")
    public CommonResponse<Void> joinRoom(@PathVariable String roomId) {
        String userId = getCurrentUserId();
        roomService.joinRoom(roomId, userId);
        return CommonResponse.success();
    }

    @PostMapping("/{roomId}/join-by-password")
    public CommonResponse<Void> joinRoomByPassword(
            @PathVariable String roomId,
            @Valid @RequestBody RoomJoinByPasswordRequest request
    ) {
        String userId = getCurrentUserId();
        roomService.joinRoomByPassword(roomId, userId, request.getPassword());
        return CommonResponse.success();
    }

    @PostMapping("/{roomId}/quit")
    public CommonResponse<Void> quitRoom(@PathVariable String roomId) {
        String userId = getCurrentUserId();
        roomService.quitRoom(roomId, userId);
        return CommonResponse.success();
    }

    @GetMapping("/public")
    public CommonResponse<List<RoomDTO>> getPublicRooms(
            @RequestParam(required = false) Integer mode,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag
    ) {
        return CommonResponse.success(roomService.getPublicRooms(mode, keyword, tag));
    }

    /**
     * Room picker list: includes both public and private rooms (private still needs password to join).
     * Keep /public unchanged to avoid breaking semantics.
     */
    @GetMapping("/discover")
    public CommonResponse<List<RoomDTO>> getDiscoverRooms(
            @RequestParam(required = false) Integer mode,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag
    ) {
        return CommonResponse.success(roomService.getDiscoverRooms(mode, keyword, tag));
    }

    @GetMapping("/joined")
    public CommonResponse<List<RoomDTO>> getJoinedRooms(
            @RequestParam(required = false) Integer mode,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag
    ) {
        String userId = getCurrentUserId();
        return CommonResponse.success(roomService.getUserJoinedRooms(userId, mode, keyword, tag));
    }

    @GetMapping("/{roomId}/users")
    public CommonResponse<List<RoomUserDTO>> getRoomUsers(@PathVariable String roomId) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);
        return CommonResponse.success(roomService.getRoomUsers(roomId));
    }

    @GetMapping("/{roomId}/online-users")
    public CommonResponse<List<RoomUserDTO>> getRoomOnlineUsers(@PathVariable String roomId) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);
        return CommonResponse.success(presenceTracker.snapshot(roomId));
    }

    @GetMapping("/{roomId}/config")
    public CommonResponse<RoomConfigDTO> getRoomConfig(@PathVariable String roomId) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);
        return CommonResponse.success(roomService.getRoomConfig(roomId));
    }

    @GetMapping("/{roomId}/me/prefs")
    public CommonResponse<RoomMemberPrefsDTO> getMyRoomPrefs(@PathVariable String roomId) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);
        return CommonResponse.success(roomService.getRoomMemberPrefs(roomId, userId));
    }

    @PutMapping("/{roomId}/me/prefs")
    public CommonResponse<Void> updateMyRoomPrefs(
            @PathVariable String roomId,
            @RequestBody RoomMemberPrefsUpdateRequest request
    ) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);
        roomService.updateRoomMemberPrefs(roomId, userId, request);
        return CommonResponse.success();
    }

    @PutMapping("/{roomId}/config")
    public CommonResponse<Void> updateRoomConfig(
            @PathVariable String roomId,
            @RequestBody RoomConfigUpdateRequest request
    ) {
        String userId = getCurrentUserId();
        roomService.updateRoomConfig(roomId, userId, request);
        return CommonResponse.success();
    }
}
