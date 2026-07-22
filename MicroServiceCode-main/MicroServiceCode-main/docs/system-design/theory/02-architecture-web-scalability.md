# Theory 02 — Architecture, Web Concepts & Scalability (Modules 4–6)

Covers **Module 4 (Architectural Patterns)**, **Module 5 (Web Concepts)**, and
**Module 6 (Scalability)**. Format per topic: **Theory → Practical → Interview Q&A**.

---

# Module 4 — Architectural Patterns

## 4.1 Introduction to Architecture

### Theory
Architecture = the significant decisions (structure, boundaries, communication, data ownership)
that are hard to change later. It's shaped by **NFRs** (scale, availability, latency, team
size). "There is no best architecture, only trade-offs for a context."

## 4.2 Design Patterns & Architectural Styles

### Theory
- **Architectural styles:** layered/n-tier, client-server, microservices, event-driven,
  pipe-and-filter, hexagonal/ports-and-adapters, serverless.
- **Distributed patterns:** API Gateway, Service Discovery, Circuit Breaker, Saga, CQRS,
  Event Sourcing, Outbox, Sidecar/Service Mesh, Strangler Fig. (Reference implementations and
  deep dives in [`../../concepts/`](../../concepts/).)

### Interview Q&A
- **Q: Difference between a design pattern and an architectural style?** A design pattern is a
  reusable solution at code level (Factory, Observer); an architectural style is a system-level
  organization (microservices, EDA).

## 4.3 Multi-Tier Architecture

### Theory
Separate **presentation (UI) → application (business logic) → data (DB)** tiers. Benefits:
independent scaling per tier, clearer responsibilities, security zones. A **monolith** can be
well-layered internally (modular monolith) — layering ≠ microservices.

### Practical
The demo is effectively 3-tier: `frontend` (presentation) → gateway + services (application)
→ in-memory stores (data). Discuss what changes if the data tier becomes Postgres + Redis.

### Interview Q&A
- **Q: Is a monolith always bad?** No. Start with a modular monolith; it's simpler to build,
  test, and deploy. Split out services only when a real driver appears.

## 4.4 Microservices Architecture

### Theory
Small, independently deployable services aligned to **bounded contexts**, each owning its data
(**database per service**), communicating via APIs/events. Benefits: independent scaling &
deploys, team autonomy, fault isolation, tech diversity. Costs: distributed-systems complexity
(network failures, eventual consistency, observability, testing). Anti-pattern: **distributed
monolith** (services that must deploy together / share a DB).

### Practical / reference implementation
This entire repo is the lab: service discovery, gateway, config, JWT auth, resilience,
messaging, tracing — see [`../../PLAN.md`](../../PLAN.md) and
[`../../architecture/ARCHITECTURE.md`](../../architecture/ARCHITECTURE.md).

### Interview Q&A
- **Q: How do you define service boundaries?** By bounded context / business capability — data
  that changes together lives together; one team owns a service; a typical feature touches one
  service.
- **Q: How do services share data without a shared DB?** APIs for queries, **events** for
  propagation (each service keeps a local read model), Saga for cross-service transactions.

## 4.5 Event-Driven Architecture (EDA)

### Theory
Services communicate by **producing/consuming events** through a broker (Kafka/RabbitMQ),
decoupling producers from consumers in time and space. Enables async workflows, buffering,
pub/sub fan-out, and **choreography**. Concepts: **event notification, event-carried state
transfer, event sourcing, CQRS**. Trade-off: eventual consistency and harder debugging → need
tracing + idempotent consumers + DLQs.

### Practical
`order-service` publishes `OrderCreated`; `notification-service` consumes it via RabbitMQ. See
[`../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md`](../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md).

### Interview Q&A
- **Q: Orchestration vs choreography?** Orchestration = a central coordinator drives the steps
  (explicit, easy to reason about, single point of logic). Choreography = services react to
  events (loose coupling, but harder to trace). Use orchestration for complex/ordered flows,
  choreography for simple fan-out.
- **Q: How do you make event consumers safe?** Idempotency (dedupe by event id), at-least-once
  delivery handling, retries with backoff, dead-letter queues.

---

# Module 5 — Web Concepts in System Design

## 5.1 Introduction
### Theory
The web layer's core concerns: **state management, data formats, cross-origin access, and
security**. These decide how well you scale horizontally.

## 5.2 Stateless vs Stateful

### Theory
- **Stateless service:** keeps no client session locally; every request carries what's needed
  (e.g. a JWT). Any replica can serve any request → trivially horizontally scalable.
- **Stateful service:** holds session/connection state (game servers, chat gateways holding
  WebSocket connections) → needs sticky routing or an external state store.

### Practical
The demo is stateless: login returns a **JWT**; the gateway verifies it per request, so you can
run N gateway/service replicas with no session replication. Contrast with chat servers in the
WhatsApp case study that hold live connections (stateful) and need a session registry.

### Interview Q&A
- **Q: Why prefer stateless services?** Horizontal scaling, easy failover, no session
  replication. Push state to tokens, DBs, or a distributed cache.
- **Q: How do you scale a stateful (WebSocket) tier?** Externalize the mapping (user→server) in
  a registry, use a pub/sub backplane to route messages between servers, and consistent hashing
  for connection placement.

## 5.3 Managing State

### Theory
Where to keep state: **client (cookies, localStorage, JWT), server session store (Redis),
database, or distributed cache**. **Sticky sessions** pin a user to one server (simple, but
hurts rebalancing/failover). Prefer externalized session stores.

### Interview Q&A
- **Q: JWT vs server-side sessions?** JWT = stateless, scalable, but hard to revoke and bigger
  per request; sessions = easy revoke/rotate but need a shared store. Often: short-lived JWT +
  refresh token + a revocation list.

## 5.4 Data Exchange & Storage (formats)

### Theory
- **JSON** (ubiquitous, human-readable), **Protobuf/Avro/Thrift** (compact, schema'd, fast),
  **XML** (legacy). Schema evolution matters (backward/forward compatibility).
- Client storage: cookies (sent automatically, `HttpOnly`/`Secure`), localStorage/sessionStorage.

### Interview Q&A
- **Q: JSON vs Protobuf?** JSON for public/debuggable APIs; Protobuf for high-throughput
  internal RPC (smaller, faster, typed) but not human-readable and needs schema management.

## 5.5 Cross-Origin Resource Sharing (CORS)

### Theory
Browsers enforce the **same-origin policy**; CORS is the server opting-in to cross-origin calls
via `Access-Control-Allow-Origin/Methods/Headers`, with **preflight** `OPTIONS` for non-simple
requests. It's a browser mechanism, not a server security boundary.

### Practical
The `api-gateway` sets CORS headers so the `:3000` frontend can call `:8080`. Break it (remove
the allowed origin) and watch the browser block the response.

### Interview Q&A
- **Q: Does CORS make my API secure?** No. It only controls which *browser* origins may read
  responses. Server-side authN/Z still required; non-browser clients ignore CORS.

## 5.6 Web Security Basics

### Theory
OWASP-style essentials: **HTTPS everywhere, input validation, output encoding (XSS), CSRF
tokens/SameSite cookies, SQL/NoSQL injection prevention (parameterized queries), authN/Z, rate
limiting, secrets management, secure headers (CSP, HSTS)**. (More in Module 10.)

### Interview Q&A
- **Q: XSS vs CSRF?** XSS = injecting scripts that run in the victim's browser (fix: encode
  output, CSP). CSRF = tricking the browser into sending an authenticated request (fix: CSRF
  tokens, `SameSite` cookies).

---

# Module 6 — Scalability

## 6.1 Introduction to Scalability

### Theory
Scalability = handling growth (users/data/traffic) by adding resources without redesign.
**Vertical (scale up)** = bigger machine (simple, limited, single point of failure).
**Horizontal (scale out)** = more machines (near-unlimited, needs statelessness + LB + data
partitioning). Watch for **Amdahl's/Universal Scalability Law**: contention and coherence limit
gains.

### Interview Q&A
- **Q: Vertical vs horizontal scaling?** Vertical is easy but capped and risky (one big box);
  horizontal scales far and is resilient but requires stateless services, load balancing, and
  partitioned/replicated data.

## 6.2 Scaling Strategies

### Theory
Toolbox: **stateless app tier + LB, caching (client/CDN/app/DB), read replicas, sharding,
async/queues to smooth spikes, CDN for static/edge, denormalization/CQRS for read-heavy,
autoscaling, microservice decomposition for independent scaling**. Identify the *specific*
bottleneck first (CPU, DB, network, lock contention).

### Practical
Reference [`../../architecture/SCALING.md`](../../architecture/SCALING.md): each demo service
is stateless and can run N replicas; the read-heavy `product-service` is the one you'd cache
and add read replicas to first.

### Interview Q&A
- **Q: A read-heavy service is slow — how do you scale it?** Cache hot reads, add read replicas,
  denormalize/precompute, use a CDN for cacheable responses, and only shard when a single
  primary can't hold the write/data volume.

## 6.3 Types of Load Balancers

### Theory
**L4 (transport)** vs **L7 (application)**; **hardware vs software (Nginx/HAProxy) vs
cloud/managed (ELB/ALB/GLB)**; **global (GSLB/DNS/anycast)** vs **local**. Health checks and
connection draining are mandatory. (See also Module 2.7.)

### Interview Q&A
- **Q: How does a global load balancer route users?** By geography/latency (GeoDNS/anycast) to
  the nearest healthy region, then a regional/local LB spreads across instances.

## 6.4 Load Balancing Algorithms

### Theory
- **Round-robin / weighted RR** — even/weighted spread.
- **Least connections / least response time** — adapts to load.
- **IP-hash** — stickiness by client.
- **Consistent hashing** — minimal reshuffling when nodes change (used for caches/shards).

### Practical
With two `product-service` instances registered in Eureka, client-side LB round-robins.
Discuss why a cache cluster would use **consistent hashing** instead.

### Interview Q&A
- **Q: Why consistent hashing for caches/shards?** Adding/removing a node remaps only ~1/N keys
  instead of nearly all, avoiding a cache stampede and mass re-sharding.

## 6.5 Auto Scaling

### Theory
Automatically add/remove instances based on **metrics** (CPU, RPS, queue depth, latency) or
**schedules/predictions**. Needs stateless instances, fast startup, health checks, and
sensible min/max + cooldowns to avoid flapping. Complements (doesn't replace) capacity planning.

### Practical
Discuss which metric would trigger scaling for each demo service (gateway: RPS/CPU;
order-service: queue depth/latency). Container platforms (K8s HPA) implement this.

### Interview Q&A
- **Q: What can break autoscaling?** Stateful instances, slow cold starts, scaling on the wrong
  metric, downstream (DB) that can't scale with the app tier, and flapping without cooldowns.

---

## Recap
You can pick an architectural style, keep the web tier stateless, and choose the right scaling
levers (LB algorithm, replicas, autoscaling). Next:
[`03-storage-performance.md`](03-storage-performance.md) — where the data lives and how to make
it fast.
