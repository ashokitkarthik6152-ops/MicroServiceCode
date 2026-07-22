package com.trainer.msdemo.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Authentication service. Verifies username/password (BCrypt) and issues a
 * signed JWT that carries the user's roles. Concepts: AUTHENTICATION (proving
 * who you are) and the roles inside the token drive AUTHORIZATION elsewhere.
 */
@SpringBootApplication
public class AuthServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
