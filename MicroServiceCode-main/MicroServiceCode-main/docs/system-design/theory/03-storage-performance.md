# Theory 03 — Storage, Databases & Performance (Modules 7–8)

Covers **Module 7 (Storage & Databases)** and **Module 8 (Performance Optimization)**.
Format per topic: **Theory → Practical → Interview Q&A**.

---

# Module 7 — Storage & Databases

## 7.1 Introduction to Storage Systems

### Theory
Storage choices are workload-driven: **read vs write ratio, consistency needs, query patterns,
data size, access latency, durability**. Families: **RDBMS** (Postgres/MySQL), **NoSQL**
(document, key-value, wide-column, graph), **blob/object** (S3), **file systems**, **caches**
(Redis), **search** (Elasticsearch), **time-series**, **data warehouses**.

## 7.2 CAP Theorem

### Theory
In a network **P**artition you must choose between **C**onsistency (every read sees the latest
write) and **A**vailability (every request gets a non-error response). No system is "CA" under
partitions. Practically it's a spectrum with **PACELC** (else, latency vs consistency).
- **CP** systems (e.g. HBase, ZooKeeper, many RDBMS in strong mode): refuse/writes block during
  partition to stay consistent.
- **AP** systems (e.g. Cassandra, DynamoDB, Riak): stay available, converge later (eventual
  consistency).

### Interview Q&A
- **Q: Is CAP "pick 2 of 3"?** Misleading. Partitions happen, so you really choose C vs A
  *during* a partition. PACELC adds: even without partitions, trade latency vs consistency.
- **Q: Give a CP vs AP example.** Bank balance/inventory → lean CP (correctness). Shopping cart,
  likes, feeds → AP (availability, converge later).

## 7.3 SQL vs NoSQL

### Theory
- **SQL:** relational, schema-on-write, **ACID**, joins, strong consistency, great for complex
  queries and transactions; scales up and via read replicas/sharding (harder).
- **NoSQL:** flexible schema, horizontal scale, high write throughput, **BASE**/eventual
  consistency; model data around access patterns (denormalize). Types:
  - **Document** (MongoDB): nested JSON, per-document.
  - **Key-value** (Redis, DynamoDB): fastest lookups.
  - **Wide-column** (Cassandra, HBase): huge write throughput, time-series/feeds.
  - **Graph** (Neo4j): relationship-heavy queries.

### Practical
For each case study, note the DB choice: chat messages → wide-column (Cassandra); product
catalog → document/search; user/orders → RDBMS; sessions/counters → Redis.

### Interview Q&A
- **Q: How do you choose SQL vs NoSQL?** By access pattern and consistency need. Strong
  transactions/complex queries → SQL. Massive scale/simple access patterns/flexible schema →
  NoSQL. Polyglot is common: use both for what each is good at.
- **Q: Can NoSQL do transactions?** Increasingly yes (single-document atomicity; some support
  multi-doc), but weaker/limited vs RDBMS ACID; design to avoid cross-entity transactions.

## 7.4 Sharding (Partitioning)

### Theory
Split data across nodes to scale writes/storage beyond one machine. Strategies:
- **Hash-based** (even spread, no range queries).
- **Range-based** (range queries easy, risk of hotspots).
- **Directory/lookup** (flexible, extra lookup).
- **Geo/entity-based**.
Challenges: **hot shards, resharding, cross-shard joins/transactions, choosing a good shard
key**. **Consistent hashing** minimizes movement when nodes change.

### Interview Q&A
- **Q: How do you pick a shard key?** High cardinality + even access distribution + aligned with
  the dominant query (so most queries hit one shard). Bad key → hotspots and scatter-gather.
- **Q: How do you handle cross-shard queries?** Avoid via denormalization, use scatter-gather +
  merge, or a search/index layer; keep transactions within a shard.

## 7.5 Replication

### Theory
Copy data to multiple nodes for **availability + read scaling + durability**.
- **Leader-follower (primary-replica):** writes to leader, reads from followers (async =
  possible stale reads / replication lag; sync = slower writes, stronger consistency).
- **Multi-leader / leader-less (quorum, Dynamo-style):** write/read to W/R nodes with `W+R>N`
  for strong-ish consistency; conflict resolution needed.
- Trade-offs: **replication lag, failover (leader election), split-brain**.

### Practical
Discuss adding a read replica to the (hypothetical) `product-service` DB and routing reads to
it; note the stale-read window and how to handle read-after-write for the author.

### Interview Q&A
- **Q: Sync vs async replication?** Sync = no data loss on failover but higher write latency &
  availability risk; async = fast writes but a lag window where a failover can lose recent
  writes. Semi-sync is a middle ground.

## 7.6 Polyglot Persistence

### Theory
Use the **right store per need** within one system: RDBMS for orders, Redis for
sessions/cache, Cassandra for messages/feeds, Elasticsearch for search, S3 for media, a graph
DB for relationships. Cost: operational complexity and data-sync concerns.

### Interview Q&A
- **Q: Downside of polyglot persistence?** More systems to operate, monitor, back up, and keep
  consistent; data duplicated across stores must be synced (usually via events).

## 7.7 Object Storage

### Theory
Store unstructured **blobs** (images, video, backups) as objects with metadata via HTTP APIs
(S3/GCS/Azure Blob). Virtually unlimited, cheap, durable (multi-AZ), but higher latency than
block storage and not for transactional/relational data. Pair with a **CDN** for delivery and
**signed URLs** for access control.

### Practical
In the video-streaming case study, raw uploads and transcoded segments live in object storage,
fronted by a CDN.

### Interview Q&A
- **Q: Store images in the DB or object storage?** Object storage + CDN; keep only the URL/
  metadata in the DB. Blobs in the DB bloat it and hurt performance/backup.

## 7.8 File Systems

### Theory
**Block storage** (attached disks/EBS: DB volumes), **file storage** (NFS/EFS: shared POSIX),
**distributed file systems** (HDFS, GFS) for big-data batch. Choose by access model
(POSIX vs API) and sharing needs.

### Interview Q&A
- **Q: Block vs file vs object storage?** Block = raw volumes for DBs/VMs (low latency); file =
  shared hierarchical mounts; object = HTTP blobs at web scale. Different APIs and use cases.

## 7.9 Big Data Fundamentals

### Theory
The **V's** (volume, velocity, variety). **Batch** (Hadoop/Spark, MapReduce) vs **stream**
(Kafka/Flink/Spark Streaming) processing. **Data lake** (raw) vs **warehouse** (structured,
OLAP). **ETL/ELT**. OLTP (transactions) vs OLAP (analytics) separation.

### Interview Q&A
- **Q: OLTP vs OLAP?** OLTP = many small transactional reads/writes (row stores, normalized);
  OLAP = large analytical scans/aggregations (column stores, denormalized). Keep analytics off
  the transactional DB (replicate/ETL to a warehouse).

## 7.10 Choosing the Right Storage Solution

### Theory
Decision checklist: access pattern (point vs range vs search), read/write ratio, consistency
requirement, scale (GB→PB), latency budget, transaction needs, and cost. Usually the answer is
**polyglot**: map each data type to the store that fits.

### Practical
Exercise: given (a) financial ledger, (b) product search, (c) chat history, (d) user sessions —
pick a store for each and justify. (Answers: RDBMS/ledger DB; Elasticsearch; Cassandra; Redis.)

---

# Module 8 — Performance Optimization

## 8.1 System Performance Metrics

### Theory
- **Latency** (per-request time; track **p50/p95/p99**, not just average — tails matter),
  **throughput** (RPS/QPS), **error rate**, **saturation/utilization**. Google's **RED**
  (Rate, Errors, Duration) and **USE** (Utilization, Saturation, Errors) method.
- Define **SLI/SLO/SLA** and measure before optimizing.

### Practical
Use Actuator + Zipkin on the demo to read per-endpoint latency; identify the slowest span.
Load-test the gateway (e.g. `hey`/`wrk`) and watch p95 climb as concurrency rises.

### Interview Q&A
- **Q: Why p99 not average latency?** Averages hide tail latency; a bad p99 means a meaningful
  fraction of users are slow. Fan-out requests are dominated by the slowest dependency (tail-at-
  scale).

## 8.2 Caching for Speed

### Theory
Store hot data closer/faster. Layers: **browser, CDN, API/reverse-proxy, application (Redis/
Memcached), DB query/buffer cache**. Patterns: **cache-aside (lazy)**, **read-through**,
**write-through**, **write-back**. Concerns: **eviction (LRU/LFU/TTL), invalidation, stampede/
thundering herd, hot keys, consistency**. "Cache invalidation is one of the two hard problems."

### Practical
Add a `ConcurrentHashMap`/Caffeine cache-aside layer to `product-service` reads; measure
latency and hit ratio before/after. Then discuss moving it to Redis for a multi-replica setup.

### Interview Q&A
- **Q: Cache-aside vs write-through?** Cache-aside: app loads on miss and writes DB directly
  (cache may be stale; simple). Write-through: writes go through cache to DB (fresh cache,
  slower writes). Choose by read/write pattern and staleness tolerance.
- **Q: How do you prevent a cache stampede?** Request coalescing/locking on miss, staggered/
  jittered TTLs, early recompute, or serving stale-while-revalidate.
- **Q: How do you keep cache and DB consistent?** TTLs, explicit invalidation on write,
  versioning, or event-driven invalidation; accept a small staleness window for most reads.

## 8.3 Messaging Queues

### Theory
Async buffers between producers and consumers → **decoupling, load-leveling (smoothing spikes),
retries, pub/sub fan-out**. Brokers: **RabbitMQ** (smart broker, routing, per-message ack),
**Kafka** (partitioned log, high throughput, replay, ordering per partition). Concerns:
**delivery semantics (at-least/at-most/exactly-once), ordering, idempotency, backpressure,
dead-letter queues, poison messages**.

### Practical / reference implementation
`order-service` → RabbitMQ → `notification-service` (see
[`../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md`](../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md)).
Stop the consumer, place orders, restart it, and watch the queue drain (load-leveling + durability).

### Interview Q&A
- **Q: RabbitMQ vs Kafka?** RabbitMQ = flexible routing, per-message ack, good for task queues/
  RPC. Kafka = durable partitioned log, huge throughput, replay, event streaming/sourcing.
- **Q: How do you get "exactly-once" effects?** True exactly-once delivery is hard; achieve
  **effectively-once** via at-least-once delivery + idempotent consumers (dedupe by key) +
  transactional outbox.

## 8.4 Concurrency

### Theory
Multiple tasks making progress (interleaved). Manage shared state with **locks, atomics,
immutability, thread pools, async/non-blocking I/O (reactive), actor model**. Hazards:
**race conditions, deadlocks, contention, starvation**. Prefer sharing-nothing and message
passing where possible.

### Practical
In `product-service`, an unguarded read-modify-write on a counter races under load; fix with an
`AtomicInteger`/`ConcurrentHashMap`. Discuss optimistic (version) vs pessimistic locking for the
order flow.

### Interview Q&A
- **Q: Optimistic vs pessimistic locking?** Optimistic (version/CAS) assumes rare conflicts,
  retries on clash — good for low contention. Pessimistic locks upfront — good for high
  contention but reduces concurrency and risks deadlock.

## 8.5 Parallelism

### Theory
Doing tasks *simultaneously* on multiple cores/machines (vs concurrency = dealing with many at
once). Techniques: **data parallelism, MapReduce/fork-join, scatter-gather** across services/
shards. Bounded by **Amdahl's law** (serial fraction) and coordination overhead.

### Interview Q&A
- **Q: Concurrency vs parallelism?** Concurrency = structure to handle many tasks (may be one
  core, interleaved). Parallelism = actually running simultaneously on multiple cores. You can
  have concurrency without parallelism and vice versa.

## 8.6 Query Optimization

### Theory
- **Indexing** (B-tree for range/equality, hash, composite, covering indexes) — the biggest
  lever; but indexes slow writes and use space.
- **Avoid N+1**, use joins/batching, **denormalize** for read-heavy paths, add **read replicas**.
- Read the **query plan** (`EXPLAIN`), watch for full scans, use **connection pooling**,
  **pagination** (keyset/seek over large `OFFSET`), and **materialized views/precomputation**.

### Practical
Take a slow query pattern (e.g. "orders for a user") and design the index; discuss keyset
pagination vs `OFFSET`. Map to CQRS: precompute a read model for hot views.

### Interview Q&A
- **Q: A query is slow — what do you check first?** `EXPLAIN` the plan → missing/unused index,
  full scan, bad join order, or too much data returned. Add the right index, reduce returned
  columns/rows, and consider a read replica or precomputed view.
- **Q: Why is `OFFSET` pagination slow at scale?** The DB still scans and discards all skipped
  rows. Use **keyset/seek pagination** (`WHERE id > lastId ORDER BY id LIMIT n`).

---

## Recap
You can now choose stores (SQL/NoSQL/object), scale them (shard/replicate), and speed the whole
system with caching, queues, concurrency, and query tuning. Next:
[`04-reliability-security.md`](04-reliability-security.md).
