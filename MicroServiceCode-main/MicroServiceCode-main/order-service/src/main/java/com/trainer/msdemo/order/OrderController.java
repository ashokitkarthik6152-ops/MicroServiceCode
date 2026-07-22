package com.trainer.msdemo.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);
    private final Map<String, Order> orders = new ConcurrentHashMap<>();

    private final ProductClient productClient;
    private final RabbitTemplate rabbitTemplate;

    public OrderController(ProductClient productClient, RabbitTemplate rabbitTemplate) {
        this.productClient = productClient;
        this.rabbitTemplate = rabbitTemplate;
    }

    public record CreateOrder(String productId, int quantity) {}

    @GetMapping
    public Collection<Order> all() { return orders.values(); }

    @PostMapping
    public Order create(@RequestBody CreateOrder req,
                        @RequestHeader(value = "X-Auth-Roles", required = false) String roles) {
        // 1) Resolve product via product-service (protected by circuit breaker).
        Map<String, Object> product = productClient.getProduct(req.productId(), roles);
        String name = String.valueOf(product.getOrDefault("name", "UNKNOWN"));
        double price = Double.parseDouble(String.valueOf(product.getOrDefault("price", 0.0)));

        // 2) Persist the order (in-memory).
        String id = UUID.randomUUID().toString();
        Order order = new Order(id, req.productId(), name, req.quantity(), price * req.quantity());
        orders.put(id, order);

        // 3) Publish an event to RabbitMQ -> notification-service reacts async.
        rabbitTemplate.convertAndSend(AmqpConfig.EXCHANGE, AmqpConfig.ROUTING_KEY, order);
        log.info("Order {} created and OrderCreated event published", id);
        return order;
    }
}
