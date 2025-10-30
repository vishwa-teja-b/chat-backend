package com.projects.chatapp.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "password_reset_tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PasswordResetToken {
    @Id
    private String id;
    private String email;
    private String pin;
    private LocalDateTime expiryDate;
    private boolean used = false;

    public boolean isExpired(){
        return LocalDateTime.now().isAfter(expiryDate);
    }
}
