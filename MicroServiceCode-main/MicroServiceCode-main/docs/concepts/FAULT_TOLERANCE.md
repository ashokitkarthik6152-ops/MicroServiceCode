# Fault Tolerance & Resilience — In Depth

> Implemented here with **Resilience4j** in `order-service` (`ProductClient`:
> `@CircuitBreaker` + `@Retry` + `fallback`) and a `CircuitBreaker` route filter in
> `api-gateway`. Config lives in each `application.yml`.

The canonical text is Michael Nygard, *Release It!* (2e). His thesis: in a distributed
system **failure is normal**; design so that one failure doesn't cascade into an outage.

## Failure modes to design against

- **Latency, not just errors** — a slow dependency is worse than a failed one; it ties up
  threads/connections until the whole system stalls (Nygard's "the enemy is blocked
  threads").
- **Cascading failure** — one slow service backs up its callers, which back up *their*
  callers, until everything falls over.
- **Resource exhaustion** — connection pools, threads, memory drained by a stuck dependency.
- **Thundering herd / retry storms** — everyone retries at once and finishes off a
  recovering service.

## Stability patterns (Nygard) and how they map to code

### 1. Timeout
Never wait forever. Every network call needs a bounded timeout. In this repo the gateway
sets a Resilience4j `timelimiter` per route (`timeout-duration: 3s/4s`).
> "A timeout... is a simple mechanism allowing you to stop waiting for an answer once you
> think it will not come." — *Release It!*

### 2. Retry (with backoff + jitter)
Retry *transient* failures only, with a cap and exponential backoff + jitter to avoid
retry storms. Here: `resilience4j.retry.productService` (`max-attempts: 3`, `wait: 300ms`).
Retries must target **idempotent** operations (GET is safe; POST needs an idempotency key).

### 3. Circuit Breaker
Wraps a call; after a threshold of failures it "opens" and fails fast (or falls back)
instead of hammering a sick dependency, giving it time to recover. States:

```
        failures ≥ threshold
 CLOSED ───────────────────────► OPEN
   ▲                               │  wait-duration elapses
   │  success in half-open         ▼
   └──────────── HALF-OPEN ◄───────┘   (allows a few trial calls)
        failure in half-open → back to OPEN
```

This repo: `resilience4j.circuitbreaker.productService` (`sliding-window-size: 5`,
`failure-rate-threshold: 50%`, `wait-duration-in-open-state: 10s`,
`permitted-number-of-calls-in-half-open-state: 2`). Popularized by Fowler & the Netflix
Hystrix work; Resilience4j is the modern, lightweight successor.

### 4. Fallback / graceful degradation
When the call fails or the breaker is open, return a sensible default instead of an error.
Here `ProductClient.fallback` returns a placeholder product (`"UNKNOWN (fallback)"`, price 0)
so an order can still be recorded. **Demo it:** stop `product-service`, place an order → the
order succeeds in degraded mode instead of 500.

### 5. Bulkhead
Isolate resources so one failing dependency can't consume all threads/connections — like
watertight compartments in a ship. Resilience4j `Bulkhead` limits concurrent calls per
dependency; separate thread pools/connection pools per downstream is the classic form.

### 6. Rate limiting & load shedding
Cap the request rate to protect the system; shed excess load (429) rather than collapse.
Best applied at the gateway (`RequestRateLimiter`, needs Redis) and per dependency.

### 7. Fail fast & fail silent
Detect that a call *can't* succeed (open breaker, full bulkhead) and return immediately;
degrade non-essential features silently rather than failing the whole request.

### 8. Steady state & shed load
Purge logs/old data; cap queues (bounded, not unbounded) so backpressure is applied instead
of memory exhaustion.

## The order of composition matters
A robust client stacks them: `Retry( CircuitBreaker( TimeLimiter( Bulkhead( call ) ) ) )` —
i.e. bound each attempt with a timeout, isolate with a bulkhead, trip a breaker on repeated
failure, and only then retry. Resilience4j applies decorators in a defined order; put retry
*outside* the circuit breaker so an open breaker isn't retried needlessly.

## Idempotency (prerequisite for safe retries)
If a client retries, the server may receive a request twice. Make writes idempotent:
- Natural idempotency (PUT to a known id, GET, DELETE).
- **Idempotency keys**: client sends a unique key; server dedupes.
This pairs with the messaging **outbox** + **at-least-once** delivery (see CORE_TOPICS.md §4).

## Health checks & self-healing
- **Liveness** — is the process alive? (restart if not).
- **Readiness** — can it serve traffic? (pull from LB if not; e.g. broker/DB down).
Spring Boot Actuator exposes `/actuator/health`; Kubernetes probes drive restart/traffic.

## Observing resilience
- Resilience4j publishes circuit-breaker metrics/events (`/actuator/circuitbreakers`,
  `/actuator/circuitbreakerevents` — enabled in `order-service`).
- Distributed tracing (Zipkin here) shows *where* latency/errors occur across the call
  chain — essential for diagnosing cascades.

## Chaos engineering
Netflix's principle: deliberately inject failure (kill instances, add latency) in
controlled experiments to prove the system degrades gracefully. Tools: Chaos Monkey,
Gremlin, LitmusChaos. Classroom version: stop `product-service` and watch the fallback.

## Checklist for a resilient call (hand out in class)
- [ ] Bounded timeout on every network call
- [ ] Retry only idempotent ops, with backoff + jitter and a cap
- [ ] Circuit breaker with fail-fast + fallback
- [ ] Bulkhead / connection-pool isolation
- [ ] Rate limit / load shed at the edge
- [ ] Health checks (liveness + readiness)
- [ ] Metrics + tracing to see failures
- [ ] Test it (chaos / fault injection)
