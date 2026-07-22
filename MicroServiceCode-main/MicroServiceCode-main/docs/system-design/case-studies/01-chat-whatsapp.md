# Case Study 1 — Chat / Messaging: **WhatsApp**

Domain: **real-time messaging**. We design a WhatsApp-like system end-to-end using the 6-step
method ([`../theory/05-design-blueprint-method.md`](../theory/05-design-blueprint-method.md)),
with both an **HLD** and an **LLD**.

---

## 1. Requirements & scope

### Functional
- 1:1 messaging and **group** messaging.
- **Delivery + read receipts** (sent ✓, delivered ✓✓, read ✓✓ blue).
- **Presence** (online / last-seen) and **typing** indicators.
- **Media** (images, video, docs) sharing.
- **Offline delivery**: messages stored and delivered when the recipient reconnects.
- Message ordering per conversation; end-to-end encryption (mention).

### Non-functional (NFR)
- **Low latency** (< ~200 ms delivery when both online).
- **Very high availability** (messaging must "always" work).
- **Durability** — never lose an accepted message.
- **Massive scale** and **eventual consistency** for presence/receipts is fine.

### Out of scope (for the interview)
Voice/video calls, payments, status/stories — mention as extensions.

---

## 2. Scale estimation (back-of-the-envelope)

- **500M DAU**, ~40 messages/user/day → **20B messages/day**.
- Avg write QPS ≈ `20B / 86,400 ≈ 230K msgs/sec`; **peak ~1M/sec**.
- Message size ~300 bytes text → **~6 TB/day**, **~2 PB/year** (before replication) → **must
  shard**; media goes to object storage separately.
- Connections: hundreds of millions of **concurrent long-lived WebSocket/TCP connections** →
  the connection tier is stateful and huge → many chat servers + a session registry.

These numbers force: **sharded wide-column message store**, a **stateful connection tier with a
pub/sub backplane**, and **async fan-out** for groups.

---

## 3. HLD (High-Level Design)

```
 Mobile / Web client
   │  (persistent WebSocket / TCP, TLS)
   ▼
 Load Balancer (L4, sticky by connection)
   │
   ▼
 ┌──────────────────────────┐        ┌─────────────────────┐
 │  Chat / Connection tier  │◄──────►│  Session registry    │  (userId → chatServerId)
 │  (stateful, holds live   │        │  Redis / ZooKeeper   │
 │   WebSocket connections)  │        └─────────────────────┘
 └───────┬──────────┬────────┘
         │          │ publish/subscribe (route to the server holding recipient's conn)
         │          ▼
         │   ┌──────────────────┐
         │   │  Pub/Sub backplane│  (Kafka / Redis pub-sub)
         │   └──────────────────┘
         ▼
 ┌───────────────┐   ┌────────────────┐   ┌───────────────────┐
 │ Message service│  │ Presence service│  │ Group service      │
 └──────┬─────────┘   └───────┬────────┘   └─────────┬─────────┘
        ▼                     ▼                        ▼
 ┌────────────────┐   ┌──────────────┐        ┌──────────────┐
 │ Message store   │  │ Presence store│        │ Group store   │
 │ Cassandra       │  │ Redis (TTL)   │        │ RDBMS/Cassandra│
 │ (sharded)       │  └──────────────┘        └──────────────┘
 └────────────────┘
        │ (media refs)
        ▼
 ┌──────────────┐      ┌───────┐        ┌─────────────────────┐
 │ Object store │◄────►│  CDN  │        │ Notification/APNs/FCM│  (push when offline)
 │ (S3) media   │      └───────┘        └─────────────────────┘
```

### Message flow (A → B, both online)
1. A sends message over its **WebSocket** to its chat server.
2. Chat server calls **Message service** → persists to the **message store** (durable) and
   assigns a message id/seq → ACKs A ("sent ✓").
3. Message service looks up **B's chat server** in the **session registry** and routes the
   message via the **pub/sub backplane** to that server.
4. B's chat server pushes it down B's WebSocket → B's client ACKs → "delivered ✓✓". When B
   opens the chat, a **read** receipt event flows back to A.
5. If **B is offline**: message stays durably stored; a **push notification** (APNs/FCM) is
   sent; on reconnect B pulls undelivered messages by sequence.

### Group flow
Group message → Message service writes once, then **fan-out** to each member's inbox/queue
(async). For large groups, fan-out is done by workers off a queue to avoid blocking the sender.

### Key components
- **Connection tier (stateful):** holds millions of WebSockets; sticky LB; scales horizontally;
  registers `user→server` in the session registry.
- **Pub/Sub backplane:** routes a message to whichever server holds the recipient's connection
  (servers don't know each other directly).
- **Message store:** **Cassandra** (wide-column) — append-heavy, queried by
  `conversation_id + time`, partitioned by conversation. Perfect for this write-heavy, ordered,
  huge-volume workload (see [`../theory/03-storage-performance.md`](../theory/03-storage-performance.md)).
- **Presence:** Redis with TTL heartbeats; eventual consistency is fine.
- **Media:** uploaded to **object storage**, delivered via **CDN**; only the URL/metadata
  travels in the message.

---

## 4. LLD (Low-Level Design)

### 4.1 Core APIs
```
# Real-time (over WebSocket, message framing)
→ SEND    {clientMsgId, conversationId, toUserId|groupId, type, body|mediaRef}
← ACK     {clientMsgId, serverMsgId, seq, status:"SENT", ts}
← DELIVER {serverMsgId, conversationId, fromUserId, seq, body, ts}   # push to recipient
→ READ    {conversationId, uptoSeq}                                   # read receipt
← PRESENCE{userId, status:"online|offline", lastSeen}

# REST (auxiliary)
POST /v1/media               → returns uploadUrl (pre-signed) + mediaId
GET  /v1/conversations/{id}/messages?afterSeq=&limit=   → history (keyset pagination)
POST /v1/groups              {name, memberIds[]}
```

### 4.2 Data model (Cassandra — partition by conversation)
```
TABLE messages_by_conversation
  PARTITION KEY: conversation_id
  CLUSTERING  : seq DESC            # ordered per conversation, keyset paginate
  columns: message_id (timeuuid), sender_id, type, body, media_ref, created_at

TABLE user_inbox                    # per-recipient delivery queue (offline)
  PARTITION KEY: user_id
  CLUSTERING  : seq
  columns: conversation_id, message_id, delivered(bool), read(bool)

TABLE conversations   (conversation_id PK, type, member_ids, last_message_seq, updated_at)
TABLE group_members   (group_id PK, user_id, role, joined_at)
```
- **Shard key = conversation_id** → all messages of a chat live together, ordered, single-shard
  reads; high cardinality avoids hotspots (except very large groups → treat specially).
- **seq** is a per-conversation monotonically increasing sequence for **ordering** and
  **keyset pagination** (`afterSeq`).

### 4.3 Class sketch (connection/chat server)
```
class ChatServer {
  Map<UserId, Connection> localConnections   // this server's live WebSockets
  SessionRegistry registry                    // userId -> serverId (Redis)
  MessageService messageService
  Backplane backplane                          // pub/sub

  onConnect(user, conn)    { localConnections.put(user, conn); registry.bind(user, selfId) }
  onDisconnect(user)       { localConnections.remove(user); registry.unbind(user) }

  onSend(from, msg) {
    Stored s = messageService.persist(msg)     // durable + assign serverMsgId/seq
    ack(from, s)                               // "SENT ✓"
    deliver(msg.toUser, s)
  }
  deliver(to, s) {
    Connection c = localConnections.get(to)
    if (c != null) c.push(s)                   // recipient on this server
    else {
      ServerId sid = registry.lookup(to)
      if (sid != null) backplane.route(sid, s) // recipient on another server
      else { messageService.enqueueOffline(to, s); pushNotify(to, s) } // offline
    }
  }
}
```

### 4.4 Sequence — 1:1 delivery (both online)
```
A ──SEND──► ChatSrv1 ──persist──► MessageService ──► Cassandra
A ◄──ACK(SENT)── ChatSrv1
ChatSrv1 ──lookup(B)──► SessionRegistry ──► "ChatSrv2"
ChatSrv1 ──route──► Backplane ──► ChatSrv2 ──push──► B
B ──delivered ack──► ChatSrv2 ──► A (✓✓)
B ──READ──► ... ──► A (✓✓ blue)
```

### 4.5 Key LLD decisions
- **Ordering:** per-conversation `seq` from a sequencer (or Cassandra timeuuid + partition
  order); clients dedupe by `serverMsgId` and reorder by `seq`.
- **Idempotency:** client sends `clientMsgId`; server dedupes retries (mobile networks retry).
- **Exactly-once feel:** at-least-once delivery + client dedupe = effectively once.
- **Read receipts / presence:** async events over the backplane; eventual consistency.
- **Encryption:** E2E (Signal protocol) — server stores ciphertext; keys never leave devices.

---

## 5. Bottlenecks, trade-offs, failure modes
- **Connection tier is stateful & huge** → the hardest scaling problem: sticky LB + session
  registry + pub/sub backplane; graceful reconnection on server loss.
- **Large groups / broadcast lists (celebrity fan-out):** fan-out via async workers; cap group
  size; consider fan-out-on-read for very large groups.
- **Hot conversation:** rare for chat (a partition = one conversation), but huge groups need a
  special partitioning scheme.
- **Availability > strong consistency:** presence/receipts are eventual; accepted messages are
  durable and never lost (write before ACK).
- **Multi-region:** users pinned to nearest region; cross-region routing for cross-region chats;
  async replication of message store.

---

## 6. Concepts exercised (map to modules)
WebSockets & protocols (M3) · stateful vs stateless & session management (M5) · load balancing
& horizontal scaling (M6) · Cassandra/wide-column, sharding, object storage + CDN (M7) ·
messaging/queues, caching, concurrency (M8) · HA & fault tolerance (M9) · E2E encryption &
auth (M10).

**Reference implementation tie-in:** the repo's async `order-service → RabbitMQ →
notification-service` mirrors the fan-out/offline-delivery idea; the gateway's JWT auth mirrors
connection authentication.
