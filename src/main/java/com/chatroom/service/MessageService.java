package com.chatroom.service;

import com.chatroom.dto.response.MessageDTO;
import com.chatroom.entity.Message;

import java.util.List;

public interface MessageService {
    Message saveMessage(MessageDTO messageDTO);

    List<MessageDTO> getRoomHistoryMessages(String roomId, int page, int size, String keyword);

    default List<MessageDTO> getRoomHistoryMessages(String roomId, int page, int size) {
        return getRoomHistoryMessages(roomId, page, size, null);
    }

    List<MessageDTO> getRoomMessagesAfter(String roomId, long afterTime, int size);

    SearchResult<MessageDTO> searchRoomMessages(String roomId, String keyword, int page, int size);

    List<MessageDTO> getMessageContext(String roomId, String messageId, int before, int after);

    void recallMessage(String roomId, String messageId, String operatorUserId);

    /**
     * Edit a message's content.
     * Policy: only the sender can edit within a short time window.
     */
    void editMessage(String roomId, String messageId, String operatorUserId, String newContent);

    class SearchResult<T> {
        private final long total;
        private final List<T> items;

        public SearchResult(long total, List<T> items) {
            this.total = total;
            this.items = items;
        }

        public long getTotal() {
            return total;
        }

        public List<T> getItems() {
            return items;
        }
    }
}
