package com.projects.chatapp.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Document(collection = "chatRooms")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ChatRoom {

    @Id
    private String id;

    @Transient
    private String recipientUsername;   // NOT STORED IN DB - JUST FOR UI RENDERING

    @Indexed
    @Builder.Default
    private List<String> participantIds = new ArrayList<>();

    private String lastMessage;
    private Instant lastMessageTimestamp;
}
