package com.chatroom.repository;

import com.chatroom.entity.RoomUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoomUserRepository extends JpaRepository<RoomUser, Long> {

    List<RoomUser> findByUserIdAndQuitTimeIsNull(String userId);

    Optional<RoomUser> findByRoomIdAndUserIdAndQuitTimeIsNull(String roomId, String userId);

    Optional<RoomUser> findByRoomIdAndUserId(String roomId, String userId);

    List<RoomUser> findByRoomIdAndQuitTimeIsNull(String roomId);

    long countByRoomIdAndQuitTimeIsNull(String roomId);

    default boolean existsByRoomIdAndUserIdAndQuitTimeIsNull(String roomId, String userId) {
        return findByRoomIdAndUserIdAndQuitTimeIsNull(roomId, userId).isPresent();
    }
}
