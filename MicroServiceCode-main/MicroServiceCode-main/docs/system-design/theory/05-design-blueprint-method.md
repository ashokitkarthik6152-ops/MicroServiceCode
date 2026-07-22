# Theory 05 — The System Design Blueprint / Method (Module 11)

Covers **Module 11 (System Design Blueprint)** — the repeatable method you apply to *any*
design problem or interview. The four case studies apply this method end-to-end.

Format per step: **Theory → Practical → Interview Q&A**.

---

## The method at a glance

```
1. Understand the problem      → what are we building & for whom?
2. Define scope                → in / out; core use cases
3. Estimate scale              → users, QPS, storage, bandwidth (back-of-envelope)
4. Identify bottlenecks        → where does it hurt at this scale?
5. High-Level Design (HLD)     → components, data flow, APIs, data model
6. Technology decisions        → DB, cache, queue, protocol — justified
7. Infrastructure decisions    → deployment, scaling, HA/DR, cost, observability
```

Do them in order, but iterate: scale estimates change the HLD; bottlenecks change tech choices.

---

## 11.1 Understanding the Problem

### Theory
Restate the problem in one sentence and identify **who the users are** and **the core value**.
Distinguish **functional requirements** (features) from **NFRs** (scale, latency, availability,
consistency, durability, cost). Never start drawing boxes before you know what "done" means.

### Practical
For "design WhatsApp": users = individuals & groups; value = fast, reliable, private messaging.
Functional: 1:1 + group chat, delivery/read receipts, presence, media. NFR: low latency,
extremely high availability, ordered delivery, huge scale.

### Interview Q&A
- **Q: First thing you do when given a design question?** Clarify. Ask about scope, scale,
  users, must-have features, and the primary NFR. Don't assume — the interviewer is testing
  requirement gathering.

## 11.2 Defining Scope

### Theory
Pin down **in-scope vs out-of-scope** and the **1–3 core use cases** to design deeply. You
can't design everything in 45 minutes — negotiate scope with the interviewer. State
assumptions explicitly.

### Practical
WhatsApp scope for an interview: focus on **1:1 messaging + delivery** deeply; mention (but
don't fully design) media, groups, calls, encryption. Write "out of scope: payments, stories."

### Interview Q&A
- **Q: How do you handle a huge problem in limited time?** Scope aggressively: pick the core
  flow, design it well, then breadth-first mention extensions. Depth on one thing beats shallow
  everywhere.

## 11.3 Estimating Scale (back-of-the-envelope)

### Theory
Estimate **users (DAU/MAU), QPS (avg & peak), storage/day & /year, bandwidth, memory for
cache**. Handy numbers:
- Read/write ratio, peak ≈ 2–10× average.
- QPS ≈ `DAU × actions/day / 86,400`.
- Storage/year ≈ `writes/day × bytes/write × 365`.
- **Latency napkin numbers:** memory ns; SSD ~100 µs; same-DC round trip ~0.5 ms;
  disk seek ~1–10 ms; cross-continent RTT ~100+ ms.
- Powers of two: 2^10 ≈ 1K, 2^20 ≈ 1M, 2^30 ≈ 1B bytes.

### Practical (worked)
WhatsApp-ish: 500M DAU, 40 messages/user/day → 20B messages/day → **~230K writes/sec avg**,
peak ~1M/sec. At ~300 bytes/message → ~6 TB/day → ~2 PB/year (before replication) → drives
**sharded wide-column store + fan-out design**.

### Interview Q&A
- **Q: Why estimate at all?** Numbers justify architecture: they tell you whether a single DB
  suffices or you must shard, how many cache nodes, and where the bottleneck is. Show the math.
- **Q: How do you get peak from average QPS?** Multiply average by a peak factor (commonly
  2–10×) based on traffic patterns (daily peaks, events, time zones).

## 11.4 Identifying Bottlenecks

### Theory
At the estimated scale, find where it breaks: **single DB write throughput, hot keys/shards,
fan-out (celebrity problem), cross-region latency, cache capacity, single points of failure,
chatty sync calls**. Each bottleneck maps to a mitigation (shard, cache, queue, replicate,
denormalize, precompute).

### Practical
Feed HLD: "20B writes/day" → single primary can't handle it → shard by conversation/user.
"Timeline for a celebrity with 100M followers" → fan-out-on-write explodes → hybrid fan-out.

### Interview Q&A
- **Q: What's the "celebrity/hot key" problem?** A single entity (celebrity, viral tweet, hot
  product) concentrates load on one shard/cache key. Mitigate with a hybrid fan-out (pull for
  hot accounts), key replication, or dedicated caching.

## 11.5 High-Level Design

### Theory
Draw **components + data flow**: clients → LB/gateway → services → caches/queues → data stores;
CDN for static/media; async pipelines for heavy work. Then define **APIs** (endpoints, request/
response, auth) and the **data model** (entities, keys, indexes, shard key). This is the HLD;
the LLD zooms into one component's classes/schema/algorithms.

### Practical
Every case study in [`../case-studies/`](../case-studies/) provides both an HLD (boxes + flow)
and an LLD (schema + API + a sequence diagram).

### Interview Q&A
- **Q: What must every HLD include?** Client, entry (LB/gateway), core services, data stores
  (with choice justified), caching, async/messaging where relevant, and the request/data flow
  for the main use case. Then API + data model.
- **Q: HLD vs LLD deliverables?** HLD: architecture diagram, component responsibilities, data
  flow, storage & scaling. LLD: class/interface design, DB schema, API contracts, sequence
  diagrams, key algorithms, concurrency handling.

## 11.6 Technology Decisions

### Theory
Choose and **justify** each: **DB** (SQL vs NoSQL vs blob vs search — by access pattern &
consistency), **cache** (Redis/Memcached), **messaging** (Kafka vs RabbitMQ), **protocol**
(REST/gRPC/WebSocket), **search** (Elasticsearch). Prefer boring, proven tech; state trade-offs.
Map to Modules 3, 7, 8.

### Interview Q&A
- **Q: How do you justify a DB choice?** Tie it to the access pattern, consistency, and scale
  estimate — e.g. "messages are append-only, huge write volume, queried by conversation+time →
  wide-column (Cassandra); user profiles need transactions/joins → RDBMS."

## 11.7 Infrastructure Decisions

### Theory
**Deployment** (containers/K8s, regions/AZs), **scaling** (autoscaling, LB), **HA/DR**
(multi-AZ/region, RPO/RTO), **observability** (metrics/logs/traces, SLOs), **security**
(authN/Z, encryption, network), **cost**. Map to Modules 6, 9, 10.

### Interview Q&A
- **Q: How do you make a design multi-region?** Route users via GeoDNS/global LB to the nearest
  region, replicate data (async cross-region, with conflict handling), keep services stateless,
  and plan failover (RTO/RPO). Accept eventual consistency across regions.

---

## Applying the method — the case studies

| # | App | Domain | Doc |
|---|---|---|---|
| 1 | WhatsApp | Chat / messaging | [`../case-studies/01-chat-whatsapp.md`](../case-studies/01-chat-whatsapp.md) |
| 2 | Amazon / Flipkart | E‑commerce | [`../case-studies/02-ecommerce-amazon.md`](../case-studies/02-ecommerce-amazon.md) |
| 3 | YouTube / Netflix | Video streaming | [`../case-studies/03-video-streaming-netflix.md`](../case-studies/03-video-streaming-netflix.md) |
| 4 | Uber / Ola | Travel / mobility | [`../case-studies/04-travel-uber.md`](../case-studies/04-travel-uber.md) |

Additional Module-12 practice problems (design as exercises using this method): **Bitly (URL
shortener), BookMyShow (ticketing), Twitter (news feed)**.

Next: [`../INTERVIEW_PREP.md`](../INTERVIEW_PREP.md) — Modules 13–14.
