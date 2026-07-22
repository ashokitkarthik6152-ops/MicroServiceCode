# Top-1% System Design — Questions & Model Answers

Curated senior/staff-level questions with crisp model answers. Grouped by theme. Use as a
class quiz or interview prep. Concepts link back to the deep-dive docs.

---

## A. Microservices fundamentals

**Q1. When should you *not* use microservices?**
Small teams/products, unclear domain boundaries, low scale, or when the operational
maturity (CI/CD, observability, on-call) isn't there. Newman: start with a monolith
(often a *modular monolith*) and extract services when you have a concrete reason
(independent scaling, team autonomy, differing tech needs). Premature decomposition yields a
*distributed monolith* — all the cost, none of the benefit.

**Q2. How do you decide service boundaries?**
By **bounded context** (DDD): align services with business capabilities that change
together and are owned by one team. High cohesion inside, loose coupling across. A good test:
a typical feature touches one service. Data ownership must not straddle boundaries.

**Q3. What is a distributed monolith and how do you avoid it?**
Services that must be deployed together because they're tightly coupled (shared DB, chatty
sync calls, lock-step releases). Avoid via database-per-service, async/event coupling,
backward-compatible contracts, and independent pipelines.

## B. Communication & data

**Q4. Sync vs async — how do you choose?**
Sync (REST/gRPC) when the caller needs an immediate answer and the flow is simple; async
(messaging/events) to decouple availability, absorb spikes, and enable choreography. Rule of
thumb: **queries** are often sync; **state-changing workflows** across services are better
async + saga.

**Q5. How do you keep data consistent across services without distributed transactions?**
Use **sagas** (local transactions + compensations) for consistency, the **transactional
outbox** for reliable event publishing, and **idempotent** consumers for at-least-once
delivery. Accept **eventual consistency** across services; keep strong consistency inside an
aggregate.

**Q6. Orchestration or choreography for an order/payment/shipping flow?**
Choreography for few, reactive steps and max autonomy; orchestration for many steps needing
central visibility, auditing, and compensation control. Many teams orchestrate complex
sub-flows (Temporal/Camunda) and choreograph across domains. (See the dedicated doc.)

**Q7. How do you guarantee exactly-once processing?**
You generally can't guarantee exactly-once *delivery*; you achieve exactly-once *effect* via
at-least-once delivery + **idempotency** (idempotency keys, dedup tables, upserts) and, for
streams, transactional/consumer-offset semantics (e.g. Kafka).

## C. Resilience

**Q8. Why is a slow dependency more dangerous than a failed one?**
A failure returns fast; a slow one holds threads/connections open, exhausting pools and
**cascading** back-pressure through callers until the whole system stalls (Nygard). Fix with
**timeouts**, **bulkheads**, and **circuit breakers**.

**Q9. Explain the circuit breaker states and thresholds.**
CLOSED (calls pass, failures counted) → OPEN (fail fast/fallback after failure-rate ≥
threshold over a sliding window) → HALF-OPEN (limited trial calls after a wait) → CLOSED on
success or back to OPEN on failure. Tune window size, failure-rate %, and open-state wait to
your traffic. (This repo: 5-call window, 50%, 10s open.)

**Q10. How do you retry safely?**
Only idempotent operations, bounded attempts, exponential backoff **with jitter**, and put
retry *outside* the circuit breaker so an open breaker isn't retried. Beware retry storms /
thundering herds; add a retry budget.

**Q11. What is a bulkhead and why do you need it alongside a circuit breaker?**
Bulkheads isolate resource pools per dependency so a single sick dependency can't consume
all threads/connections. The breaker stops calling a failing dependency; the bulkhead limits
the blast radius *while* it's failing. They're complementary.

## D. Scale & performance

**Q12. How do you scale a read-heavy service (e.g. product catalog)?**
Stateless replicas behind a LB + autoscaling; **cache** (CDN/edge + Redis) with a sound
invalidation strategy; **read replicas** of the DB; consider **CQRS** materialized read
views. Watch cache stampede (use request coalescing / TTL jitter).

**Q13. How do you scale writes?**
Partition/shard by a key that spreads load and avoids hot spots; async write pipelines
(queue + workers) to absorb bursts; idempotent writes; consider event sourcing/CQRS. Use
consistent hashing to minimize resharding.

**Q14. Estimate capacity for 100k RPS.**
Little's Law: `concurrency = RPS × latency`. If p99 = 50ms, concurrency ≈ 5,000 in-flight.
Instances = ceil(RPS ÷ per-instance-RPS) × safety headroom (target ~60–70% CPU). Add LB,
autoscaling, and a cache to cut origin RPS. Always compute the data tier separately — it's
usually the bottleneck.

**Q15. How would you design an API rate limiter?**
Token bucket or sliding-window-log/counter, keyed per API key/user, backed by Redis for a
distributed limit (atomic Lua script). Enforce at the gateway; return 429 + `Retry-After`.
Trade accuracy (sliding log) vs memory (fixed window). Handle clock skew and bursts.

## E. Consistency & theory

**Q16. State CAP and its practical meaning.**
Under a partition, choose Consistency or Availability. Practically, cross-service
microservices favor **AP + eventual consistency**; a payment ledger favors **CP**. Use
**PACELC** to also reason about the latency/consistency trade-off when there's *no*
partition.

**Q17. Strong vs eventual consistency — give an example of each in one product.**
Bank *balance* within the accounts service → strong (single aggregate, ACID). *Order
status* reflected in the notification/search views → eventual (updated via events). Pick per
use case, not globally.

**Q18. How does distributed tracing actually correlate a request across services?**
A trace context (trace-id + span-id, e.g. W3C `traceparent`) is created at the edge and
**propagated** in headers to each downstream call; each service records spans with the same
trace-id to a collector (Zipkin/Jaeger), which reconstructs the tree. Logs include the
trace-id for correlation.

## F. Security

**Q19. HS256 vs RS256 for JWTs in a microservice fleet — which and why?**
RS256: the auth server signs with a private key; every service verifies with the public key
(JWKS), so no service holds a signing secret and key rotation is centralized. HS256's shared
secret is simpler but riskier at scale (any verifier could also mint tokens).

**Q20. Where do you validate auth — gateway or each service?**
Validate the token (authN) at the **gateway** (single choke point, fail fast), and enforce
fine-grained **authZ** in the services that own the resource (they know their rules). Never
trust client-supplied identity; internal calls use gateway-set headers on a private network
or mTLS/service tokens.

**Q21. How do you secure service-to-service traffic?**
mTLS (often via a service mesh) for identity + encryption, plus short-lived
client-credentials tokens for authZ. Zero-trust: authenticate every hop, least privilege
scopes, network policies.

## G. Delivery & operations

**Q22. How do you deploy a breaking API change with zero downtime?**
Expand/contract (a.k.a. parallel change): add the new field/endpoint (backward compatible),
migrate consumers, then remove the old — over several releases. Use versioning + consumer
contract tests. Combine with canary/blue-green and feature flags.

**Q23. Strangler Fig — what and when?**
Fowler's pattern for incrementally replacing a monolith: route slices of functionality to
new services behind a facade/gateway until the monolith is "strangled" away. Preferred over
risky big-bang rewrites.

**Q24. What do you monitor for a microservice, concretely?**
RED (Rate, Errors, Duration) per endpoint; USE (Utilization, Saturation, Errors) for
resources; SLOs with error budgets; circuit-breaker state, queue depth/consumer lag,
saturation of pools; end-to-end traces. Alert on symptoms (SLO burn), not just causes.

## H. Design-a-system prompts (practice, senior level)

**Q25.** Design a URL shortener (key generation, read scaling, cache, analytics).
**Q26.** Design a rate limiter as a shared service (algorithms, Redis, distribution).
**Q27.** Design a notification system (fan-out, prioritization, retries, DLQ, idempotency).
**Q28.** Design an e-commerce checkout (saga across cart/inventory/payment/shipping;
orchestration vs choreography; outbox; idempotent payments).
**Q29.** Design a distributed job/queue system (at-least-once, visibility timeout, DLQ,
backpressure, exactly-once effects).
**Q30.** Design a feed/timeline (fan-out on write vs read, caching, hot users).

> For §H, structure the answer as: requirements & scale (functional + non-functional) →
> API → high-level design → data model & storage → scaling & caching → consistency & failure
> handling → bottlenecks & trade-offs. This is the framework in Alex Xu's *System Design
> Interview* and Gaurav Sen's talks.
