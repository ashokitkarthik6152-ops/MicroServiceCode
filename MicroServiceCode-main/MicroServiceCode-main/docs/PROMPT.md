# Master Prompt (ACU-efficient)

Copy-paste this single prompt into Devin to (re)generate the whole teaching project.
It is written to be **token/ACU-lean**: it fixes every technical decision up front so the
agent never has to ask clarifying questions or explore alternatives.

---

> Build a **teaching-grade microservices reference project** for a training course on
> microservice architecture & system design. One command must bring it up.
>
> **Stack (do not deviate, do not ask):** Java 17, Spring Boot 3.3.x, Spring Cloud
> 2023.0.x, Maven multi-module. Frontend = plain **HTML + CSS + vanilla JS** (no build
> step). Infra via **docker-compose** (RabbitMQ + Zipkin). In-memory data (no external DB)
> so it runs anywhere.
>
> **Modules (each a Spring Boot app):**
> 1. `discovery-server` – Eureka (service discovery / load balancing).
> 2. `config-server` – Spring Cloud Config, native backend (centralized config).
> 3. `api-gateway` – Spring Cloud Gateway: routing, global **JWT auth** filter,
>    **role-based authZ**, CORS, request-logging/tracing filter, Resilience4j
>    circuit-breaker route with fallback.
> 4. `auth-service` – issues **JWT** (HS256, jjwt), BCrypt in-memory users with roles
>    (`ROLE_USER`, `ROLE_ADMIN`) → demonstrates authentication + authorization.
> 5. `product-service` – secured product catalog (in-memory CRUD).
> 6. `order-service` – creates orders; calls product-service via WebClient +
>    **Resilience4j** (circuit breaker + retry + time limiter + fallback); publishes
>    `OrderCreated` to **RabbitMQ** (messaging queue).
> 7. `notification-service` – consumes `OrderCreated` from RabbitMQ (async decoupling).
> 8. `frontend` – single-page HTML/CSS/JS UI with tabs for Login, Products, Orders,
>    Notifications, and a "Concepts" panel that live-demos each pattern (e.g. trip the
>    circuit breaker, watch the queue, view trace IDs). Calls the gateway at :8080.
>
> **Cross-cutting (the "missing things" — include all):** Micrometer Tracing + Zipkin with
> traceId/spanId in logs and propagated across services; Spring Boot Actuator on every
> service; Eureka client on every service; each service keeps a full local `application.yml`
> so it still boots if config-server is down (`optional:configserver`); Resilience4j
> dashboards via actuator; sensible ports (8761/8888/8080/8081/8082/8083/8084).
>
> **Deliverables:** all module code, `docker-compose.yml` (RabbitMQ+Zipkin+frontend nginx),
> a root `README.md` with an architecture diagram, a table mapping every requested concept
> → where it lives in the code, and step-by-step run instructions. Verify each module
> compiles. Then open a PR.
>
> Be concise; do not print large file contents back to me — just build, verify, and PR.

---

### Why this prompt is ACU-efficient
- **Zero back-and-forth:** every version, port, and library is pinned, so the agent
  doesn't burn tokens asking questions or comparing options.
- **No heavy infra:** in-memory data + docker only for RabbitMQ/Zipkin keeps builds fast.
- **"Don't echo files":** explicitly tells the agent not to dump code into chat (chat
  output is the biggest ACU sink).
- **Bounded scope:** a fixed module list prevents scope creep.
