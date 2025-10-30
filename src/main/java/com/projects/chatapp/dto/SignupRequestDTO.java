package com.projects.chatapp.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SignupRequestDTO {
    private String username;
    private String email;
    private String password;
    @Builder.Default
    private List<String> roles = new ArrayList<>();
}