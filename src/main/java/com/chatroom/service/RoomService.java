package com.chatroom.service;

import com.chatroom.dto.request.RoomConfigUpdateRequest;
import com.chatroom.dto.request.RoomMemberPrefsUpdateRequest;
import com.chatroom.dto.request.RoomCreateRequest;
import com.chatroom.dto.response.RoomConfigDTO;
import com.chatroom.dto.response.RoomDTO;
import com.chatroom.dto.response.RoomMemberPrefsDTO;
import com.chatroom.dto.response.RoomUserDTO;
import com.chatroom.entity.Room;

import java.util.List;

public interface RoomService {
    Room createRoom(RoomCreateRequest request, String creatorId);

    void joinRoom(String roomId, String userId);

    void joinRoomByPassword(String roomId, String userId, String password);

    void quitRoom(String roomId, String userId);

    List<RoomDTO> getPublicRooms();

    List<RoomDTO> getPublicRooms(Integer mode, String keyword, String tag);

    /**
     * Discoverable rooms list for room picker (includes public + private).
     * Private rooms still require password to join.
     */
    List<RoomDTO> getDiscoverRooms(Integer mode, String keyword, String tag);

    List<RoomDTO> getUserJoinedRooms(String userId);

    List<RoomDTO> getUserJoinedRooms(String userId, Integer mode, String keyword, String tag);

    List<RoomUserDTO> getRoomUsers(String roomId);

    RoomConfigDTO getRoomConfig(String roomId);

    void updateRoomConfig(String roomId, String operatorUserId, RoomConfigUpdateRequest request);

    void checkUserInRoom(String roomId, String userId);

    RoomMemberPrefsDTO getRoomMemberPrefs(String roomId, String userId);

    void updateRoomMemberPrefs(String roomId, String userId, RoomMemberPrefsUpdateRequest request);
}
