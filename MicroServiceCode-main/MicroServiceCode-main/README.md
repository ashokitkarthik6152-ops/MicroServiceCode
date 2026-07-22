# Microservices Teaching Demo

A complete, classroom-ready **Spring Boot (Java 17) microservices reference project** for
teaching microservice architecture & system design, with a plain **HTML/CSS/JS** UI.

Every core concept a trainer needs is implemented and independently demoable:
**service discovery, centralized config, API gateway, authentication, authorization,
distributed request tracing, fault tolerance, and an asynchronous messaging queue.**

> **📚 Full trainer documentation set: [`docs/README.md`](docs/README.md)** — architecture
> diagrams, independent scaling, in-depth API gateway / fault tolerance / orchestration vs
> choreography, all core topics, a top-1% system-design Q&A, and verified references.
>
> Teaching plan: [`docs/PLAN.md`](docs/PLAN.md) · Reusable generation prompt: [`docs/PROMPT.md`](docs/PROMPT.md)

## Architecture

```
 Browser (HTML/JS/CSS, :3000)
        │  REST + JWT
        ▼
   api-gateway :8080  ── authN (verify JWT) + authZ (forward roles) + routing + CORS + circuit breaker
        │
        ├──────────────┬───────────────┬────────────────────┐
        ▼              ▼               ▼                    ▼
 auth-service    product-service   order-service ──AMQP──► RabbitMQ ──► notification-service
   :8081            :8082            :8083                              :8084
   issues JWT       catalog+authZ    R4j circuit breaker + retry,
                                     publishes OrderCreated

 discovery-server :8761 (Eureka)   config-server :8888   Zipkin :9411
 All services register with Eureka and report traces to Zipkin.
```

## Concept → code map

| Concept | Where |
|---|---|
| Service discovery / load balancing | `discovery-server` (Eureka) + `eureka-client` in every service; `lb://` URIs in the gateway |
| Centralized configuration | `config-server` + `config-repo/application.yml` (`optional:configserver` import) |
| API gateway | `api-gateway` routes in `application.yml` |
| **Authentication** | `auth-service` `JwtService` issues JWT; `api-gateway` `AuthenticationFilter` verifies it |
| **Authorization** | roles inside the JWT → forwarded as `X-Auth-Roles`; enforced in `product-service` `ProductController.requireAdmin` |
| Request tracing | Micrometer Tracing + Zipkin in every service; traceId/spanId in log pattern |
| **Fault tolerance** | `order-service` `ProductClient` (`@CircuitBreaker`+`@Retry`+fallback); gateway `CircuitBreaker` route filter → `/fallback` |
| **Messaging queue** | `order-service` publishes `OrderCreated` to RabbitMQ; `notification-service` `@RabbitListener` consumes |
| Observability | Spring Boot Actuator on every service |

## Prerequisites
- Java 17, Maven 3.6+, Docker (for RabbitMQ, Zipkin, and the frontend container)

## Run it

> **Full run & deploy guide (local + free cloud): [`docs/RUNNING.md`](docs/RUNNING.md).**
>
> Quickest start — everything in Docker with one command:
> ```bash
> docker compose -f docker-compose.full.yml up --build
> ```
> Then open http://localhost:3000. (Needs ~3–4 GB RAM for the full stack.)

```bash
# 1. infra + all services (Linux/macOS)
./run-all.sh

# ...or manually:
docker compose up -d                 # RabbitMQ, Zipkin, frontend
mvn -DskipTests package              # build all modules
java -jar discovery-server/target/discovery-server-1.0.0.jar   # then wait ~15s
java -jar config-server/target/config-server-1.0.0.jar
java -jar api-gateway/target/api-gateway-1.0.0.jar
java -jar auth-service/target/auth-service-1.0.0.jar
java -jar product-service/target/product-service-1.0.0.jar
java -jar order-service/target/order-service-1.0.0.jar
java -jar notification-service/target/notification-service-1.0.0.jar
```

Then open:
- **Frontend** — http://localhost:3000
- Eureka — http://localhost:8761
- Zipkin — http://localhost:9411
- RabbitMQ — http://localhost:15672 (guest/guest)

Stop with `./stop-all.sh`.

## Demo users
| Username | Password | Roles |
|---|---|---|
| `admin` | `admin123` | ROLE_ADMIN, ROLE_USER |
| `user` | `user123` | ROLE_USER |

## Suggested lesson walkthrough
1. **Login** as `user` → JWT stored in the browser.
2. **Products** → reading works; creating returns **403** (authorization). Re-login as `admin` → it works.
3. **Orders** → place an order; order-service calls product-service and publishes to RabbitMQ.
4. **Notifications** → notification-service consumed the event (async messaging).
5. **Fault tolerance** → stop `product-service`, place an order → circuit breaker opens, fallback returned.
6. **Tracing** → open Zipkin and follow one traceId across gateway → order → product.

See [`docs/PLAN.md`](docs/PLAN.md) for the full trainer guide and student exercises.

## Quick API test (without the UI)
```bash
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | jq -r .token)
curl -s localhost:8080/api/products -H "Authorization: Bearer $TOKEN" | jq
curl -s localhost:8080/api/orders -X POST -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"productId":"p1","quantity":2}' | jq
curl -s localhost:8080/api/notifications -H "Authorization: Bearer $TOKEN" | jq
```
