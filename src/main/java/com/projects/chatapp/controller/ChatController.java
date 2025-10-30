package com.projects.chatapp.controller;

import com.projects.chatapp.model.ChatRoom;
import com.projects.chatapp.model.Message;
import com.projects.chatapp.model.User;
import com.projects.chatapp.repository.ChatRoomRepository;
import com.projects.chatapp.repository.MessageRepository;
import com.projects.chatapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;

@Slf4j
@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatRoomRepository chatRoomRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate simpMessagingTemplate;

    //get all chat rooms for the dashboard
    @GetMapping("/rooms")
    public ResponseEntity<List<ChatRoom>> getChatRooms() {
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        User currentUser = userRepository.findByUsername(currentUsername).orElseThrow();

        List<ChatRoom> rooms = chatRoomRepository.findByParticipantIdsContainsOrderByLastMessageTimestampDesc(currentUser.getId());

        rooms.forEach(room -> {
            String recipientId = room.getParticipantIds().stream()
                    .filter(id -> !id.equals(currentUser.getId()))
                    .findFirst()
                    .orElse(null);

            if (recipientId != null) {
                userRepository.findById(recipientId)
                        .ifPresent(u -> room.setRecipientUsername(u.getUsername()));  // TRANSIENT FIELD
            }
        });

        return ResponseEntity.ok(rooms);
    }

    // Gets message history for a specific room
    @GetMapping("/messages/{chatRoomId}")
    public ResponseEntity<Page<Message>> getMessages(
            @PathVariable String chatRoomId,
            @PageableDefault(size = 50, sort = "timestamp", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        User currentUser = userRepository.findByUsername(currentUsername).orElseThrow(() -> new RuntimeException("USER NOT FOUND"));

        ChatRoom chatRoom = chatRoomRepository.findById(chatRoomId).orElseThrow(() -> new RuntimeException("Chat room not found"));


        if (!chatRoom.getParticipantIds().contains(currentUser.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        Page<Message> messages = messageRepository.findByChatRoomIdOrderByTimestampDesc(chatRoomId, pageable);

        // Adding sender username to each message

        messages.forEach((msg) -> {
            userRepository.findById(msg.getSenderId())
                    .ifPresent(u -> msg.setSenderUsername(u.getUsername()));
        });

        return ResponseEntity.ok(messages);
    }

    // Creates or finds a chat room with another user
    @PostMapping("/rooms/{recipientId}")
    public ResponseEntity<?> getOrCreateRoom(@PathVariable String recipientId) {
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        User currentUser = userRepository.findByUsername(currentUsername).orElseThrow();

        if (!currentUser.getFollowing().contains(recipientId)) {
            return ResponseEntity.status(403).body("YOU CAN ONLY CHAT WITH USERS YOU FOLLOW");
        }

        // ENSURES DETERMINISTIC MATCHING

        List<String> participants = new ArrayList<>();
        participants.add(currentUser.getId());
        participants.add(recipientId);
        Collections.sort(participants);
        Optional<ChatRoom> existingRoom = chatRoomRepository.findByParticipantIds(participants);

        if (existingRoom.isPresent()) {
            log.info("✅ Existing chat room found between {} and {}", currentUser.getUsername(), recipientId);
            return ResponseEntity.ok(existingRoom.get());
        }

        log.info("🆕 Creating new chat room between {} and {}", currentUser.getUsername(), recipientId);


        // If there is no existing room, create a room bw the two

        ChatRoom chatRoom = ChatRoom.builder()
                .participantIds(participants)
                .lastMessage("No messages yet")
                .lastMessageTimestamp(Instant.now())
                .build();

        chatRoomRepository.save(chatRoom);

        return ResponseEntity.ok(chatRoom);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file,
                                        @RequestParam("chatRoomId") String chatRoomId) {
//        return ResponseEntity.ok().body("");
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body("No File Selected");
            }

            String user = SecurityContextHolder.getContext().getAuthentication().getName();

            User sender = userRepository.findByUsername(user).orElseThrow();

            // Saving file locally

            String uploadDir = "uploads";
            File directory = new File(uploadDir);

            if (!directory.exists()) directory.mkdirs();

            String originalFilename = file.getOriginalFilename();

            String fileExtension = originalFilename != null && originalFilename.contains(".")
                    ? originalFilename.substring(originalFilename.lastIndexOf(".")) : "";

            String uniqueFilename = System.currentTimeMillis() + "_" + UUID.randomUUID() + fileExtension;

            Path filePath = Paths.get(uploadDir, uniqueFilename);

            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            String fileUrl = "http://localhost:8080/api/v1/chat/files/" + uniqueFilename;

            // CREATE AND STORE MESSAGE IN DB IMMEDIATELY (STRONG CONSISTENCY)

            Message message = Message.builder()
                    .chatRoomId(chatRoomId)
                    .senderId(sender.getId())
                    .content(fileUrl)
                    .timestamp(Instant.now())
                    .type("FILE")
                    .build();

            Message savedMessage = messageRepository.save(message);

            // Update last message in ChatRoom for dashboard
            chatRoomRepository.findById(chatRoomId).ifPresent(room -> {
                room.setLastMessage("[File]");
                room.setLastMessageTimestamp(Instant.now());
                chatRoomRepository.save(room);
            });

            // send the message via websocket
            simpMessagingTemplate.convertAndSendToUser(
                    sender.getUsername(),
                    "/queue/messages",
                    savedMessage
            );

            // SENDING TO ALL OTHER PARTICIPANTS (RECIPIENT)
            chatRoomRepository.findById(chatRoomId).ifPresent( room -> {
                room.getParticipantIds().stream()
                        .filter(id -> !id.equals(sender.getId()))
                        .forEach(recipientId -> {
                            userRepository.findById(recipientId).ifPresent(recipient -> {
                                simpMessagingTemplate.convertAndSendToUser(
                                        recipient.getUsername(),
                                        "/queue/messages",
                                        savedMessage
                                );
                            });
                        });
            });

            log.info("📎 File message saved: {} by {}", uniqueFilename, sender.getUsername());

            return ResponseEntity.ok(savedMessage);
        } catch (Exception e) {
//            throw new RuntimeException(e);
            log.error("❌ File upload error: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Upload failed: " + e.getMessage());
//        }
        }
    }

    @GetMapping("/files/{filename}")
    public ResponseEntity<?> serveFile(@PathVariable String filename){
//        return ResponseEntity.ok().body("");

        try{
            Path filePath = Paths.get("uploads").resolve(filename).normalize();
            Resource resource = new UrlResource(filePath.toUri());

            if(!resource.exists()){
                return ResponseEntity.notFound().build();
            }

            // Detect content type (image, pdf, etc)

            String contentType = Files.probeContentType(filePath);

            if(contentType == null){
                contentType = "application/octet-stream";
            }

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(resource);
        }
        catch (Exception e){
            log.error("❌ Error serving file: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .build();
        }
    }

}
