# Core Topics — Reference Notes

Concise, in-depth notes on every major microservices/system-design topic, each tied to the
code in this repo. Sources in [`../REFERENCES.md`](../REFERENCES.md).

---

## 1. Authentication & Authorization
- **AuthN = who you are; AuthZ = what you may do.** Do not conflate them.
- This repo: `auth-service` issues an **HS256 JWT** (jjwt) after BCrypt password check; the
  **gateway verifies the signature** and forwards `X-Auth-User`/`X-Auth-Roles`;
  `product-service` enforces role checks (writes need `ROLE_ADMIN`).
- **JWT structure:** `header.payload.signature`, base64url. Stateless — the server needn't
  store sessions; the token carries claims (`sub`, `roles`, `exp`).
- **HS256 vs RS256:** HS256 = shared symmetric secret (simple; all verifiers hold the
  secret). RS256 = private key signs, public key (JWKS endpoint) verifies — better when many
  independent services must verify without holding a signing secret. Production: prefer
  RS256 + rotating keys.
- **OAuth2 / OIDC:** the industry standard. OAuth2 = *authorization* (access tokens,
  scopes); **OIDC** adds *authentication* (ID token) on top. Roles: Resource Owner, Client,
  Authorization Server, Resource Server. Grant types: Authorization Code (+ PKCE for
  SPAs/mobile), Client Credentials (service-to-service). Real systems use Keycloak/Auth0/
  Cognito as the Authorization Server instead of a hand-rolled `auth-service`.
- **Token pitfalls:** short-lived access tokens + refresh tokens; validate `exp`, `iss`,
  `aud`; store in memory (not localStorage) to reduce XSS risk; revocation is hard with pure
  JWT (use short TTL + a denylist or introspection).
- **Service-to-service:** mTLS (often via service mesh) and/or client-credentials tokens.

## 2. Service Discovery & Load Balancing
- Instances come and go (autoscaling, failures); hard-coded hosts don't work.
- **Client-side discovery** (this repo: Eureka + Spring Cloud LoadBalancer): client queries
  the registry and picks an instance. **Server-side discovery**: a LB/router does it (K8s
  Service, AWS ELB).
- **Registry** is itself a service (Eureka, Consul, etcd, Zookeeper). Eureka is **AP**
  (favors availability; may serve slightly stale data).
- **Load-balancing strategies:** round-robin, least-connections, weighted, consistent
  hashing (for cache affinity). Health checks remove bad instances.
- In Kubernetes, DNS-based Service discovery usually replaces Eureka.

## 3. Centralized Configuration
- **Externalize config** (12-Factor III): same artifact, different config per environment.
- This repo: `config-server` (native backend reading `config-repo/`), imported as
  `optional:configserver` so services still boot if it's down (resilient config).
- Production: back it with git (audit/rollback) and a secrets manager (Vault, AWS Secrets
  Manager) for sensitive values; in K8s, ConfigMaps + Secrets. Support **dynamic refresh**
  (`@RefreshScope`, Spring Cloud Bus) to change config without redeploy.

## 4. Messaging & Asynchronous Communication
- **Sync (request/response, REST/gRPC)** couples caller to callee availability & latency.
  **Async (messaging)** decouples them in time (temporal decoupling) and space.
- This repo: RabbitMQ; `order-service` publishes `OrderCreated` to a topic exchange;
  `notification-service` consumes from a bound queue.
- **Broker models:** *Message queue* (RabbitMQ, SQS — competing consumers, message deleted
  on ack) vs *Event log/stream* (Kafka — retained, replayable, multiple consumer groups).
- **Delivery semantics:** at-most-once, **at-least-once** (common; needs idempotent
  consumers), exactly-once (hard; usually simulated via idempotency + dedup).
- **Patterns:** pub/sub, competing consumers, dead-letter queue (DLQ) for poison messages,
  **transactional outbox** for reliable publishing (see ORCHESTRATION_VS_CHOREOGRAPHY.md),
  backpressure via bounded queues + prefetch.
- **EDA (event-driven architecture):** services emit domain events; others react — enables
  choreography, CQRS, and audit via event history.

## 5. Distributed Tracing & Observability
- **Three pillars:** logs, metrics, traces.
- This repo: **Micrometer Tracing + Zipkin** on every service; a **trace ID** is generated
  at the edge and **propagated** (W3C `traceparent`) so one request is stitched across
  services; `traceId/spanId` appear in the log pattern (correlation).
- **OpenTelemetry (OTel)** is the vendor-neutral standard for generating/exporting
  telemetry; Zipkin/Jaeger/Tempo store and visualize traces.
- **RED** (Rate, Errors, Duration) for request-driven services; **USE** (Utilization,
  Saturation, Errors) for resources. SLIs/SLOs/SLAs and error budgets (Google SRE).

## 6. Data Management — Database per Service
- **Each service owns its data**; others access it only via the service's API/events. This
  preserves loose coupling and independent scaling/deployment.
- Consequence: **no distributed ACID transactions** → use **sagas** for cross-service
  consistency and **API composition / CQRS** for cross-service queries.
- **Polyglot persistence:** pick the right store per service (relational, document,
  key-value, graph, search).
- Migrations per service (Flyway/Liquibase); never share schemas.

## 7. CQRS & Event Sourcing
- **CQRS** (Command Query Responsibility Segregation): separate the write model (commands)
  from the read model (queries), often as separate stores updated via events. Scales reads
  and writes independently; enables cross-service read views (materialized views). Cost:
  eventual consistency + more moving parts.
- **Event Sourcing:** persist state as an append-only log of events; current state is a
  fold over events. Gives a full audit log and time-travel; pairs naturally with CQRS and
  EDA. Cost: complexity, event schema evolution, rebuilding projections.

## 8. Consistency, CAP & PACELC
- **CAP:** under a network **P**artition you must choose **C**onsistency or
  **A**vailability. (You always "have" P in distributed systems.)
- **PACELC** (Abadi) extends it: *else* (no partition) you trade **L**atency vs
  **C**onsistency. More realistic for design.
- **Strong vs eventual consistency:** microservices lean eventual (BASE) across services;
  keep strong consistency within a service/aggregate.
- **Consensus:** Paxos/Raft for agreement (used by etcd/Consul/Zookeeper). Quorums
  (`R + W > N`) tune consistency in replicated stores (Kleppmann, DDIA ch. 5, 9).

## 9. Idempotency & Exactly-Once Effects
- Retries + at-least-once delivery mean duplicates happen. Design **idempotent** handlers:
  idempotency keys, natural keys/upserts, dedup tables. This makes retries and redeliveries
  safe (see FAULT_TOLERANCE.md §retry).

## 10. Deployment, Containers & Orchestration
- **Containers (Docker)** package the service + deps immutably; **Kubernetes** schedules,
  scales, self-heals, and networks them.
- **CI/CD**: build → test → containerize → deploy per service (independent pipelines).
- **Release strategies:** blue-green, canary, rolling; feature flags to decouple deploy
  from release.
- **Service mesh (Istio/Linkerd):** offloads mTLS, retries, traffic policy, and telemetry
  to sidecars (east-west), complementing the edge gateway (north-south).

## 11. API Design & Versioning
- Contract-first; be explicit about compatibility. **Backward-compatible changes** (add
  optional fields) don't need a new version; breaking changes do (URI `/v2`, header, or
  content negotiation). **Consumer-driven contract tests** (Pact) catch breakage early.
- REST vs gRPC (efficient, typed, streaming; good east-west) vs GraphQL (client-shaped
  queries; good for BFF/aggregation).

## 12. The Twelve-Factor App (Heroku)
Codebase, Dependencies, **Config**, Backing services, Build/release/run, **Processes
(stateless)**, Port binding, **Concurrency (scale out)**, Disposability, Dev/prod parity,
**Logs (as streams)**, Admin processes. A practical baseline for cloud-native services.

## 13. Cross-cutting design principles
- **Bounded context / DDD** (Evans) → service boundaries follow business domains.
- **Loose coupling, high cohesion.** Change one service without touching others.
- **Design for failure** (everything fails; degrade gracefully).
- **Automate everything** (infra as code, CI/CD, observability).
- **Avoid the distributed monolith** — the worst outcome of bad boundaries.

## 14. Common anti-patterns
Distributed monolith · shared database · chatty/synchronous call chains · god gateway/ESB ·
missing timeouts & retries → cascading failure · no correlation/tracing · nano-services
(too fine-grained) · big-bang rewrite instead of Strangler Fig migration (Fowler).
