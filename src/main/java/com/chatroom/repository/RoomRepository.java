package com.chatroom.repository;

import com.chatroom.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoomRepository extends JpaRepository<Room, String> {
    boolean existsByRoomName(String roomName);

    List<Room> findByIsPublicOrderByCreateTimeDesc(Integer isPublic);

    List<Room> findByIsPublicAndRoomModeOrderByCreateTimeDesc(Integer isPublic, Integer roomMode);

    List<Room> findAllByOrderByCreateTimeDesc();

    List<Room> findByRoomModeOrderByCreateTimeDesc(Integer roomMode);

    Optional<Room> findByRoomName(String roomName);
}
