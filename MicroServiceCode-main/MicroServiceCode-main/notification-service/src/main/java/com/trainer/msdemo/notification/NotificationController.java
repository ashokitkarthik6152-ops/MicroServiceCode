package com.trainer.msdemo.notification;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationListener listener;
    public NotificationController(NotificationListener listener) { this.listener = listener; }

    @GetMapping
    public List<Map<String, Object>> all() { return listener.all(); }
}
