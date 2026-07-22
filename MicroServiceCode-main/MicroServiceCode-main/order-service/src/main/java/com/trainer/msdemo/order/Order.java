package com.trainer.msdemo.order;

/** In-memory order + the event we publish to the queue. */
public record Order(String orderId, String productId, String productName, int quantity, double total) {}
