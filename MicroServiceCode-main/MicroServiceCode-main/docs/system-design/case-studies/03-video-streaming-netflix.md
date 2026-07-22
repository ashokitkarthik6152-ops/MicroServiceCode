# Case Study 3 — Video Streaming: **YouTube / Netflix**

Domain: **video on demand**. We design a YouTube/Netflix-like system with **HLD** and **LLD**.
The defining challenges are **upload + transcoding** and **global, high-bandwidth playback**.

---

## 1. Requirements & scope

### Functional
- **Upload** video (YouTube: any user; Netflix: internal ingest).
- **Transcode** to multiple resolutions/bitrates and formats (adaptive streaming).
- **Stream/play** with adaptive bitrate (ABR); seek; resume.
- **Browse/search**, metadata, thumbnails, recommendations.
- **View counts / watch history / likes** (analytics).

### Non-functional
- **Extremely read/bandwidth-heavy** — playback dominates (petabytes/day egress).
- **Low startup latency & no buffering** globally → **CDN is the heart of the design**.
- High availability for playback; durability for masters.
- Uploads/transcoding are async and can take minutes — that's acceptable.

### Out of scope
Live streaming (mention as a variant), DRM internals, ad insertion.

---

## 2. Scale estimation
- ~**500M DAU**, ~5 videos/user/day, avg 10 min → huge **watch-time & egress**; playback QPS is
  segment requests: with ~4-second segments, one 10-min view ≈ 150 segment GETs → **billions of
  segment requests/day**, served almost entirely from **CDN edge** (origin sees a tiny fraction).
- Uploads (YouTube): ~500 hrs/min ingested → massive **transcoding compute** (fan-out jobs).
- Storage: masters + all renditions in **object storage**, PB-scale, tiered (hot/cold).
- Design consequence: **CDN + object storage + adaptive bitrate**; metadata is comparatively
  tiny.

---

## 3. HLD (High-Level Design)

### Upload & processing pipeline (write, async)
```
Uploader ─► API/Upload service ─► raw video ─► Object store (raw bucket)
                                     │ enqueue job
                                     ▼
                              Transcoding queue (Kafka/SQS)
                                     │  (fan-out: per rendition/segment)
                                     ▼
                           Transcoding workers (autoscaled, GPU/CPU)
                                     │  produce HLS/DASH segments + manifests
                                     ▼
                           Object store (processed bucket)  ──► push/pull to CDN
                                     │  on completion
                                     ▼
                           Metadata service ─► Metadata DB (title, renditions, status=READY)
                                     │  publish VideoReady event
                                     ▼
                           Search index update + thumbnail generation
```

### Playback pipeline (read, global, CDN-first)
```
Client player
   │ 1) GET video metadata + manifest
   ▼
 API Gateway ─► Metadata/Playback service ─► Metadata DB (+ cache)
   │            returns manifest URL + signed CDN base URL
   ▼
 CDN (edge PoP nearest user)  ◄── origin: Object store (processed segments)
   │ 2) player fetches segments (ABR: picks bitrate by bandwidth)
   ▼
 Segment bytes streamed to player;  view/heartbeat events ─► Analytics pipeline (Kafka → warehouse)
```

### Key components
- **Object storage** holds raw masters + every transcoded rendition/segment (durable, cheap,
  tiered).
- **CDN** serves segments from edge PoPs near users → this is what makes global playback fast
  and cheap on origin. **Signed URLs / tokens** gate access. (Netflix runs its own CDN, *Open
  Connect*, embedded in ISPs.)
- **Transcoding** is embarrassingly parallel: split video into chunks, fan-out jobs via a
  queue, autoscale workers, reassemble manifests. Idempotent, retryable jobs.
- **Adaptive Bitrate (ABR):** video is stored in multiple bitrates split into short segments
  (HLS/DASH); the **player** switches bitrate per network conditions using the manifest.
- **Metadata service:** small, read-heavy → cache + read replicas.
- **Analytics:** view/heartbeat events → Kafka → stream/batch processing → warehouse (OLAP) for
  counts, recommendations, QoE.

---

## 4. LLD (Low-Level Design)

### 4.1 Core APIs
```
POST /v1/videos                         → create video, return pre-signed upload URL
PUT  <pre-signed upload URL>            → client uploads bytes directly to object store
GET  /v1/videos/{id}                    → metadata (title, status, renditions)
GET  /v1/videos/{id}/manifest.m3u8      → ABR manifest (list of renditions/segments, signed)
GET  <cdn>/v/{id}/{rendition}/seg_{n}.ts→ segment (served by CDN, signed URL)
POST /v1/videos/{id}/view               → view/heartbeat event (async → analytics)
GET  /v1/search?q=&page=                → search (Elasticsearch)
```

### 4.2 Data model
```
video(id PK, uploader_id, title, description, duration, status[UPLOADED|PROCESSING|READY|FAILED],
      created_at)
rendition(video_id, resolution, bitrate, codec, manifest_path, segment_count)   -- PK(video_id,resolution)
video_stats(video_id PK, view_count, like_count)   -- counters, eventually consistent (Redis/wide-column)
watch_history(user_id, video_id, position_sec, updated_at)  -- PK(user_id, video_id)
transcode_job(id PK, video_id, chunk_no, state, worker_id, attempts)
```
- Masters/segments in **object storage** (keyed `v/{id}/{rendition}/seg_{n}.ts`), *not* in the
  DB — only paths/metadata in the DB.
- **View counts** are high-write, tolerate lag → sharded counters / Redis + periodic flush,
  **not** a synchronous `UPDATE ... SET count=count+1` on a hot row.

### 4.3 Transcoding worker (idempotent, parallel)
```
worker.consume(job):                       # job = {videoId, chunkNo, rendition}
  if job.state == DONE: return             # idempotent (at-least-once queue)
  input  = objectStore.get(raw, videoId, chunkNo)
  output = transcode(input, rendition)     # ffmpeg → segments for this chunk
  objectStore.put(processed, path(videoId, rendition, chunkNo), output)
  markDone(job)
  if allChunksDone(videoId, rendition): assembleManifest(videoId, rendition)
  if allRenditionsDone(videoId): metadata.setStatus(videoId, READY); publish VideoReady
```
Autoscale workers on **queue depth**; retries with backoff; poison jobs → DLQ.

### 4.4 Sequence — upload → ready → play
```
Uploader ─POST /videos─► UploadSvc ─► (pre-signed URL) ─► Uploader PUTs bytes ─► ObjectStore(raw)
UploadSvc ─enqueue chunks─► Queue ─► Workers ─transcode─► ObjectStore(processed)
Workers ─(all done)─► Metadata: status=READY; publish VideoReady ─► Search/Thumbnails
── later ──
Player ─GET /videos/{id}/manifest─► PlaybackSvc ─► (signed CDN manifest URL)
Player ─GET segments─► CDN edge (hit) ── miss ──► Origin(ObjectStore) ─► fills edge
Player ─POST /view (heartbeats)─► Analytics (Kafka → warehouse)
```

### 4.5 Key LLD decisions
- **Direct-to-object-store upload** via pre-signed URLs (bytes don't traverse app servers).
- **Chunked, parallel, idempotent transcoding** → fast, retry-safe, autoscaled.
- **ABR with short segments** → smooth playback, seek, and bandwidth adaptation on the client.
- **Signed URLs / token auth** on CDN content for access control (subscriptions/private videos).
- **Counters & history are eventually consistent** (async analytics), never on the hot playback
  path.

---

## 5. Bottlenecks, trade-offs, failure modes
- **Bandwidth/egress is the dominant cost & bottleneck** → CDN offload, high edge cache-hit
  ratio, regional PoPs (Netflix Open Connect inside ISPs).
- **Transcoding compute spikes** → queue + autoscaled workers; prioritize popular content.
- **Thundering herd on a new viral video** → CDN cache fill / pre-warm popular content to edges.
- **Consistency:** metadata/manifests must be correct before READY; view counts/recommendations
  are eventual.
- **Availability:** playback path (CDN + object store + metadata cache) is heavily redundant;
  upload/transcoding can lag without hurting viewers.
- **Cold vs hot storage:** rarely-watched renditions tiered to cheaper cold storage.

---

## 6. Concepts exercised (map to modules)
CDN, load balancing, API gateway (M2) · HTTP streaming, adaptive bitrate, protocols (M3) ·
event-driven pipeline & microservices (M4) · stateless services & scaling (M5–M6) · object
storage, big-data analytics, polyglot persistence, tiered storage (M7) · queues, caching,
parallel transcoding, query optimization (M8) · HA & fault-tolerant retryable jobs (M9) ·
signed URLs, DRM, secure delivery (M10).

**Reference implementation tie-in:** the repo's async queue pattern (`order-service` → RabbitMQ
→ `notification-service`) is exactly the shape of the transcoding pipeline (produce job →
worker consumes → status event); the gateway + JWT map to the playback API + signed access.
