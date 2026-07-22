package com.trainer.msdemo.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Single entry point for the whole system. Concepts: API GATEWAY (routing +
 * cross-cutting concerns), AUTHENTICATION (verifies the JWT) and AUTHORIZATION
 * (forwards roles downstream). It also applies a circuit breaker per route.
 */
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
