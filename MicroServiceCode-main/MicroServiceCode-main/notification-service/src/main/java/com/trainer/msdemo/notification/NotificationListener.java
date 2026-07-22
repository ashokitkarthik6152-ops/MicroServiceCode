package com.trainer.msdemo.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** Consumes OrderCreated events and stores an in-memory notification per event. */
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);
    private final List<Map<String, Object>> notifications = new CopyOnWriteArrayList<>();

    @RabbitListener(queues = AmqpConfig.QUEUE)
    public void onOrderCreated(Map<String, Object> order) {
        String msg = "Order " + order.get("orderId") + " placed for " +
                order.get("quantity") + " x " + order.get("productName") +
                " (total " + order.get("total") + ")";
        notifications.add(Map.of("at", Instant.now().toString(), "message", msg, "order", order));
        log.info("Notification created: {}", msg);
    }

    public List<Map<String, Object>> all() { return notifications; }
}
