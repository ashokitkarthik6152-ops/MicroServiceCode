package com.trainer.msdemo.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Login endpoint. Returns a JWT the browser then sends on every gateway call. */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserStore userStore;
    private final JwtService jwtService;

    public AuthController(UserStore userStore, JwtService jwtService) {
        this.userStore = userStore;
        this.jwtService = jwtService;
    }

    public record LoginRequest(String username, String password) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        return userStore.authenticate(req.username(), req.password())
                .map(u -> ResponseEntity.ok(Map.of(
                        "token", jwtService.generateToken(u.username(), u.roles()),
                        "username", u.username(),
                        "roles", u.roles())))
                .orElseGet(() -> ResponseEntity.status(401).body(Map.of("error", "Invalid credentials")));
    }
}
