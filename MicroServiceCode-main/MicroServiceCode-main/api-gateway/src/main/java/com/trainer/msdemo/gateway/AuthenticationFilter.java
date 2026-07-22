package com.trainer.msdemo.gateway;

import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Global gateway filter that enforces AUTHENTICATION. Public paths (login,
 * fallback, actuator) pass through. Everything else needs a valid Bearer JWT;
 * the username + roles are then forwarded downstream as trusted headers so each
 * service can do fine-grained AUTHORIZATION.
 */
@Component
public class AuthenticationFilter implements GlobalFilter, Ordered {

    private static final List<String> OPEN_PREFIXES = List.of("/api/auth", "/fallback", "/actuator");
    private final GatewayJwtService jwt;

    public AuthenticationFilter(GatewayJwtService jwt) { this.jwt = jwt; }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (OPEN_PREFIXES.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }
        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing bearer token");
        }
        try {
            Claims claims = jwt.parse(auth.substring(7));
            Object rolesObj = claims.get("roles");
            String roles = (rolesObj instanceof List<?> l)
                    ? String.join(",", l.stream().map(String::valueOf).toList())
                    : String.valueOf(rolesObj);
            ServerHttpRequest mutated = exchange.getRequest().mutate()
                    .header("X-Auth-User", claims.getSubject())
                    .header("X-Auth-Roles", roles)
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (Exception e) {
            return unauthorized(exchange, "Invalid or expired token");
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String reason) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().add("Content-Type", "application/json");
        byte[] body = ("{\"error\":\"" + reason + "\"}").getBytes();
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }

    @Override
    public int getOrder() { return -1; }
}
