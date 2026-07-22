# Case Study 4 — Travel / Mobility: **Uber / Ola**

Domain: **on-demand ride-hailing**. We design an Uber/Ola-like system with **HLD** and **LLD**.
The defining challenges are **real-time location**, **geospatial matching** (rider ↔ nearby
drivers), and **trip lifecycle** at scale.

---

## 1. Requirements & scope

### Functional
- Riders **request a ride** (pickup + destination); see **nearby drivers** and ETA.
- **Match** rider to the best nearby available driver; driver **accepts/rejects**.
- **Live location tracking** of the driver during the trip.
- **Trip lifecycle:** requested → matched → en route → started → completed.
- **Fare calculation** (distance/time + surge) and **payment**.
- Ratings, trip history, notifications.

### Non-functional
- **Real-time, low latency** matching and location updates.
- **High write throughput** of driver location pings (every few seconds).
- **Geo-partitioned scale**; strong consistency for money/trip state, eventual for location.
- High availability; correctness of payment.

### Out of scope
Pooling/UberPool routing, food delivery, driver onboarding — mention as extensions.

---

## 2. Scale estimation
- Say **5M active drivers**, each pinging location every ~4s → **~1.25M location writes/sec** →
  a huge write stream → in-memory geospatial index + stream, **not** a relational table per ping.
- Ride requests: millions/day → thousands of matches/sec at peak.
- Location data is ephemeral/hot (only "current" matters) → **Redis/geo index**, TTL; trips are
  durable → RDBMS.
- Design consequence: **geospatial indexing (geohash/QuadTree/S2/H3)**, a **high-ingest
  location pipeline**, and a **matching service**.

---

## 3. HLD (High-Level Design)

```
 Rider app                              Driver app
   │  request ride                        │  location ping every ~4s + status
   ▼                                       ▼
 API Gateway (authN/Z, rate limit) ◄──────┘
   │
   ├──────────────┬─────────────────┬──────────────┬───────────────┐
   ▼              ▼                 ▼              ▼               ▼
 Trip service   Matching service  Location service  Pricing svc   Payment svc
   │              │  (geo query)     │ (ingest)        │             │
   ▼              ▼                  ▼                 ▼             ▼
 Trip DB       Geo index          Location store    Pricing rules  Payment gateway (ext.)
 (RDBMS,       (Redis GEO /       (Redis, TTL,      (surge from
  sharded by   QuadTree/S2)        current pos)      demand/supply)
  city/region)     ▲                    │
                   └──── driver locations feed ──────┘
   │ trip/state events
   ▼
 Kafka bus ──► Notification service (push/SMS)  ──► Analytics/ETA/ML  ──► Trip history
```

### Ride request → match flow
1. Driver apps continuously send location pings → **Location service** updates the driver's
   position in a **geospatial index** (Redis GEO / QuadTree / S2/H3 cells), keyed by region.
2. Rider requests a ride → **Matching service** queries the geo index for **available drivers
   within radius** of the pickup (kNN/geo-radius), ranks by ETA/distance/rating.
3. Matching offers the trip to the best driver(s) (sequential or broadcast with a short accept
   window). On **accept**, **Trip service** creates the trip (MATCHED) — a **transactional**,
   consistent state change; the driver is marked busy.
4. During the trip, driver location streams to the rider (via the connection/notification tier)
   for **live tracking**; state transitions are persisted.
5. On **complete**, **Pricing service** computes the fare (distance/time + surge); **Payment
   service** charges the rider; events → notifications + history + analytics.

### Storage & indexing choices
| Data | Store | Why |
|---|---|---|
| Live driver location | Redis GEO / in-memory geo index | 1M+ writes/s, ephemeral, geo queries |
| Trips | RDBMS, sharded by city/region | transactions, lifecycle, history |
| Riders/drivers | RDBMS | profiles, transactions |
| Surge/pricing | Redis + rules engine | fast, demand/supply per cell |
| Events | Kafka | decouple trip/pricing/payment/notify/analytics |
| Payments | Payment gateway + payment DB | correctness, idempotency |

**Geo-partitioning:** the world is divided into cells/regions; each region's drivers and
matching are handled by region-local shards → matching is a **local** query, and load is
geographically distributed.

---

## 4. LLD (Low-Level Design)

### 4.1 Core APIs
```
POST /v1/drivers/location   {driverId, lat, lng, ts}          → high-freq ping (fire-and-forget)
POST /v1/rides              {riderId, pickup{lat,lng}, dropoff}
     Header: Idempotency-Key                                   → request a ride
POST /v1/rides/{id}/accept  {driverId}                         → driver accepts (atomic claim)
POST /v1/rides/{id}/start | /complete
GET  /v1/rides/{id}                                            → status + live driver location
GET  /v1/drivers/nearby?lat=&lng=&radiusKm=                    → (internal) geo query
```

### 4.2 Data model
```
driver_location  (driver_id PK, geohash/cell, lat, lng, updated_at)   -- Redis GEO, TTL ~ a few sec
driver_status    (driver_id PK, state[OFFLINE|AVAILABLE|OFFERED|BUSY], current_trip_id)
trip(id PK, rider_id, driver_id, state, pickup, dropoff, requested_at, started_at, ended_at,
     fare, surge_multiplier)                                   -- RDBMS, shard by region/city
payment(id PK, trip_id, status, amount, idempotency_key UNIQUE)
```
- **Location** is a moving target → keep only the *current* position in a geo index (overwrite,
  TTL); historical breadcrumbs go to an append-only stream/warehouse for analytics, not the hot
  path.
- **Trip** is the durable source of truth for state and money.

### 4.3 Geospatial matching (the crux)
Index drivers by **geohash / S2 / H3 cell**. To find nearby drivers for a pickup:
```
cells = coverRadius(pickup, radiusKm)     # pickup cell + neighbors
candidates = geoIndex.query(cells, state=AVAILABLE)
ranked = rank(candidates, by = ETA(pickup) then rating)   # ETA via road-distance/ML, not straight-line
offer(ranked)                              # sequential offers or short-window broadcast
```
- Redis `GEOADD`/`GEOSEARCH` gives radius queries out of the box; QuadTree/S2/H3 scale better
  for custom partitioning and non-uniform density (dense city vs sparse rural).
- **Dispatch is a distributed matching problem** — avoid double-booking a driver via an
  **atomic claim** (see below).

### 4.4 Atomic driver assignment (no double-booking)
```
acceptRide(tripId, driverId):
  # atomic compare-and-set: only if trip still OFFERED and driver still AVAILABLE
  ok = CAS(trip.state: OFFERED→MATCHED, trip.driver=driverId)
       AND CAS(driver.state: OFFERED→BUSY)
  if !ok: reject (someone else got it / offer expired)   # concurrency-safe
  else: persist trip=MATCHED; notify rider; start live tracking
```
Use a lock/transaction or optimistic version on both the trip row and driver status; offers
have a **TTL** so a non-responding driver auto-releases and the next candidate is offered.

### 4.5 Sequence — request to matched
```
Driver apps ─location pings─► LocationSvc ─► GeoIndex (Redis GEO)
Rider ─POST /rides (Idempotency-Key)─► Gateway ─► TripSvc ─create REQUESTED─► TripDB
TripSvc ─find nearby─► MatchingSvc ─query cells─► GeoIndex → ranked drivers
MatchingSvc ─offer─► Driver1 (TTL window)
Driver1 ─POST /accept─► TripSvc ─atomic CAS─► TripDB (MATCHED), Driver1=BUSY
TripSvc ─TripMatched event─► Kafka ─► Notification (rider), live-tracking channel
```

### 4.6 Key LLD decisions
- **Location writes are fire-and-forget**, coalesced into an in-memory geo index — never a
  synchronous DB write per ping.
- **Idempotency-Key** on ride request & payment → safe retries.
- **Atomic claim + offer TTL** → no double-booked drivers; graceful re-offer.
- **Strong consistency** for trip state & payment; **eventual** for location, ETA, surge.
- **Surge** computed per geo cell from demand/supply, cached in Redis.

---

## 5. Bottlenecks, trade-offs, failure modes
- **Location ingest (1M+/s):** the top scaling challenge → in-memory geo index, batching, TTL,
  regional sharding; don't persist every ping to an RDBMS.
- **Hot regions (airport, concert, rush hour):** geo-partitioned matching localizes load; surge
  balances demand; autoscale regional shards.
- **Matching correctness under concurrency:** atomic assignment + TTL offers prevent double
  dispatch and stuck offers.
- **Consistency split:** money/trip state strong; location/ETA/surge eventual.
- **Failure modes:** driver goes offline mid-offer (TTL re-offer); payment failure
  (retry/idempotent, dunning); region outage (multi-AZ, failover).
- **ETA accuracy:** use road-network/ML ETA, not straight-line distance.

---

## 6. Concepts exercised (map to modules)
API gateway, load balancing (M2) · real-time protocols (WebSocket/push), REST + idempotency
(M3) · microservices & event-driven architecture (M4) · stateless services, geo-partitioned
scaling (M5–M6) · geospatial indexing, Redis, sharding, polyglot persistence, stream/analytics
(M7) · high-ingest pipelines, caching, concurrency & atomic operations (M8) · HA, fault
tolerance, offer-TTL resilience (M9) · authN/Z, payment security (M10).

**Reference implementation tie-in:** the repo's event bus (`order-service` → RabbitMQ →
`notification-service`) matches the trip-event → notification pipeline; the resilient
`ProductClient` (circuit breaker + retry + fallback) mirrors how Matching should call Location/
Pricing defensively; the gateway's JWT authN/Z maps to rider/driver auth.
