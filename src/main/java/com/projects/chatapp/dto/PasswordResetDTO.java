package com.projects.chatapp.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class PasswordResetDTO {
    private String email;
    private String pin;
    private String newPassword;
}
