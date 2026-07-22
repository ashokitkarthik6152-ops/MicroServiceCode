package com.trainer.msdemo.notification;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Declares the queue and binds it to the order exchange (routing key order.created). */
@Configuration
public class AmqpConfig {
    public static final String EXCHANGE = "order.exchange";
    public static final String QUEUE = "order.notifications";
    public static final String ROUTING_KEY = "order.created";

    @Bean TopicExchange orderExchange() { return new TopicExchange(EXCHANGE); }
    @Bean Queue notificationsQueue() { return new Queue(QUEUE, true); }
    @Bean Binding binding(Queue notificationsQueue, TopicExchange orderExchange) {
        return BindingBuilder.bind(notificationsQueue).to(orderExchange).with(ROUTING_KEY);
    }
    @Bean MessageConverter jsonMessageConverter() { return new Jackson2JsonMessageConverter(); }
}
