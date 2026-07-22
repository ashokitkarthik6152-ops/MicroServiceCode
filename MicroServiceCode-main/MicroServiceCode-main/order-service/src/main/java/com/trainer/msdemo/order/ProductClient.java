package com.trainer.msdemo.order;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Calls product-service through the load-balanced RestClient. Wrapped in a
 * Resilience4j CIRCUIT BREAKER + RETRY. If product-service is down or the breaker
 * is open, {@link #fallback} returns a safe placeholder instead of failing.
 */
@Component
public class ProductClient {

    private final RestClient restClient;

    public ProductClient(RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://product-service").build();
    }

    @CircuitBreaker(name = "productService", fallbackMethod = "fallback")
    @Retry(name = "productService")
    public Map<String, Object> getProduct(String id, String roles) {
        return restClient.get()
                .uri("/products/{id}", id)
                .header("X-Auth-Roles", roles == null ? "" : roles)
                .retrieve()
                .body(Map.class);
    }

    @SuppressWarnings("unused")
    private Map<String, Object> fallback(String id, String roles, Throwable ex) {
        return Map.of("id", id, "name", "UNKNOWN (fallback)", "price", 0.0, "degraded", true);
    }
}
