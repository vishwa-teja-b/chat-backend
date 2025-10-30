package com.projects.chatapp.repository;

import com.projects.chatapp.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MessageRepository extends MongoRepository<Message, String> {
    // For fetching chat history with pagination
    Page<Message> findByChatRoomIdOrderByTimestampDesc(String chatRoomId, Pageable
            pageable);
}
