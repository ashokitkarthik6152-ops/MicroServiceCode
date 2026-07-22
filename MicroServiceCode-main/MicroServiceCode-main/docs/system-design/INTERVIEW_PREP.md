# System Design Interview Preparation & Mock Practice (Modules 13–14)

Covers **Module 13 (Interview Preparation)** and **Module 14 (Mock Interviews & Case
Practice)**. Pair this with the deep-dive Q&A in
[`../SYSTEM_DESIGN_QA.md`](../SYSTEM_DESIGN_QA.md) and the worked designs in
[`case-studies/`](case-studies/).

---

# Module 13 — Interview Preparation

## 13.1 What interviewers expect

They are scoring **how you think**, not a memorized answer:
- **Structured approach** — you drive a clear process (clarify → estimate → design → deep-dive).
- **Requirement gathering** — you ask smart clarifying questions before designing.
- **Trade-off reasoning** — every choice has a justified "why" and an acknowledged cost.
- **Breadth + depth** — cover the whole system, then go deep where asked.
- **Communication** — think out loud, diagram clearly, manage time.
- **Handling scale** — realistic estimates and mitigation for bottlenecks.

Red flags: jumping to a solution, silence, one-true-tech dogma, ignoring NFRs, hand-waving
scale, defensiveness when challenged.

## 13.2 How to approach a question — the 6-step framework

```
1. Clarify & scope        (~5 min)  functional + NFRs, in/out of scope
2. Estimate scale         (~5 min)  DAU, QPS (avg/peak), storage, bandwidth
3. APIs + data model      (~5 min)  core endpoints, entities, keys
4. High-level design      (~10 min) components + data flow diagram
5. Deep dive              (~10 min) 1–2 areas: DB choice, caching, sharding, bottleneck
6. Wrap up                (~5 min)  bottlenecks, trade-offs, failure modes, future work
```

This is the same method as [`theory/05-design-blueprint-method.md`](theory/05-design-blueprint-method.md);
rehearse until it's automatic.

## 13.3 Requirement gathering & clarification techniques

Ask about:
- **Scope:** which features are must-have? single vs multi-region? mobile/web?
- **Scale:** how many users (DAU/MAU)? read/write ratio? data size?
- **NFRs:** latency target? availability? consistency (strong vs eventual)? durability?
- **Constraints:** existing stack, budget, timeline?

State assumptions out loud and get agreement ("I'll assume 100M DAU, read-heavy 100:1, eventual
consistency for feeds — ok?").

## 13.4 Capacity estimation

Estimate **users → QPS (avg & peak) → storage/day & /year → bandwidth → cache memory**. Show
the arithmetic. Use round numbers and the latency/powers-of-two cheat sheet in
[`theory/05-design-blueprint-method.md`](theory/05-design-blueprint-method.md) §11.3. The goal
isn't precision — it's justifying *why* you need sharding/caching/CDN.

## 13.5 Defining APIs & data models

- **APIs:** a handful of core endpoints with method, path, key params, auth, and response.
  Note idempotency and pagination.
- **Data model:** entities, primary keys, **shard key**, important indexes, and which store
  (SQL/NoSQL/blob/search) — justified by access pattern.

## 13.6 High-level architecture diagrams

Draw left→right: **client → LB/API gateway → services → cache/queue → data stores**, with a
**CDN** for static/media and **async pipelines** for heavy work. Then trace the primary use
case's data flow through the diagram. Keep boxes labeled and arrows directional.

## 13.7 Identifying trade-offs & bottlenecks

Name the bottleneck and the mitigation: single-DB writes → shard; hot key/celebrity → hybrid
fan-out / replication; stale reads → read-after-write handling; fan-out latency → precompute/
CQRS; SPOF → redundancy. Always state the **cost** of your choice (e.g. "eventual consistency
buys availability but users may briefly see stale data").

## 13.8 Handling follow-up questions

Interviewers push to test depth: "what if it 10×'s?", "what if this DB dies?", "how do you keep
it consistent?", "how do you monitor it?". Stay calm, reason from principles, and adjust your
design out loud. It's fine to say "trade-off here — option A vs B; I'd pick A because…".

---

# Module 14 — Mock Interviews & Case Practice

## 14.1 Step-by-step solution framework
Use the 6 steps (§13.2) every time. Time-box each step and narrate. Practice on the four case
studies until the structure is muscle memory.

## 14.2 Common system design interview questions

| Category | Questions |
|---|---|
| Messaging/real-time | WhatsApp / Messenger, Slack, notification system |
| Feeds/social | Twitter/X timeline, Instagram, news feed, Facebook |
| E-commerce | Amazon/Flipkart, cart & checkout, payment system, inventory |
| Streaming | YouTube/Netflix, live streaming, Spotify |
| Location/mobility | Uber/Ola, food delivery (Swiggy/DoorDash), Google Maps |
| Infra/utility | URL shortener (Bitly), rate limiter, pastebin, web crawler, key-value store, distributed cache, TinyURL, BookMyShow ticketing, search autocomplete, distributed logging, ID generator |

Fully worked here: **WhatsApp, Amazon, Netflix/YouTube, Uber** in
[`case-studies/`](case-studies/). Practice set: **Bitly, BookMyShow, Twitter feed**.

## 14.3 LLD vs HLD in interviews

- **HLD round** (common for senior/system roles): components, data flow, scale, storage, trade-
  offs. Deliverable = architecture diagram + justified tech choices.
- **LLD / OOD round**: design classes/interfaces, DB schema, API contracts, sequence diagrams,
  apply SOLID + design patterns, handle concurrency/edge cases. Deliverable = class diagram +
  schema + method signatures.

Each case study includes **both** an HLD section and an LLD section so you can practice either.

## 14.4 Whiteboard & diagramming practice

- Start with the client on the left, data stores on the right.
- Use consistent shapes: rectangle = service, cylinder = DB, queue = pipe, cloud = external/CDN.
- Label arrows with protocol/data ("REST", "OrderCreated event", "WebSocket").
- Keep it legible; erase and redraw rather than cramming. Practice reproducing each case-study
  diagram from memory in under 5 minutes.

## 14.5 Time management

Budget the 45 minutes per §13.2. Don't spend 20 minutes clarifying or rat-hole on one detail.
If you're behind, say "in the interest of time, I'll note X as a known extension and go deep on
the core flow."

## 14.6 Common mistakes

- Designing before clarifying requirements.
- Ignoring NFRs / not estimating scale (no justification for the architecture).
- Over-engineering (microservices/Kafka for a toy) or under-engineering (single DB at web scale).
- One-true-technology dogma; no trade-off discussion.
- Going silent; poor/unlabeled diagrams; bad time management.
- Forgetting failure modes, monitoring, and security.
- Not handling the hot-key/celebrity and cross-region cases when relevant.

## 14.7 Mock interview sessions (how to run them)

- **Pairs:** one interviewer, one candidate, 45 min, then swap. Interviewer uses §13.1 as a
  rubric and asks 2–3 follow-ups (§13.8).
- **Record** the session; review pacing and clarity (this repo's docs on testing/recording can
  help if demoing the reference app).
- **Feedback rubric:** requirements (0–5), estimation (0–5), HLD (0–5), deep-dive/trade-offs
  (0–5), communication (0–5).

## 14.8 Resume project → system-design mapping

Turn your projects into system-design talking points:

| Your project has… | Talk about… |
|---|---|
| A REST API + DB | API design, indexing, connection pooling, pagination |
| Login/users | AuthN/Z, JWT/sessions, password hashing, RBAC |
| A cache/Redis | cache-aside, TTL/eviction, invalidation, hit ratio |
| A queue/Kafka/Rabbit | async decoupling, load-leveling, idempotency, DLQ |
| Multiple services | service boundaries, gateway, discovery, resilience, tracing |
| High traffic | load balancing, horizontal scaling, autoscaling, CDN |
| Reporting/analytics | OLTP vs OLAP, ETL, read replicas |

This repo itself is a résumé-ready reference: gateway, JWT auth/authz, discovery, config,
Resilience4j fault tolerance, RabbitMQ messaging, and Zipkin tracing — map each to the concepts
above and you can speak to a real microservices system in the interview.

---

## Next
Apply the framework to the worked designs in [`case-studies/`](case-studies/), then self-test
with [`../SYSTEM_DESIGN_QA.md`](../SYSTEM_DESIGN_QA.md).
