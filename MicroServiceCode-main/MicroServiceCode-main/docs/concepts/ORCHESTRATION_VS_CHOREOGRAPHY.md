# Orchestration vs Choreography (and the Saga pattern)

> This repo demonstrates **choreography**: `order-service` publishes an `OrderCreated`
> event to RabbitMQ and `notification-service` reacts, with no central coordinator.

When a business process spans multiple services (and thus multiple databases), you cannot
use a single ACID transaction. You coordinate the work as a **saga** — a sequence of local
transactions where each step publishes/triggers the next, and failures are handled with
**compensating transactions** (Richardson, *Microservices Patterns*, ch. 4; Garcia-Molina &
Salem's original 1987 saga paper). Sagas come in two coordination styles.

## Choreography — event-driven, no central brain

Each service listens for events and emits its own; the workflow *emerges* from these
reactions.

```
order-service ──OrderCreated──► (broker) ──► payment-service ──PaymentApproved──► (broker)
                                                     │                               │
                                                     ▼                               ▼
                                          inventory-service ──StockReserved──► shipping-service
```

**Pros**
- Loose coupling; services don't know about each other, only about events.
- No single coordinator to become a bottleneck or SPOF.
- Easy to add a new reaction (just subscribe) — good for extensibility.

**Cons**
- The end-to-end workflow is **implicit** — hard to see "the process" in any one place.
- Harder to reason about, debug, and monitor (need good tracing/correlation IDs).
- Cyclic dependencies between events can creep in.
- Compensation logic is scattered across services.

**Use when:** simple flows, few steps, high autonomy desired, steps are naturally reactive.

## Orchestration — a central coordinator

An orchestrator (a saga/workflow service) explicitly tells each participant what to do and
handles the sequencing and compensation.

```
                 ┌────────────────── Order Orchestrator ──────────────────┐
                 │ 1. reserve credit → 2. reserve stock → 3. ship          │
                 │ on failure at step N: run compensations N-1 … 1         │
                 └──────┬───────────────┬───────────────────┬─────────────┘
                        ▼               ▼                   ▼
                  payment-service  inventory-service   shipping-service
```

**Pros**
- The workflow is **explicit** and centralized — easy to understand, monitor, change.
- Centralized compensation/rollback logic and timeout handling.
- Participants stay simple (they just do what they're told).
- Avoids cyclic dependencies.

**Cons**
- The orchestrator can become a complex, business-logic-heavy component (risk of a "smart
  pipe / dumb services" anti-pattern if overdone).
- More coupling to the orchestrator; potential bottleneck/SPOF (mitigate with HA).

**Use when:** complex multi-step flows, many participants, strong need for visibility,
auditing, and centralized error handling.

## Saga mechanics (both styles)

- Each step = one **local ACID transaction** in one service's DB.
- On failure, run **compensating transactions** to semantically undo prior steps (e.g.
  "refund credit", "release stock"). There is no automatic rollback across services.
- Sagas provide **ACD**, not ACID — **no Isolation**. You must design for
  intermediate/partial states (e.g. use "pending" statuses, semantic locks).
- Delivery is typically **at-least-once**, so handlers must be **idempotent**.

## Reliable event publishing — the Transactional Outbox

A subtle but critical detail: you must update your DB *and* publish the event atomically.
Dual-writes (write DB, then publish) can fail between the two. The **Outbox pattern** writes
the event to an `outbox` table in the same local transaction, and a separate relay (polling
or CDC/Debezium) publishes it to the broker. (Richardson; Debezium docs.)

## Smart endpoints, dumb pipes

Fowler's guideline: put logic in the services ("smart endpoints") and keep the transport
("pipes") dumb — favor simple messaging/HTTP over logic-heavy middleware (the old ESB
anti-pattern). Orchestration is fine, but keep the orchestrator a *service*, not a magic bus.

## Choosing — quick guide

| Question | Lean choreography | Lean orchestration |
|---|---|---|
| Number of steps | few | many |
| Need central visibility/audit | no | yes |
| Team autonomy priority | high | medium |
| Complex compensation | no | yes |
| Risk of a coordinator SPOF acceptable | avoid it | acceptable (make HA) |

Real systems often **mix**: choreography between broad domains, orchestration within a
complex sub-flow. Tools: orchestration engines like **Camunda/Zeebe**, **Temporal**,
**AWS Step Functions**; choreography via **Kafka/RabbitMQ** event streams.

## In this repo
- `order-service` → `notification-service` is choreography (event + reactive consumer).
- To teach orchestration, add an `order-orchestrator` that calls payment/inventory/shipping
  in sequence and issues compensations on failure — a good student exercise.
