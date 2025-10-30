package com.projects.chatapp.payload;

import lombok.Data;

@Data
public class MessageRequest {
    private String chatRoomId;
    private String content;
}
