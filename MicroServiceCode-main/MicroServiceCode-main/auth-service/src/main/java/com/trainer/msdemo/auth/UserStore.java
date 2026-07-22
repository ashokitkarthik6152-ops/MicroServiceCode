package com.trainer.msdemo.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** In-memory user directory with BCrypt-hashed passwords. */
@Component
public class UserStore {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, User> users;

    public UserStore() {
        users = Map.of(
            "admin", new User("admin", encoder.encode("admin123"), List.of("ROLE_ADMIN", "ROLE_USER")),
            "user", new User("user", encoder.encode("user123"), List.of("ROLE_USER"))
        );
    }

    public Optional<User> authenticate(String username, String rawPassword) {
        User u = users.get(username);
        if (u != null && encoder.matches(rawPassword, u.passwordHash())) {
            return Optional.of(u);
        }
        return Optional.empty();
    }
}
