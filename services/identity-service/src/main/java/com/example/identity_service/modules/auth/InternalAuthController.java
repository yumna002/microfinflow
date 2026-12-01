package com.example.identity_service.modules.auth;

import com.example.identity_service.modules.auth.repository.UserRepository;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping("/internal/users")
public class InternalAuthController {

    private final UserRepository userRepository;

    public InternalAuthController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/{userId}")
    public ResponseEntity<Void> checkUserExists(@PathVariable Long userId) {
        return userRepository.existsById(userId)
            ? ResponseEntity.noContent().build()
            : ResponseEntity.notFound().build();
    }
}
