package com.chatroom.service.impl;

import com.chatroom.dto.response.MessageDTO;
import com.chatroom.entity.Message;
import com.chatroom.repository.MessageRepository;
import com.chatroom.service.MessageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MessageServiceImpl implements MessageService {
    private static final long MESSAGE_MUTATION_WINDOW_MS = 5 * 60 * 1000L;

    private final MessageRepository messageRepository;

    public MessageServiceImpl(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    @Override
    @Transactional
    public Message saveMessage(MessageDTO messageDTO) {
        Message message = new Message();
        message.setMessageId(UUID.randomUUID().toString());
        message.setSenderId(messageDTO.getSenderId());
        message.setSenderName(messageDTO.getSenderName());
        message.setRoomId(messageDTO.getRoomId());
        message.setContent(messageDTO.getContent());
        message.setSendTime(messageDTO.getSendTime());
        message.setType(messageDTO.getType());
        message.setReplyToId(messageDTO.getReplyToMessageId());
        return messageRepository.save(message);
    }

    @Override
    public List<MessageDTO> getRoomHistoryMessages(String roomId, int page, int size, String keyword) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        PageRequest pageRequest = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "sendTime"));

        List<Message> records;
        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        if (normalizedKeyword.isEmpty()) {
            records = messageRepository.findByRoomIdOrderBySendTimeDesc(roomId, pageRequest);
        } else {
            records = messageRepository.findByRoomIdAndContentContainingIgnoreCaseOrderBySendTimeDesc(
                    roomId,
                    normalizedKeyword,
                    pageRequest
            );
        }

        return records.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    @Override
    public List<MessageDTO> getRoomMessagesAfter(String roomId, long afterTime, int size) {
        int safeSize = Math.max(1, Math.min(size, 200));
        PageRequest pageRequest = PageRequest.of(0, safeSize, Sort.by(Sort.Direction.ASC, "sendTime"));

        return messageRepository.findByRoomIdAndSendTimeGreaterThanOrderBySendTimeAsc(roomId, afterTime, pageRequest)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public SearchResult<MessageDTO> searchRoomMessages(String roomId, String keyword, int page, int size) {
        String normalized = keyword == null ? "" : keyword.trim();
        if (normalized.isEmpty()) {
            return new SearchResult<>(0, List.of());
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        PageRequest pageRequest = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "sendTime"));

        Page<Message> result = messageRepository.findPageByRoomIdAndContentContainingIgnoreCaseOrderBySendTimeDesc(
                roomId,
                normalized,
                pageRequest
        );

        List<MessageDTO> items = result.getContent().stream().map(this::convertToDTO).collect(Collectors.toList());
        return new SearchResult<>(result.getTotalElements(), items);
    }

    @Override
    public List<MessageDTO> getMessageContext(String roomId, String messageId, int before, int after) {
        int safeBefore = Math.max(0, Math.min(before, 50));
        int safeAfter = Math.max(0, Math.min(after, 50));

        Message target = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message not found"));
        if (!roomId.equals(target.getRoomId())) {
            throw new RuntimeException("Message not in this room");
        }

        long ts = target.getSendTime() == null ? 0L : target.getSendTime();
        PageRequest beforePage = PageRequest.of(0, safeBefore + 1, Sort.by(Sort.Direction.DESC, "sendTime"));
        PageRequest afterPage = PageRequest.of(0, safeAfter + 1, Sort.by(Sort.Direction.ASC, "sendTime"));

        List<Message> beforeList = messageRepository.findByRoomIdAndSendTimeLessThanEqualOrderBySendTimeDesc(roomId, ts, beforePage);
        List<Message> afterList = messageRepository.findByRoomIdAndSendTimeGreaterThanEqualOrderBySendTimeAsc(roomId, ts, afterPage);

        Map<String, Message> merged = new LinkedHashMap<>();
        for (Message m : beforeList) {
            merged.put(m.getMessageId(), m);
        }
        for (Message m : afterList) {
            merged.put(m.getMessageId(), m);
        }

        List<Message> all = new ArrayList<>(merged.values());
        all.sort(Comparator.comparing(Message::getSendTime, Comparator.nullsLast(Long::compareTo))
                .thenComparing(Message::getMessageId));

        return all.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void recallMessage(String roomId, String messageId, String operatorUserId) {
        Message msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message not found"));
        if (!roomId.equals(msg.getRoomId())) {
            throw new RuntimeException("Message not in this room");
        }
        if (msg.getRecalled() != null && msg.getRecalled() == 1) {
            return;
        }

        boolean isSender = operatorUserId != null && operatorUserId.equals(msg.getSenderId());
        if (!isSender) {
            throw new RuntimeException("No permission to recall this message");
        }
        long now = System.currentTimeMillis();
        long sentAt = msg.getSendTime() == null ? 0L : msg.getSendTime();
        if (sentAt <= 0) {
            throw new RuntimeException("Invalid message timestamp");
        }
        if (now - sentAt > MESSAGE_MUTATION_WINDOW_MS) {
            throw new RuntimeException("Recall time window exceeded");
        }

        msg.setRecalled(1);
        msg.setRecallTime(System.currentTimeMillis());
        msg.setType("RECALLED");
        msg.setContent("[已撤回]");
        messageRepository.save(msg);
    }

    @Override
    @Transactional
    public void editMessage(String roomId, String messageId, String operatorUserId, String newContent) {
        Message msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message not found"));
        if (!roomId.equals(msg.getRoomId())) {
            throw new RuntimeException("Message not in this room");
        }
        if (msg.getRecalled() != null && msg.getRecalled() == 1) {
            throw new RuntimeException("Message already recalled");
        }

        String type = msg.getType() == null ? "" : msg.getType().trim().toUpperCase();
        if (!"NORMAL".equals(type)) {
            throw new RuntimeException("Only text messages can be edited");
        }

        boolean isSender = operatorUserId != null && operatorUserId.equals(msg.getSenderId());
        if (!isSender) {
            throw new RuntimeException("No permission to edit this message");
        }

        String normalized = newContent == null ? "" : newContent.trim();
        if (normalized.isEmpty()) {
            throw new RuntimeException("Content cannot be empty");
        }
        if (normalized.length() > 2000) {
            throw new RuntimeException("Content too long");
        }

        long now = System.currentTimeMillis();
        long sentAt = msg.getSendTime() == null ? 0L : msg.getSendTime();
        if (sentAt <= 0) {
            throw new RuntimeException("Invalid message timestamp");
        }
        if (now - sentAt > MESSAGE_MUTATION_WINDOW_MS) {
            throw new RuntimeException("Edit time window exceeded");
        }

        msg.setContent(normalized);
        messageRepository.save(msg);
    }

    private MessageDTO convertToDTO(Message message) {
        return MessageDTO.builder()
                .messageId(message.getMessageId())
                .senderId(message.getSenderId())
                .senderName(message.getSenderName())
                .roomId(message.getRoomId())
                .content(message.getContent())
                .sendTime(message.getSendTime())
                .type(message.getType())
                .replyToMessageId(message.getReplyToId())
                .recalled(message.getRecalled())
                .build();
    }
}

