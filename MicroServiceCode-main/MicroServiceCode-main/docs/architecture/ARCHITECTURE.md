# Architecture

This system is a deliberately small but *complete* microservices reference. It shows the
canonical building blocks Sam Newman calls the "platform" around services (Newman,
*Building Microservices*, 2e, ch. 1 & 5) and the supporting patterns Chris Richardson
catalogs at microservices.io.

## C4 Level 1 — System context

```
                 ┌─────────────────────────────────────────────┐
   Trainer /     │              Microservices Demo             │
   Student  ───► │   (single system, 7 Spring Boot services)   │
   (browser)     └─────────────────────────────────────────────┘
                        │              │              │
                        ▼              ▼              ▼
                   RabbitMQ         Zipkin         Eureka
                   (broker)      (trace store)   (registry)
```

## C4 Level 2 — Container / service view

```
 ┌────────────────────────────────────────────────────────────────────────────┐
 │                              CLIENT TIER                                     │
 │   Browser SPA (HTML/CSS/JS)  ── all calls via Authorization: Bearer <JWT> ──┐│
 └───────────────────────────────────────────────────────────────────────────┘│
                                     │ HTTPS/REST                               │
                                     ▼                                          │
 ┌────────────────────────────────────────────────────────────────────────────┐
 │                              EDGE TIER                                       │
 │   api-gateway :8080                                                          │
 │     • routing (path → service)      • CORS                                   │
 │     • authN: verify JWT signature   • authZ: forward X-Auth-User/Roles       │
 │     • per-route circuit breaker → /fallback                                  │
 └────────────────────────────────────────────────────────────────────────────┘
        │                    │                    │                    │
        ▼                    ▼                    ▼                    ▼
 ┌────────────┐      ┌───────────────┐    ┌───────────────┐   ┌────────────────────┐
 │auth-service│:8081 │product-service│:82 │ order-service │:83│notification-service│:84
 │ issue JWT  │      │ catalog + AuthZ│   │ orchestrates: │   │  @RabbitListener    │
 │ (HS256)    │      │ (ROLE_ADMIN    │   │  call product │   │  (async consumer)   │
 │            │      │  for writes)   │   │  + publish evt│   │                     │
 └────────────┘      └───────────────┘    └──────┬────────┘   └─────────▲──────────┘
                                                 │ AMQP publish          │ AMQP deliver
                                                 ▼                       │
                                          ┌───────────────────────────────────┐
                                          │  RabbitMQ  order.exchange (topic)  │
                                          │  routing key order.created →       │
                                          │  queue order.notifications         │
                                          └───────────────────────────────────┘

 PLATFORM TIER (cross-cutting):
   discovery-server :8761  — Eureka registry; every service registers & discovers peers
   config-server    :8888  — centralized config (native backend, optional import)
   Zipkin           :9411  — receives spans from every service (Micrometer Tracing)
```

## Component responsibilities (single responsibility per service)

| Service | Bounded context | Owns | Talks to |
|---|---|---|---|
| `api-gateway` | Edge / cross-cutting | Routing, authN, CORS, edge resilience | all services (via Eureka) |
| `auth-service` | Identity | Users, credentials, token issuance | — |
| `product-service` | Catalog | Product data + write authorization | — |
| `order-service` | Ordering | Orders, product lookup, event publish | product-service, RabbitMQ |
| `notification-service` | Notifications | Reacting to order events | RabbitMQ |
| `discovery-server` | Platform | Service registry | all (as clients) |
| `config-server` | Platform | Configuration | all (as clients) |

**Design rule (Newman):** each service owns its data and its bounded context; no service
reaches into another's datastore. Communication is over the network via well-defined
contracts (REST here, events over AMQP).

## Synchronous request flow — "place an order"

```
Browser ──POST /api/orders {productId:p1, qty:2}, Bearer JWT──► api-gateway
  gateway: verify JWT → add X-Auth-User, X-Auth-Roles → route lb://order-service
    order-service: GET http://product-service/products/p1   (client-side LB via Eureka)
       └─ wrapped in Resilience4j @CircuitBreaker + @Retry (fallback on failure)
    order-service: save order (in-memory) → total = price*qty
    order-service: publish OrderCreated to RabbitMQ (order.exchange / order.created)  ── async ──►
  gateway: return 200 with order body
                                                       ┌── notification-service consumes event
                                                       └── stores notification (eventual)
```

The synchronous path (browser → gateway → order → product) is what the user waits on.
Notification is **asynchronous** — decoupled via the broker so a slow/absent
notification-service never blocks order creation (temporal decoupling; Hohpe & Woolf,
*Enterprise Integration Patterns*).

## Trust boundaries

- **Public edge:** only the gateway is exposed. It is the single place that *verifies* the
  JWT. Internal services trust the `X-Auth-User`/`X-Auth-Roles` headers the gateway sets.
- **Internal network:** in production this is a private network / service mesh (mTLS). In
  this demo services run on localhost. Never expose internal service ports publicly.

## Deployment view (production target, not the demo)

```
        Internet
           │
      [ Load Balancer / Ingress ]
           │
      [ API Gateway pods  x N ]  ── stateless, horizontally scaled
           │
   ┌───────┼───────────────┬───────────────┐
   ▼       ▼               ▼               ▼
 auth    product         order          notification
 xN      xM              xK             xJ            ← each scales independently (see SCALING.md)
   │       │               │               │
   └── each service → its own database ──┘   RabbitMQ cluster, Zipkin/OTel collector
```

In Kubernetes: one Deployment + Service per microservice, an HorizontalPodAutoscaler per
Deployment, a shared Ingress/Gateway, and RabbitMQ + a tracing collector as platform
components. Eureka is often replaced by Kubernetes-native DNS/Service discovery, and
config-server by ConfigMaps/Secrets — the *patterns* are identical.
