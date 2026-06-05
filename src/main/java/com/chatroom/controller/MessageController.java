package com.chatroom.controller;

import com.chatroom.dto.response.CommonResponse;
import com.chatroom.dto.response.MessageDTO;
import com.chatroom.entity.User;
import com.chatroom.handler.ChatWebSocketHandler;
import com.chatroom.service.MessageService;
import com.chatroom.service.RoomService;
import com.chatroom.service.UserService;
import com.chatroom.util.FileStorageUtil;
import com.chatroom.repository.MessageReactionRepository;
import com.chatroom.repository.MessageRepository;
import com.chatroom.entity.MessageReaction;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/messages")
public class MessageController {
    private final FileStorageUtil fileStorageUtil;
    private final UserService userService;
    private final MessageService messageService;
    private final RoomService roomService;
    private final ChatWebSocketHandler chatWebSocketHandler;
    private final MessageReactionRepository messageReactionRepository;
    private final MessageRepository messageRepository;

    public MessageController(
            FileStorageUtil fileStorageUtil,
            UserService userService,
            MessageService messageService,
            RoomService roomService,
            ChatWebSocketHandler chatWebSocketHandler,
            MessageReactionRepository messageReactionRepository,
            MessageRepository messageRepository
    ) {
        this.fileStorageUtil = fileStorageUtil;
        this.userService = userService;
        this.messageService = messageService;
        this.roomService = roomService;
        this.chatWebSocketHandler = chatWebSocketHandler;
        this.messageReactionRepository = messageReactionRepository;
        this.messageRepository = messageRepository;
    }

    @PostMapping("/upload-image")
    public CommonResponse<String> uploadImage(@RequestParam("file") MultipartFile file) throws IOException {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        userService.findByUsername(userDetails.getUsername());

        String imageUrl = fileStorageUtil.storeImage(file);
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        String fullImageUrl = imageUrl.startsWith("http") ? imageUrl : baseUrl + imageUrl;
        return CommonResponse.success(fullImageUrl);
    }

    @GetMapping("/room/{roomId}")
    public CommonResponse<List<MessageDTO>> getRoomHistoryMessages(
            @PathVariable String roomId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long afterTime
    ) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);

        if (afterTime != null) {
            return CommonResponse.success(messageService.getRoomMessagesAfter(roomId, afterTime, size));
        }
        return CommonResponse.success(messageService.getRoomHistoryMessages(roomId, page, size, keyword));
    }

    /**
     * Full search with total count. This does not depend on what the client has already loaded.
     */
    @GetMapping("/room/{roomId}/search")
    public CommonResponse<Map<String, Object>> searchRoomMessages(
            @PathVariable String roomId,
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);

        var result = messageService.searchRoomMessages(roomId, keyword, page, size);
        return CommonResponse.success(Map.of(
                "total", result.getTotal(),
                "items", result.getItems()
        ));
    }

    @GetMapping("/room/{roomId}/context")
    public CommonResponse<Map<String, Object>> getMessageContext(
            @PathVariable String roomId,
            @RequestParam String messageId,
            @RequestParam(defaultValue = "10") int before,
            @RequestParam(defaultValue = "10") int after
    ) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);
        List<MessageDTO> items = messageService.getMessageContext(roomId, messageId, before, after);
        return CommonResponse.success(Map.of("targetMessageId", messageId, "items", items));
    }

    @PostMapping("/room/{roomId}/{messageId}/recall")
    public CommonResponse<Void> recallMessage(@PathVariable String roomId, @PathVariable String messageId) {
        String userId = getCurrentUserId();
        roomService.checkUserInRoom(roomId, userId);
        messageService.recallMessage(roomId, messageId, userId);

        Map<String, Object> event = new HashMap<>();
        event.put("type", "RECALL");
        event.put("roomId", roomId);
        event.put("messageId", messageId);
        event.put("recallTime", System.currentTimeMillis());
        chatWebSocketHandler.publishEventToRoom(roomId, event);
        return CommonResponse.success();
    }

    // Backward/alternate mapping: some reverse proxies or clients may prefer simpler paths.
    @PostMapping("/{messageId}/recall")
    public CommonResponse<Void> recallMessageById(@PathVariable String messageId) {
        String userId = getCurrentUserId();
        var msg = messageRepository.findById(messageId).orElseThrow(() -> new RuntimeException("Message not found"));
        roomService.checkUserInRoom(msg.getRoomId(), userId);
        messageService.recallMessage(msg.getRoomId(), messageId, userId);

        Map<String, Object> event = new HashMap<>();
        event.put("type", "RECALL");
        event.put("roomId", msg.getRoomId());
        event.put("messageId", messageId);
        event.put("recallTime", System.currentTimeMillis());
        chatWebSocketHandler.publishEventToRoom(msg.getRoomId(), event);
        return CommonResponse.success();
    }

    @PostMapping("/{messageId}/reactions/toggle")
    public CommonResponse<Map<String, Object>> toggleReaction(
            @PathVariable String messageId,
            @RequestParam String emoji
    ) {
        String userId = getCurrentUserId();
        String normalizedEmoji = emoji == null ? "" : emoji.trim();
        if (normalizedEmoji.isEmpty() || normalizedEmoji.length() > 12) {
            throw new RuntimeException("Invalid emoji");
        }

        var msg = messageRepository.findById(messageId).orElseThrow(() -> new RuntimeException("Message not found"));
        roomService.checkUserInRoom(msg.getRoomId(), userId);

        boolean existed = messageReactionRepository.existsByMessageIdAndUserIdAndEmoji(messageId, userId, normalizedEmoji);
        int delta;
        if (existed) {
            messageReactionRepository.deleteByMessageIdAndUserIdAndEmoji(messageId, userId, normalizedEmoji);
            delta = -1;
        } else {
            MessageReaction reaction = new MessageReaction();
            reaction.setMessageId(messageId);
            reaction.setRoomId(msg.getRoomId());
            reaction.setUserId(userId);
            reaction.setEmoji(normalizedEmoji);
            reaction.setCreateTime(System.currentTimeMillis());
            messageReactionRepository.save(reaction);
            delta = 1;
        }

        // Broadcast delta event so other clients update immediately.
        Map<String, Object> event = new HashMap<>();
        event.put("type", "REACTION");
        event.put("roomId", msg.getRoomId());
        event.put("messageId", messageId);
        event.put("emoji", normalizedEmoji);
        event.put("delta", delta);
        chatWebSocketHandler.publishEventToRoom(msg.getRoomId(), event);

        // Return latest counts for this message (authoritative for the caller).
        List<Object[]> rows = messageReactionRepository.countByEmojiForMessage(messageId);
        Map<String, Integer> counts = new HashMap<>();
        for (Object[] row : rows) {
            counts.put(String.valueOf(row[0]), ((Number) row[1]).intValue());
        }
        return CommonResponse.success(Map.of(
                "messageId", messageId,
                "counts", counts,
                "reacted", !existed
        ));
    }

    @PostMapping("/{messageId}/edit")
    public CommonResponse<Void> editMessage(
            @PathVariable String messageId,
            @RequestBody Map<String, Object> body
    ) {
        String userId = getCurrentUserId();
        var msg = messageRepository.findById(messageId).orElseThrow(() -> new RuntimeException("Message not found"));
        roomService.checkUserInRoom(msg.getRoomId(), userId);

        String content = body == null ? null : Objects.toString(body.get("content"), null);
        messageService.editMessage(msg.getRoomId(), messageId, userId, content);

        Map<String, Object> event = new HashMap<>();
        event.put("type", "EDIT");
        event.put("roomId", msg.getRoomId());
        event.put("messageId", messageId);
        event.put("content", content == null ? "" : content.trim());
        event.put("editTime", System.currentTimeMillis());
        chatWebSocketHandler.publishEventToRoom(msg.getRoomId(), event);
        return CommonResponse.success();
    }

    private String getCurrentUserId() {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userService.findByUsername(userDetails.getUsername());
        return user.getUserId();
    }
}
