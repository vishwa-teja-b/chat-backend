package com.projects.chatapp.controller;

import com.projects.chatapp.dto.*;
import com.projects.chatapp.model.PasswordResetToken;
import com.projects.chatapp.model.User;
import com.projects.chatapp.repository.PasswordResetTokenRepository;
import com.projects.chatapp.repository.UserRepository;
import com.projects.chatapp.service.EmailService;
import com.projects.chatapp.service.UserService;
import com.projects.chatapp.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.Random;

@RestController
@RequestMapping("/public/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final EmailService emailService;
    private final PasswordResetTokenRepository tokenRepository;
    private final UserService userService;
//    private final PasswordEncoder passwordEncoder;

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(@RequestBody LoginRequestDTO loginRequestDTO) {
        try{
            // Authentication logic here

            // HOLDS username + password (CREDENTIALS)
            UsernamePasswordAuthenticationToken authToken =
                    new UsernamePasswordAuthenticationToken(loginRequestDTO.getUsername(), loginRequestDTO.getPassword());

            Authentication authentication = authenticationManager.authenticate(authToken);

            User principal = (User)authentication.getPrincipal();

            // generate JWT token logic here

            String accessToken = jwtUtil.generateAccessToken(principal);
            String refreshToken = jwtUtil.generateRefreshToken(principal);

            return ResponseEntity.status(HttpStatus.OK).body(new LoginResponseDTO(accessToken, principal.getUsername(), refreshToken));
        }

        catch(AuthenticationException ex){

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<?> refreshToken(@RequestBody RefreshTokenRequestDTO refreshTokenRequestDTO){
        System.out.println("✅ Refresh token endpoint hit with: " + refreshTokenRequestDTO.getRefreshToken());
        String refreshToken = refreshTokenRequestDTO.getRefreshToken();

        try{
            if(jwtUtil.validateToken(refreshToken)){
                String username = jwtUtil.extractUsername(refreshToken);

                User userOpt = userRepository.findByUsername(username).orElseThrow(() -> new Exception("USER NOT FOUND"));

                String newAccessToken = jwtUtil.generateAccessToken(userOpt);

                return ResponseEntity.status(HttpStatus.OK).body(new LoginResponseDTO(newAccessToken, username, refreshToken));
            }
            else{
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid Refresh Token");
            }
        }catch(Exception e){
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid Refresh Token");
        }
    }

    @PostMapping("/register")
    public ResponseEntity<SignupResponseDTO> register(@RequestBody SignupRequestDTO signupRequestDTO){
        Optional<User> existingUser = userRepository.findByUsername(signupRequestDTO.getUsername());

        if(existingUser.isPresent()){
//            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new SignupResponseDTO("Username already exists"));
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(SignupResponseDTO.builder()
                            .errorMessage("Username already exists")
                            .build());

        }

        User newUser = User.builder()
                .username(signupRequestDTO.getUsername())
                .email(signupRequestDTO.getEmail())
                .password(passwordEncoder.encode(signupRequestDTO.getPassword()))
                .roles(signupRequestDTO.getRoles() != null ? signupRequestDTO.getRoles() : Collections.singletonList("ROLE_USER"))
                .build();

        userRepository.save(newUser);

        SignupResponseDTO response = SignupResponseDTO.builder()
                .username(newUser.getUsername())
                .email(newUser.getEmail())
                .build();


        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestParam String email){
        try{
            Optional<User> dbUser = userRepository.findByEmail(email);

            if(dbUser.isEmpty()){
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No user found with the provided email");
            }

            User user = dbUser.get();

            //Generate a pin
            Random random = new Random();
            int number = random.nextInt(1000000);  // gives a random number from 0 to 999999
            String pin = String.format("%06d", number);  // pads with leading zeros if needed

            //build the token to persist it in the database
            PasswordResetToken token = new PasswordResetToken();
            token.setEmail(email);
            token.setPin(pin);
            token.setExpiryDate(LocalDateTime.now().plusMinutes(15));
            token.setUsed(false);

            tokenRepository.save(token);

            //SEND EMAIL WITH PIN
            emailService.sendResetPasswordEmail(email, pin);

            return ResponseEntity.ok("Password reset PIN sent to " + email +" (expires in 15 minutes)");
        }
        catch(Exception ex){
            log.error("Error processing forgot password request for email {}: {}", email, ex.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error processing request: " + ex.getMessage());
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody PasswordResetDTO passwordResetDTO){
        try{
            // Validate the PIN
            Optional<PasswordResetToken> token = tokenRepository.findByEmailAndPinAndUsedFalse(passwordResetDTO.getEmail(), passwordResetDTO.getPin());

            if(token.isEmpty()){
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("INVALID TOKEN");
            }

            PasswordResetToken resetToken = token.get();

            if(resetToken.isExpired()){
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("PIN has expired");
            }

            Optional<User> dbUser = userRepository.findByEmail(passwordResetDTO.getEmail());

            if(dbUser.isEmpty()){
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("No user found with the provided email");
            }

            User user = dbUser.get();

            user.setPassword(passwordEncoder.encode(passwordResetDTO.getNewPassword()));
            userService.saveUser(user);

            // remove the used PIN
            resetToken.setUsed(true);
            tokenRepository.save(resetToken);
            // passwordResetPins.remove(passwordResetDTO.getEmail());

            return ResponseEntity.ok("Password reset successfully");
        }
        catch(Exception e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error processing request: " + e.getMessage());
        }
    }
}