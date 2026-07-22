# Case Studies — HLD + LLD, one app per domain

Four end-to-end designs, each applying the 6-step method
([`../theory/05-design-blueprint-method.md`](../theory/05-design-blueprint-method.md)) with a
**High-Level Design** (components, data flow, storage, scaling) *and* a **Low-Level Design**
(APIs, data model/schema, class sketch, sequence diagram).

| # | Domain | App | What makes it hard |
|---|---|---|---|
| 1 | Chat / messaging | [**WhatsApp**](01-chat-whatsapp.md) | millions of stateful connections, real-time delivery, ordering, offline delivery |
| 2 | E‑commerce | [**Amazon / Flipkart**](02-ecommerce-amazon.md) | 100:1 read:write, inventory correctness, checkout Saga, sale spikes |
| 3 | Video streaming | [**YouTube / Netflix**](03-video-streaming-netflix.md) | upload + parallel transcoding, global CDN playback, huge egress |
| 4 | Travel / mobility | [**Uber / Ola**](04-travel-uber.md) | real-time location ingest, geospatial matching, trip/payment consistency |

## How to use these
1. Read the requirements & scale sections and try to sketch the HLD **yourself** before reading
   ours (that's the interview skill).
2. Compare against the provided HLD, then study the LLD (schema + APIs + sequence).
3. Reproduce the architecture diagram from memory in < 5 minutes (whiteboard practice).
4. Run a **mock** using [`../INTERVIEW_PREP.md`](../INTERVIEW_PREP.md) as the rubric.

## Each case study covers
- **Requirements & scope** (functional + NFRs + out-of-scope)
- **Scale estimation** (QPS, storage, bandwidth — the math that justifies the architecture)
- **HLD** (component diagram + data flow + storage choices)
- **LLD** (APIs, data model, class sketch, sequence diagram, key decisions)
- **Bottlenecks, trade-offs, failure modes**
- **Concepts → syllabus module map** + tie-in to this repo's running microservices demo

## Extra practice (Module 12 problems — design these yourself)
- **Bitly** (URL shortener) — hashing/encoding, redirect scale, analytics.
- **BookMyShow** (ticketing) — seat locking, concurrency, no double-booking.
- **Twitter** (news feed) — fan-out on write vs read, the celebrity problem.
