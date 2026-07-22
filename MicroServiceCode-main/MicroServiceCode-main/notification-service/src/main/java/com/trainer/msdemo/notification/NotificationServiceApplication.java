package com.trainer.msdemo.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Notification service. A pure CONSUMER: it listens to the RabbitMQ queue and
 * reacts to OrderCreated events asynchronously, fully decoupled from order-service.
 */
@SpringBootApplication
public class NotificationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
