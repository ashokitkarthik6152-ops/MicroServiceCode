# Teaching Plan & Architecture — Microservices for Trainers

A complete, classroom-ready reference system. Each microservice concept has a dedicated,
easily-demoable home in the codebase.

## 1. Learning objectives → where it lives

| Concept | Taught via | Module(s) |
|---|---|---|
| Service Discovery / Load balancing | Eureka registry + client-side LB | `discovery-server`, all clients |
| Centralized Configuration | Spring Cloud Config (native) | `config-server`, `config-repo/` |
| API Gateway | Spring Cloud Gateway (routing, CORS) | `api-gateway` |
| **Authentication** | JWT (HS256) issued after BCrypt login | `auth-service`, `api-gateway` |
| **Authorization** | Role-based (`ROLE_USER`/`ROLE_ADMIN`) | `api-gateway`, `product-service` |
| Request Tracing | Micrometer Tracing + Zipkin, traceId in logs | all modules |
| **Fault Tolerance** | Resilience4j: circuit breaker, retry, time limiter, fallback | `order-service`, `api-gateway` |
| **Messaging Queue** | RabbitMQ publish/subscribe (async decoupling) | `order-service`→`notification-service` |
| Observability | Spring Boot Actuator, health, metrics | all modules |
| Resilient config | services boot even if config-server down | all modules |

## 2. Topology

```
                         ┌──────────────┐
  Browser (HTML/JS/CSS)  │   frontend   │  :80 (nginx) / open index.html
        │                └──────┬───────┘
        │ REST (JWT in header)  │
        ▼                       ▼
                    ┌────────────────────┐
                    │     api-gateway     │ :8080
                    │  JWT authN + authZ  │
                    │  routing / CORS     │
                    │  Resilience4j CB    │
                    └───┬──────┬──────┬───┘
          ┌─────────────┘      │      └─────────────┐
          ▼                    ▼                    ▼
   ┌────────────┐      ┌───────────────┐    ┌───────────────┐
   │auth-service│:8081 │product-service│:82 │ order-service │:8083
   │  issues JWT│      │  catalog CRUD │    │ calls product │
   └────────────┘      └───────────────┘    │ (R4j CB/retry)│
                                            │ publishes msg │
                                            └───────┬───────┘
                                                    │ AMQP
                                          ┌─────────▼──────────┐
                                          │     RabbitMQ       │  order.exchange
                                          └─────────┬──────────┘
                                                    ▼
                                         ┌────────────────────┐
                                         │notification-service│:8084 (consumer)
                                         └────────────────────┘

  discovery-server :8761 (Eureka)   config-server :8888   Zipkin :9411
  All services register with Eureka & report traces to Zipkin.
```

## 3. Ports
| Service | Port |
|---|---|
| discovery-server (Eureka) | 8761 |
| config-server | 8888 |
| api-gateway | 8080 |
| auth-service | 8081 |
| product-service | 8082 |
| order-service | 8083 |
| notification-service | 8084 |
| RabbitMQ (mgmt UI) | 5672 / 15672 |
| Zipkin | 9411 |
| frontend (nginx) | 3000 |

## 4. Demo users (in-memory, BCrypt)
| Username | Password | Roles |
|---|---|---|
| `admin` | `admin123` | ROLE_ADMIN, ROLE_USER |
| `user` | `user123` | ROLE_USER |

## 5. Suggested classroom flow
1. Start infra + services (`docker compose up -d` then run each service, or use the run script).
2. Open the frontend → **Login** as `user` → observe JWT stored client-side.
3. **Products** tab → GET works for USER; POST/DELETE returns 403 (authorization demo).
4. Re-login as `admin` → POST/DELETE now allowed.
5. **Orders** tab → create order → order-service calls product-service, publishes to RabbitMQ.
6. **Notifications** tab → notification-service consumed the message (messaging demo).
7. **Concepts → Fault Tolerance** → toggle product-service off → create order → circuit
   breaker opens, fallback response returned (resilience demo).
8. Open **Zipkin (:9411)** → follow a single traceId across gateway → order → product.
9. Open **Eureka (:8761)** → all services registered. Open **RabbitMQ (:15672)** → queues.

## 6. Extension exercises for students
- Add a new downstream service and route it through the gateway.
- Swap RabbitMQ for Kafka.
- Add distributed rate limiting (Redis) at the gateway.
- Move JWT to RS256 with a JWKS endpoint.
- Add a database (Postgres) and Flyway migrations per service.
