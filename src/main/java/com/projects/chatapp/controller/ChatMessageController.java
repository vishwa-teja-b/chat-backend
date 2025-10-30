package com.projects.chatapp.controller;

import com.projects.chatapp.model.ChatRoom;
import com.projects.chatapp.model.Message;
import com.projects.chatapp.model.User;
import com.projects.chatapp.payload.MessageRequest;
import com.projects.chatapp.repository.ChatRoomRepository;
import com.projects.chatapp.repository.MessageRepository;
import com.projects.chatapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.Instant;

@Controller
@RequiredArgsConstructor
public class ChatMessageController {

    private final SimpMessagingTemplate simpMessagingTemplate;
    private final MessageRepository messageRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final UserRepository userRepository;

    @MessageMapping("/chat")
    public void sendMessage(@Payload MessageRequest request, Principal principal){

        System.out.println("Message received via STOMP : " + request.getContent());
        User sender = userRepository.findByUsername(principal.getName()).orElseThrow();

        // 1) CREATE AND SAVE THE MESSAGE

        Message message = Message.builder()
                .chatRoomId(request.getChatRoomId())
                .senderId(sender.getId())
                .content(request.getContent())
                .timestamp(Instant.now())
                .type("TEXT")
                .build();

        Message savedMsg = messageRepository.save(message);



        // 2) UPDATE THE CHATROOM'S LAST MESSAGE

        ChatRoom room = chatRoomRepository.findById(request.getChatRoomId()).orElseThrow();
        room.setLastMessage(request.getContent());
        room.setLastMessageTimestamp(Instant.now());

        chatRoomRepository.save(room);

        // 3) Find the recipient ID

        String recipientId = room.getParticipantIds().stream()
                .filter(id -> !id.equals(sender.getId()))
                .findFirst()
                .orElseThrow();

        User recipient = userRepository.findById(recipientId).orElseThrow();

        //4 ) SEND THE MESSAGE TO THE RECIPIENT'S PRIVATE QUEUE

        simpMessagingTemplate.convertAndSendToUser(
                recipient.getUsername(),  // send to the username
                "/queue/messages",  // DESTINATION
                savedMsg // PAYLOAD
        );

        //5 SEND THE MESSAGE BACK TO THE SENDER FOR CONFIRMATION

        savedMsg.setSenderUsername(sender.getUsername());
        simpMessagingTemplate.convertAndSendToUser(
                sender.getUsername(),
                "/queue/messages",
                savedMsg
        );
    }
}
