# API Gateway — In Depth

> Implemented in this repo by `api-gateway` (Spring Cloud Gateway). See its
> `application.yml` (routes) and `AuthenticationFilter`, `FallbackController`.

## What it is

An API gateway is a single server that is the entry point into the system from outside.
Richardson defines it as *"a service that's the single entry-point for API requests into an
application from outside… it handles requests either by routing them to the appropriate
service or by fanning out to multiple services"* (microservices.io, *API Gateway pattern*).

It is an application of the **Facade** pattern at the system boundary.

## Why you need one

Without a gateway, clients must know every service's address, implement auth against each,
and cope with the internal decomposition changing. Problems the gateway solves:

1. **Client coupling** — clients talk to one stable endpoint, not N services.
2. **Cross-cutting concerns in one place** — auth, TLS termination, CORS, rate limiting,
   logging, tracing headers.
3. **Protocol/shape translation** — external REST/HTTPS → internal REST/gRPC/AMQP.
4. **Chattiness** — one client call can be fanned out/aggregated server-side (lower latency
   over mobile networks).
5. **Security surface** — only the gateway is exposed; internal services stay private.

## Responsibilities (and where they live here)

| Responsibility | This repo |
|---|---|
| **Routing** | `spring.cloud.gateway.routes` map `/api/**` paths to `lb://<service>` |
| **Authentication** | `AuthenticationFilter` verifies the JWT signature/expiry |
| **Authorization propagation** | forwards `X-Auth-User` / `X-Auth-Roles` downstream |
| **CORS** | `globalcors` config for the browser SPA |
| **Edge resilience** | per-route `CircuitBreaker` filter → `forward:/fallback` |
| **Observability** | Micrometer tracing; adds/propagates trace context |
| Rate limiting *(extension)* | `RequestRateLimiter` filter (needs Redis) |
| TLS termination *(prod)* | usually at the LB/ingress in front of the gateway |

## Key patterns

### Gateway routing
Map an inbound predicate (path, header, method) to a downstream URI. Here `lb://product-service`
resolves through Eureka + client-side load balancing, so routing and discovery combine.

### API composition / aggregation
A gateway (or a dedicated composition service) can call several services and merge the
result — e.g. an "order details" endpoint that joins order + product + shipping. Trade-off:
composition adds coupling and a failure-fan-in point; keep it thin.

### Backends for Frontends (BFF)
Sam Newman popularized **BFF**: one gateway *per client type* (web BFF, mobile BFF, partner
BFF), each tailored to that client's needs, instead of one general-purpose gateway that
becomes a bottleneck/committee. Use when client needs diverge significantly.

```
 Web app   ──► Web BFF   ─┐
 Mobile    ──► Mobile BFF ─┼─► product / order / auth / ...
 Partner   ──► Partner BFF┘
```

## Cross-cutting concerns the gateway typically owns

- **AuthN/Z** — validate tokens once at the edge (this repo).
- **Rate limiting / throttling** — protect the system; per-API-key or per-user quotas.
- **Request/response transformation** — headers, versioning, payload reshaping.
- **Caching** — cache idempotent GETs at the edge.
- **Circuit breaking / retries / timeouts** — edge-level resilience (see FAULT_TOLERANCE.md).
- **Observability** — access logs, metrics, trace propagation (W3C `traceparent`).
- **Canary / traffic splitting** — route a % of traffic to a new version.

## Pitfalls (teach these)

- **God gateway / it becomes a monolith** — business logic creeps into the gateway. Keep it
  to routing + cross-cutting; business rules belong in services. (Newman warns against
  gateways that turn into an ESB.)
- **Single point of failure** — the gateway must be HA (multiple stateless replicas behind
  a LB) and resilient (timeouts/circuit breakers), or it takes the whole system down.
- **Latency hop** — every call gets an extra network hop; keep the gateway lightweight and
  co-located.
- **Deployment bottleneck** — if every team must change one shared gateway config, you lose
  autonomy. BFFs or declarative per-service route config mitigate this.

## Gateway vs Service Mesh vs Load Balancer

| | API Gateway | Service Mesh (e.g. Istio/Linkerd) | Load Balancer |
|---|---|---|---|
| Traffic | **North-South** (in/out of the system) | **East-West** (service-to-service) | L4/L7 spreading |
| Concerns | AuthN/Z, routing, aggregation, rate limit | mTLS, retries, traffic policy, observability between services | Distribute connections |
| Where | Edge | Sidecars next to every service | In front of a pool |

They are complementary: a gateway at the edge, a mesh inside, LBs underneath. In Kubernetes
the "Gateway API" is replacing Ingress for north-south traffic.

## Popular implementations
Spring Cloud Gateway (this repo), Kong, NGINX, Envoy, AWS API Gateway, Apigee, Zuul (legacy),
Traefik. Choose on: performance model (reactive/Netty here), ecosystem, managed vs self-hosted.

## In this repo — try it
- Every browser call goes to `:8080/api/**`; no service is called directly.
- Remove the `Authorization` header → gateway returns 401 before routing (authN at edge).
- Stop a downstream service → the `CircuitBreaker` route filter returns the `/fallback`
  body instead of a raw error (edge resilience).
