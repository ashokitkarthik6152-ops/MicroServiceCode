package com.trainer.msdemo.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.web.client.RestClient;

/**
 * Order service. Demonstrates FAULT TOLERANCE (Resilience4j circuit breaker +
 * retry + fallback when product-service is slow/down) and MESSAGING (publishes an
 * OrderCreated event to RabbitMQ so notification-service reacts asynchronously).
 */
@SpringBootApplication
public class OrderServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }

    // @LoadBalanced -> resolves http://product-service/ via Eureka (client-side LB).
    @Bean
    @LoadBalanced
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
