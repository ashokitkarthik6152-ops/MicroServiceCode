# Theory 01 — Foundations, Networking & Protocols (Modules 1–3)

Covers syllabus **Module 1 (Introduction)**, **Module 2 (Networking & Communication)**, and
**Module 3 (Protocols)**. Each sub-topic has **Theory → Practical → Interview Q&A**.

---

# Module 1 — Introduction to System Design

## 1.1 What is System Design

### Theory
System design is the process of defining the **architecture, components, interfaces, and data**
of a system to satisfy explicit **functional requirements** (what it must do) and
**non‑functional requirements / NFRs** (how well: scalability, availability, latency,
consistency, security, cost). It sits between requirements and code: you decide *how the pieces
fit* before writing them.

Two altitudes:
- **HLD (High-Level Design):** the boxes and arrows — services, databases, caches, queues,
  CDNs — and how data flows between them.
- **LLD (Low-Level Design):** the internals of a box — classes, interfaces, DB schema, API
  contracts, algorithms, concurrency.

### Practical
Take any app you use (say, a URL shortener). On paper, list 3 functional requirements
("shorten a URL", "redirect", "show click count") and 3 NFRs ("redirect < 100 ms", "99.9%
uptime", "billions of URLs"). This one page is the seed of every design.

### Interview Q&A
- **Q: What's the difference between functional and non-functional requirements?**
  Functional = features/behaviour ("user can post a tweet"). Non-functional = quality
  attributes ("timeline loads in < 200 ms at 10k QPS, 99.99% available"). NFRs usually drive
  the *architecture*.
- **Q: HLD vs LLD?** HLD is system-wide (components + interactions); LLD is per-component
  (classes, schema, APIs). Interviews for seniors lean HLD; for LLD/OOD rounds, LLD.

## 1.2 Why System Design is Important

### Theory
Correct-but-unscalable systems fail in production: they fall over under load, lose data, or
cost too much. Good design lets a system **scale, stay available, evolve, and stay affordable**.
It also aligns teams (clear ownership/contracts) and reduces rework.

### Interview Q&A
- **Q: Why not just build and scale later?** Some decisions are expensive to reverse (data
  model, sync vs async coupling, single-region vs multi-region). Design surfaces those early.

## 1.3 Evolution of System Design

### Theory
Progression seen in industry: **single server** → **separate DB tier** → **horizontal scaling
behind a load balancer** → **caching + CDN** → **DB replication & sharding** → **service
decomposition (SOA/microservices)** → **event-driven & cloud-native (containers, autoscaling,
serverless)**. Each step answers a specific bottleneck; don't skip ahead without a reason.

### Practical
Sketch the 7 stages above and annotate which metric forces each transition (CPU, DB reads,
latency, team size).

### Interview Q&A
- **Q: When do you move from a monolith to microservices?** When you have a concrete driver —
  independent scaling of one part, team autonomy, or divergent tech needs — *and* the ops
  maturity (CI/CD, observability). Otherwise you get a distributed monolith.

---

# Module 2 — Networking & Communication

## 2.1 Role of Networking in System Design

### Theory
Distributed systems are just computers talking over a network — which is **unreliable, has
latency, and limited bandwidth** (see "Fallacies of Distributed Computing"). Every remote call
can fail, be slow, or be duplicated; design must assume this (timeouts, retries, idempotency).

## 2.2 Networking Fundamentals

### Theory
- **OSI/TCP-IP layers** (practically: link → IP → TCP/UDP → application/HTTP).
- **Latency vs bandwidth vs throughput:** latency = delay for one message; bandwidth = pipe
  width; throughput = actual delivered rate.
- **Packets, ports, sockets:** a service listens on a `(IP, port)`; a socket is one connection.

### Practical
On the running demo: `curl -v localhost:8080/api/products` and read the connection setup, the
`Host` header, and the port. Then `traceroute` a public site to *see* hops and latency.

### Interview Q&A
- **Q: Which is usually the bottleneck for a global app — latency or bandwidth?** Latency
  (speed of light + round trips). Fix with CDNs/edge, fewer round trips, and connection reuse.

## 2.3 IP Addresses

### Theory
IPv4 (32-bit, exhausted → NAT) vs IPv6 (128-bit). **Public vs private** ranges; **static vs
dynamic**. In cloud, instances get private IPs inside a VPC and reach the internet via a
gateway/NAT.

### Interview Q&A
- **Q: Why do we still need NAT/private IPs?** IPv4 scarcity and security (internal services
  aren't directly reachable from the internet).

## 2.4 How DNS Works

### Theory
DNS maps a **hostname → IP**. Resolution: browser cache → OS → recursive resolver → root → TLD
(`.com`) → authoritative server. Records: **A/AAAA** (IP), **CNAME** (alias), **MX** (mail),
**NS**. **TTL** controls caching. DNS is also a **load-balancing / failover** tool (round-robin
DNS, GeoDNS to route users to the nearest region).

### Practical
`dig +trace example.com` to watch the root→TLD→authoritative walk. `dig A github.com` and note
the TTL. Discuss how lowering TTL speeds failover but increases query load.

### Interview Q&A
- **Q: How does DNS help availability/geo-routing?** GeoDNS/latency-based routing returns
  different IPs by client location; health-checked DNS drops dead endpoints. Trade-off: TTL
  caching delays propagation.

## 2.5 Client–Server Model

### Theory
Clients request, servers respond; servers are typically **stateless** so any replica can serve
any request (state pushed to DB/cache/token). Contrast with **peer-to-peer**. Most web systems
are client-server with layered tiers (web → app → data).

### Practical
In this repo the browser (client) calls `api-gateway` (server), which calls downstream
services (which are themselves clients of `product-service`). Trace one request in Zipkin to
see the client-server chain.

## 2.6 Forward Proxy vs Reverse Proxy

### Theory
- **Forward proxy** sits in front of *clients* (egress): hides/aggregates clients, filtering,
  corporate proxy.
- **Reverse proxy** sits in front of *servers* (ingress): TLS termination, routing, caching,
  compression, load balancing. Nginx / an API gateway are reverse proxies.

### Practical
The `api-gateway` (Spring Cloud Gateway) *is* a reverse proxy: it terminates the client
connection, adds headers (`X-Auth-Roles`), and forwards to backends via `lb://`.

### Interview Q&A
- **Q: Reverse proxy vs load balancer vs API gateway?** A reverse proxy forwards requests; a
  load balancer is a reverse proxy specialized in *distributing* traffic; an API gateway adds
  API concerns (authN/Z, rate limiting, aggregation, versioning). They overlap.

## 2.7 Load Balancers

### Theory
Distribute traffic across replicas for **scale + availability**. **L4** (TCP/UDP, fast, no
payload inspection) vs **L7** (HTTP-aware: route by path/header, TLS, sticky sessions).
Algorithms: round-robin, least-connections, weighted, IP-hash, consistent hashing. Must
**health-check** and drain unhealthy nodes. (Deep dive: [`../../concepts/API_GATEWAY.md`](../../concepts/API_GATEWAY.md) and
[`../../architecture/SCALING.md`](../../architecture/SCALING.md).)

### Practical
Start two instances of `product-service` on different ports; Eureka + client-side LB will
round-robin between them. Kill one and watch requests still succeed.

### Interview Q&A
- **Q: L4 vs L7 load balancing?** L4 routes on IP/port (fast, protocol-agnostic); L7 routes on
  HTTP content (path, cookie, header) enabling smart routing, TLS, and caching at higher CPU cost.
- **Q: Server-side vs client-side load balancing?** Server-side = a LB box in the path
  (ELB/Nginx). Client-side = the caller picks an instance from a registry (Eureka + Ribbon/
  Spring LoadBalancer) — fewer hops, but the client needs the registry.

## 2.8 API Gateway

### Theory
Single entry point for clients: **routing, authN/Z, rate limiting, request aggregation,
protocol translation, CORS, caching, circuit breaking**. Enables the **BFF** (Backend for
Frontend) pattern. Risk: becoming a bottleneck / god-object — keep it thin.

### Practical / reference implementation
See [`../../concepts/API_GATEWAY.md`](../../concepts/API_GATEWAY.md) and `api-gateway/` — JWT
verification, role forwarding, CORS, and a Resilience4j circuit-breaker route to `/fallback`.

### Interview Q&A
- **Q: What belongs in the gateway vs the service?** Cross-cutting edge concerns (auth,
  rate-limit, routing, TLS) in the gateway; business rules and fine-grained authorization in the
  service. Don't put domain logic in the gateway.

## 2.9 Content Delivery Networks (CDN)

### Theory
Geographically distributed caches near users for **static/edge content** (images, JS, video
segments) and increasingly dynamic/edge compute. Cuts latency and origin load. Concepts:
**edge/PoP, origin, cache-control/TTL, cache invalidation/purge, push vs pull CDN, signed URLs**.

### Practical
Discuss how the Netflix/YouTube case study uses a CDN for video segments
([`../case-studies/03-video-streaming-netflix.md`](../case-studies/03-video-streaming-netflix.md)).

### Interview Q&A
- **Q: How do you invalidate CDN content?** Versioned URLs (`app.v123.js`) — best, immutable;
  or explicit purge/short TTL. Prefer content-hashed filenames so caches never serve stale.

---

# Module 3 — Protocols

## 3.1 Protocols Introduction

### Theory
A protocol is an agreed format + rules for exchange. Layers: **IP** (addressing), **TCP/UDP**
(transport), **TLS** (encryption), **HTTP/gRPC/WebSocket/MQTT** (application). Choice affects
latency, reliability, and streaming ability.

## 3.2 TCP vs UDP

### Theory
- **TCP:** connection-oriented, reliable, ordered, congestion-controlled. Used by HTTP, DBs.
- **UDP:** connectionless, no delivery guarantee, low overhead. Used by DNS, VoIP, video, games,
  QUIC/HTTP-3 (which adds reliability on top of UDP).

### Interview Q&A
- **Q: Why does video calling use UDP?** For real-time media, *timeliness beats
  completeness* — a late packet is useless, so dropping it is better than retransmitting.

## 3.3 HTTP & HTTPS

### Theory
HTTP: request/response, **methods** (GET/POST/PUT/PATCH/DELETE), **status codes**
(2xx/3xx/4xx/5xx), **headers**, statelessness. **HTTPS = HTTP over TLS** (encryption +
integrity + server identity via certificates). Versions: **1.1** (keep-alive), **2** (multiplexing,
header compression), **3** (QUIC/UDP, no head-of-line blocking).

### Practical
`curl -v https://github.com` — inspect the TLS handshake, HTTP version, and headers. On the
demo, note the gateway sets CORS and auth headers.

### Interview Q&A
- **Q: What does HTTP/2 multiplexing solve?** Multiple concurrent requests over one TCP
  connection (no HTTP/1.1 head-of-line blocking at the request level), fewer connections, lower
  latency.
- **Q: Is HTTPS enough for security?** It secures transport, not the app — you still need
  authN/Z, input validation, and secret management.

## 3.4 API Design Principles

### Theory
- **REST:** resources + HTTP verbs, statelessness, proper status codes, **idempotency** (GET/
  PUT/DELETE idempotent; POST not), **versioning** (`/v1`), pagination, filtering, HATEOAS
  (optional).
- Good APIs are **consistent, backward-compatible, well-documented (OpenAPI), and secure**.
- Idempotency keys for safe retries on writes.

### Practical
Review the demo's REST endpoints (`/api/auth/login`, `/api/products`, `/api/orders`). Add a
`?page=&size=` pagination contract to products as an exercise.

### Interview Q&A
- **Q: How do you evolve an API without breaking clients?** Additive changes only, version when
  breaking, deprecate with timelines, tolerant readers, contract tests.
- **Q: How do you make a POST safe to retry?** Client sends an **idempotency key**; server
  dedupes so repeated requests create the resource once.

## 3.5 Communication Protocols (styles)

### Theory
- **Synchronous:** REST, **gRPC** (HTTP/2 + protobuf, fast, typed, streaming) — caller waits.
- **Asynchronous / messaging:** queues & brokers (RabbitMQ, Kafka) — decoupling, buffering,
  pub/sub. (See [`../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md`](../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md).)
- **Real-time:** **WebSocket** (full-duplex), **SSE** (server→client stream), long polling.

### Practical
The demo shows both: sync REST gateway→services, and async `order-service`→RabbitMQ→
`notification-service`. The WhatsApp case study uses WebSockets for real-time delivery.

### Interview Q&A
- **Q: REST vs gRPC?** REST is ubiquitous, human-readable, cache-friendly (good for public/edge
  APIs). gRPC is faster, strongly-typed, supports streaming (good for internal service-to-service).
- **Q: When WebSocket vs polling?** WebSocket/SSE for push/low-latency (chat, live scores);
  polling only for simple, infrequent updates.

## 3.6 Modern API Protocols

### Theory
- **GraphQL:** client-specified queries, one endpoint, avoids over/under-fetching; cost:
  caching and query-complexity control are harder.
- **gRPC / protobuf:** binary, contract-first, great for microservices.
- **Webhooks:** server→client event callbacks (reverse API).
- **MQTT/AMQP:** IoT / messaging.

### Interview Q&A
- **Q: GraphQL vs REST — when GraphQL?** When clients (esp. mobile) need flexible, aggregated
  reads across many resources and you want to minimize round trips; be ready to handle caching
  and query-depth limits.

---

## Recap
You can now trace a request from **DNS → TCP/TLS → HTTP → reverse proxy/LB → gateway →
service**, choose a communication style, and design a clean API. Next:
[`02-architecture-web-scalability.md`](02-architecture-web-scalability.md).
