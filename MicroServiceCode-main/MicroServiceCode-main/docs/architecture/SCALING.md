# Independent Scaling

The central promise of microservices (Newman, *Building Microservices* 2e, ch. 1) is
**independent deployability and independent scalability**: you scale the part that is hot,
not the whole monolith. This document explains how each service in this repo scales on its
own, and the general system-design principles behind it.

## Why independent scaling is possible here

1. **Each service is a separate process/artifact** (its own jar, own port, own pom).
2. **Services are stateless at the request level** — no in-process session affinity is
   required; identity travels in the JWT. Any instance can serve any request.
3. **Discovery + client-side load balancing** (Eureka + Spring Cloud LoadBalancer) means
   adding an instance just registers a new endpoint; callers spread load automatically.
4. **Async coupling via RabbitMQ** — producers don't call consumers directly, so you scale
   consumers by adding competing consumers on the same queue.

## Per-service scaling profile

| Service | Scaling trigger | How to scale | State concern |
|---|---|---|---|
| `api-gateway` | Ingress RPS, CPU | Add stateless replicas behind the LB | None (stateless) |
| `auth-service` | Login rate | Add replicas | Token signing key must be shared (all replicas use same secret / JWKS) |
| `product-service` | Read QPS (usually read-heavy) | Add replicas; add read replicas / cache for the DB | DB is the shared state |
| `order-service` | Order write rate | Add replicas | DB per service; use idempotency keys so retried orders aren't duplicated |
| `notification-service` | Queue depth / backlog | Add **competing consumers** on `order.notifications` | Consumers must be idempotent |
| `discovery-server` | Cluster size | Run 2–3 peer-replicated Eureka nodes | Registry is AP (eventually consistent) |
| `config-server` | Startup fan-out | Add replicas; cache config in clients | Config source (git/vault) is the backing store |

## The stateless rule (12-Factor "Processes")

> "Twelve-factor processes are stateless and share-nothing. Any data that needs to persist
> must be stored in a stateful backing service, typically a database."
> — *The Twelve-Factor App*, factor VI

Consequences for scaling:
- **Do** put state in databases, caches (Redis), and brokers — the "backing services".
- **Don't** keep user sessions, counters, or caches in a single instance's memory if
  correctness depends on them (this demo uses in-memory stores purely for teaching; a real
  deployment gives each service a database).
- Sticky sessions become unnecessary; a request can hit any replica.

## Horizontal vs vertical scaling

- **Vertical (scale up):** bigger CPU/RAM for one instance. Simple, but bounded by machine
  size and a single point of failure. Good first step for a stateful DB.
- **Horizontal (scale out):** more instances behind a load balancer. Near-linear for
  stateless services; the microservices default. Requires statelessness + LB + discovery.

## Scaling the data tier (the hard part)

Stateless app tiers scale trivially; **data is where scaling gets hard** (Kleppmann,
*Designing Data-Intensive Applications*, ch. 5–6):

- **Replication** (leader/follower): scale reads, improve availability. Read-your-writes
  and replication lag must be handled.
- **Partitioning / sharding**: scale writes and dataset size by splitting data across
  nodes by a partition key. Choose keys to avoid hot partitions.
- **Caching** (Redis, CDN): offload read-heavy services like `product-service`. Beware
  invalidation ("one of the two hard things").
- **CQRS**: separate read and write models so each scales/optimizes independently
  (see CORE_TOPICS.md §7).

## Autoscaling (Kubernetes example)

```
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata: { name: order-service }
spec:
  scaleTargetRef: { apiVersion: apps/v1, kind: Deployment, name: order-service }
  minReplicas: 2
  maxReplicas: 20
  metrics:
    - type: Resource
      resource: { name: cpu, target: { type: Utilization, averageUtilization: 70 } }
```

- **CPU/memory-based** HPA is the baseline.
- **Custom/queue-based** autoscaling (e.g. KEDA scaling `notification-service` on RabbitMQ
  queue depth) is better for async workers — scale on *backlog*, not CPU.
- **Request-based** (RPS per pod) suits the gateway.

## Scaling the message consumer (competing consumers)

RabbitMQ delivers each message to exactly one consumer on a queue. To scale
`notification-service`, run more instances all listening to `order.notifications`:

```
order.notifications ──► [consumer 1]
                    ├──► [consumer 2]   (RabbitMQ round-robins / prefetches)
                    └──► [consumer 3]
```

Requirements: **idempotent** consumers (a message may be redelivered) and a sensible
`prefetch` so one consumer doesn't hog the queue. This is the *Competing Consumers* pattern
(Hohpe & Woolf).

## Bottlenecks & anti-patterns to teach

- **Shared database** across services → you can't scale/deploy independently. Enforce
  database-per-service.
- **Chatty synchronous calls** (N+1 across services) → latency multiplies; prefer coarse
  APIs, caching, or async events.
- **Distributed monolith** → services deploy together because of tight coupling; you get
  the costs of distribution without the benefits (Newman's key warning).
- **Stateful edge** → sticky sessions block horizontal scaling; keep the gateway stateless.

## Load & capacity math (back-of-envelope for class)

- Throughput needed `= peak RPS`. Instances `≈ ceil(peak RPS / per-instance RPS) × safety`.
- Little's Law: `concurrency = arrival_rate × latency`. If p99 latency rises, either add
  instances or shed load (rate limit) — see FAULT_TOLERANCE.md.
- Always leave headroom (target ~60–70% CPU) so autoscaling has time to react.
