package com.projects.chatapp.controller;

import com.projects.chatapp.model.User;
import com.projects.chatapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.apache.coyote.Response;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

//import java.security.Principal;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    @PostMapping("/follow/{userIdToFollow}")
    public ResponseEntity<?> followUser(@PathVariable String userIdToFollow){

        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername).orElseThrow();

//        SecurityContextHolder.getContext().getAuthentication() includes Principal , so we can use either of them

//        User currentUser = userRepository.findByUsername(principal.getName()).orElseThrow();
        User toFollow = userRepository.findById(userIdToFollow).orElseThrow();

        currentUser.getFollowing().add(toFollow.getId());
        toFollow.getFollowers().add(currentUser.getId());

        userRepository.save(currentUser);
        userRepository.save(toFollow);

        return ResponseEntity.status(HttpStatus.OK).body("Followed "+ toFollow.getUsername());
    }

    @GetMapping("/following")
    public ResponseEntity<List<User>> getFollowing(){
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(currentUsername).orElseThrow();

        Set<String> following = currentUser.getFollowing();

        return ResponseEntity.ok(userRepository.findAllById(following));
    }

    @GetMapping("/followers")
    public ResponseEntity<List<User>> getFollowers(){
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        User currentUser = userRepository.findByUsername(currentUsername).orElseThrow();

        Set<String> followers = currentUser.getFollowers();

        return ResponseEntity.ok(userRepository.findAllById(followers));
    }

//    @GetMapping("/search")
//    public ResponseEntity<>
    //Implement search login endpoint ( findByUsernameContaining)

    @GetMapping("/search")
    public ResponseEntity<?> searchUser(@RequestParam String username){
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // 1️⃣ Check if user is authenticated
        if(authentication == null || !authentication.isAuthenticated()
            || authentication.getPrincipal().equals("anonymousUser"))
        {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Unauthorized: Please login first.");

        }

        // 2️⃣ Get the logged-in username
        String currentUsername = authentication.getName();

        // 3️⃣ Perform search
        List<User> users = userRepository.findByUsernameContainingIgnoreCase(username);

        // 4️⃣ Exclude the current user
        users.removeIf(user -> user.getUsername().equalsIgnoreCase(currentUsername));

        // 5️⃣ If no matches found
        if (users.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("No users found with username: " + username);
        }

        users.forEach(user -> user.setPassword(null));
        return ResponseEntity.ok(users);
    }
}
