# Case Study 2 — E‑commerce: **Amazon / Flipkart**

Domain: **online retail**. We design an Amazon/Flipkart-like system with a full **HLD** and
**LLD**, applying the 6-step method.

---

## 1. Requirements & scope

### Functional
- **Browse & search** the catalog; product detail pages.
- **Cart** and **checkout**.
- **Inventory** management (don't oversell).
- **Order** placement, order history, order status.
- **Payments** (via external gateway).
- **Notifications** (order confirmed, shipped).
- Reviews/ratings, recommendations (mention).

### Non-functional
- **Very read-heavy** (browse/search ≫ purchases): ~**100:1** read:write.
- High availability for browsing (a cart hiccup is worse than a stale product page).
- **Strong consistency for inventory & payments** (correctness); eventual OK for reviews/
  recommendations.
- Low-latency search & product pages; big traffic spikes (sales/festivals).

### Out of scope
Seller onboarding portal, logistics routing, ads — mention as extensions.

---

## 2. Scale estimation
- ~**100M DAU**, ~30 page views/user/day → **3B views/day** → **~35K read QPS avg**, peak
  ~200K+ (sale events much higher).
- Orders: ~10M/day → **~120 write QPS avg**, peak thousands/sec during sales.
- Catalog: 100M+ products → search index + document store + heavy caching + CDN for images.
- Read:write ≈ 100:1 → **cache + read replicas + CDN + search engine** dominate the design.

---

## 3. HLD (High-Level Design)

```
 Client (web/mobile)
   │ HTTPS
   ▼
 CDN (images, static, some product pages) ─────────────┐
   │                                                    │
   ▼                                                    │
 API Gateway  (authN/Z, rate limit, routing)            │
   │                                                     │
   ├───────────┬───────────┬──────────┬─────────────┬───┘
   ▼           ▼           ▼          ▼             ▼
 Catalog     Search      Cart       Order         User/Auth
 service     service     service    service       service
   │           │           │          │
   ▼           ▼           ▼          ▼
 Product DB  Elastic-   Redis/      Order DB (RDBMS, sharded)
 (document/  search     Dynamo       │  publishes events
  RDBMS)     index      (cart)       ▼
   │                            ┌─────────────┐
   │ images                     │ Kafka bus    │──► Inventory service ──► Inventory DB (RDBMS)
   ▼                            └─────────────┘──► Payment service ──► Payment gateway (ext.)
 Object store (S3) ── CDN                     └──► Notification service ──► email/SMS/push
```

### Read path (browse/search) — optimized for scale
1. Product images/static served from **CDN**.
2. Product detail: **Catalog service** with a **Redis cache** in front of the product store
   (cache-aside); cache hot products.
3. Search/filter: **Search service** backed by **Elasticsearch** (inverted index, facets), fed
   asynchronously from the catalog via events.

### Write path (checkout) — optimized for correctness
1. **Cart service** (Redis/Dynamo) holds the cart (fast, ephemeral, per-user).
2. **Checkout** → **Order service** creates an order in **PENDING**; must **reserve inventory**
   and **capture payment** — a cross-service transaction → use a **Saga**
   (see [`../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md`](../../concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md)).
3. On success → order **CONFIRMED**, event published → **Notification** + fulfillment.
4. On failure (payment declined / out of stock) → **compensating actions** release the reserved
   inventory and cancel the order.

### Storage choices (polyglot)
| Data | Store | Why |
|---|---|---|
| Product catalog | Document DB / RDBMS + Redis cache | rich attributes, read-heavy, cache hot items |
| Search | Elasticsearch | full-text + facets + ranking |
| Cart | Redis / DynamoDB | fast, ephemeral, per-user key |
| Orders | RDBMS (sharded by user) | transactions, history queries |
| Inventory | RDBMS (strong consistency) | must not oversell |
| Images | Object storage + CDN | large blobs, edge delivery |
| Events | Kafka | decouple order→inventory→payment→notify |

---

## 4. LLD (Low-Level Design)

### 4.1 Core APIs
```
GET  /v1/products?q=&category=&page=&size=          → search (Elasticsearch)
GET  /v1/products/{id}                               → detail (cache-aside)
POST /v1/cart/items      {productId, qty}            → add to cart (idempotent by productId)
GET  /v1/cart
POST /v1/orders          {cartId, addressId, paymentMethod}
     Header: Idempotency-Key: <uuid>                 → place order (Saga)
GET  /v1/orders/{id}                                 → status
```

### 4.2 Data model (relational core)
```
product(id PK, title, description, brand, category_id, price, attributes JSON, image_urls[])
inventory(product_id PK, available_qty, reserved_qty, version)      -- optimistic locking
cart(user_id PK, items JSON:[{product_id, qty, price_snapshot}], updated_at)   -- Redis
order(id PK, user_id, status, total_amount, address_id, created_at)  -- shard by user_id
order_item(order_id, product_id, qty, unit_price)                    -- PK(order_id, product_id)
payment(id PK, order_id, status, amount, gateway_ref, idempotency_key UNIQUE)
```
Indexes: `order(user_id, created_at DESC)` for history (keyset paginate); `product(category_id)`;
search lives in Elasticsearch, not SQL.

### 4.3 Inventory: preventing oversell (the crux)
Two safe options:
- **Optimistic locking:** `UPDATE inventory SET available=available-:q, reserved=reserved+:q,
  version=version+1 WHERE product_id=:id AND available>=:q AND version=:v` → 0 rows updated ⇒
  retry/fail. Great for low contention.
- **Atomic conditional decrement** (Redis/DB) for hot items; queue-based serialization for
  flash-sale items to avoid stampede on a single row (hot-key problem).

Reserve at checkout (with a TTL); confirm on payment success; **release on timeout/failure**.

### 4.4 Checkout Saga (orchestrated)
```
OrderService.placeOrder(cmd):
  order = create(PENDING)                         # idempotent by Idempotency-Key
  saga:
    1. InventoryService.reserve(items)   ── fail ─► order=FAILED (no comp needed)
    2. PaymentService.capture(amount)    ── fail ─► compensate: Inventory.release(items); order=FAILED
    3. order = CONFIRMED
       publish OrderConfirmed  ──► Notification, Fulfillment
```
Each step is **idempotent**; the orchestrator persists saga state so it can resume after a
crash. (Choreography via Kafka events is an alternative — trade-offs in the concepts doc.)

### 4.5 Sequence — place order
```
Client ─POST /orders (Idempotency-Key)─► Gateway ─► OrderService
OrderService ─create PENDING─► OrderDB
OrderService ─reserve─► InventoryService ─(optimistic update)─► InventoryDB  (ok)
OrderService ─capture─► PaymentService ─► Payment Gateway  (ok)
OrderService ─CONFIRMED─► OrderDB
OrderService ─OrderConfirmed event─► Kafka ─► Notification + Fulfillment
Client ◄─ 201 {orderId, status:CONFIRMED}
```

### 4.6 Key LLD decisions
- **Idempotency-Key** on `POST /orders` and `payment` → safe retries (double-submit / network
  retries never double-charge or double-order).
- **Price snapshot** stored in the cart/order so later price changes don't alter placed orders.
- **Read model / CQRS** for the product page & order history (precomputed, cached) to serve the
  100:1 read load.
- **Search index** updated asynchronously from catalog changes (eventual consistency is fine
  for search).

---

## 5. Bottlenecks, trade-offs, failure modes
- **Read scale:** dominated by browse/search → **CDN + Redis cache + read replicas + Elastic**;
  the write path is comparatively tiny.
- **Inventory hot row (flash sale):** single product row becomes a hotspot → atomic/queued
  decrement, sharded counters, or a reservation queue.
- **Consistency split:** **strong** for inventory/payment (money/stock), **eventual** for
  search, reviews, recommendations, and analytics.
- **Distributed transaction:** no 2PC across services → **Saga + compensations + idempotency**.
- **Spikes (festival sales):** autoscale stateless services, pre-warm caches, load-shed
  non-critical features, queue writes.

---

## 6. Concepts exercised (map to modules)
API gateway, CDN, reverse proxy (M2) · REST + idempotency (M3) · microservices & EDA (M4) ·
stateless services & scaling, LB (M5–M6) · polyglot persistence, sharding, replication, object
storage, search (M7) · caching, CQRS/read models, queues, query optimization (M8) · HA & Saga
resilience (M9) · authN/Z, payment security (M10).

**Reference implementation tie-in:** the repo *is* a mini e-commerce microservice set —
`product-service` (catalog + role-based authZ), `order-service` (creates orders, calls product
via resilient client, publishes `OrderCreated`), `notification-service` (consumes the event).
The Saga/compensation and inventory-reservation ideas extend that skeleton directly.
