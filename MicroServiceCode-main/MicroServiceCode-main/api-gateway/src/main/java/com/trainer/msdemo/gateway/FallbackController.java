package com.trainer.msdemo.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Circuit-breaker fallback: returned when a downstream route is failing/open. */
@RestController
@RequestMapping("/fallback")
public class FallbackController {
    @GetMapping @PostMapping
    public ResponseEntity<Map<String, Object>> fallback() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error", "Service temporarily unavailable (circuit breaker open)",
                             "hint", "The downstream service is down; try again shortly."));
    }
}
