# Theory 04 — Reliability, Availability & Security (Modules 9–10)

Covers **Module 9 (Reliability & Availability)** and **Module 10 (Security Principles)**.
Format per topic: **Theory → Practical → Interview Q&A**.

---

# Module 9 — Reliability & Availability

## 9.1 System Reliability Introduction

### Theory
- **Reliability** = the system works correctly over time (low failure rate; measured by MTBF).
- **Availability** = the fraction of time it's usable ("nines"). `Availability = MTBF /
  (MTBF + MTTR)` — you improve it by failing less *and* recovering faster.
- **Durability** = data survives failures.
Design assuming components *will* fail (disks, nodes, networks, zones).

### The "nines"
| Availability | Downtime/year |
|---|---|
| 99% | ~3.65 days |
| 99.9% | ~8.8 hours |
| 99.99% | ~52 minutes |
| 99.999% | ~5 minutes |

### Interview Q&A
- **Q: Reliability vs availability?** A system can be available (responding) but unreliable
  (wrong answers), or reliable but unavailable (down for maintenance). You need both; define
  SLOs for each.

## 9.2 High Availability (HA)

### Theory
Eliminate **single points of failure** via **redundancy** (N+1/active-active/active-passive),
**load balancing across replicas**, **multi-AZ and multi-region**, **health checks +
automatic failover**, and **stateless services** (so any replica serves any request). Data
tier HA = replication + automated failover + leader election.

### Practical
The demo services are stateless → run multiple instances behind Eureka/LB; kill one instance
and traffic continues. Discuss what a multi-AZ deployment of the DB would add.

### Interview Q&A
- **Q: Active-active vs active-passive?** Active-active: all nodes serve traffic (better
  utilization + instant failover, but needs conflict handling/consistency care).
  Active-passive: standby takes over on failure (simpler, wasted standby, failover delay).
- **Q: How do you reach 99.99%+?** Redundancy at every tier, multi-AZ/region, fast automated
  failover, graceful degradation, good monitoring/alerting, and tested runbooks.

## 9.3 Fault Tolerance

### Theory
Keep working (possibly degraded) despite failures. **Stability patterns** (Nygard, *Release
It!*): **timeout, retry (with backoff + jitter), circuit breaker, bulkhead, rate limiting/load
shedding, fallback/graceful degradation, fail fast, idempotency**. Prevent **cascading
failures** and **retry storms**.

### Practical / reference implementation
Deep dive + code: [`../../concepts/FAULT_TOLERANCE.md`](../../concepts/FAULT_TOLERANCE.md).
`order-service`'s `ProductClient` uses Resilience4j **circuit breaker + retry + time limiter +
fallback**; the gateway has a circuit-breaker route to `/fallback`. **Demo:** stop
`product-service`, place an order → breaker opens, fallback returned instead of hanging.

### Interview Q&A
- **Q: Why is a naive retry dangerous?** It can amplify load during an outage (retry storm) and
  cause cascading failure. Use bounded retries + exponential backoff + jitter, and only for
  idempotent/transient errors — combine with a circuit breaker.
- **Q: What does a circuit breaker do?** After a failure threshold it "opens" and fails fast
  (or serves a fallback), giving the dependency time to recover; it periodically half-opens to
  test recovery. Prevents wasting resources on a dead dependency.
- **Q: What is the bulkhead pattern?** Isolate resources (thread pools/connection pools) per
  dependency so one slow dependency can't exhaust everything and sink the whole service.

## 9.4 Backup & Recovery

### Theory
**Backups**: full/incremental/differential, **3-2-1 rule** (3 copies, 2 media, 1 offsite),
automated + **tested restores**, retention policies, encryption. **Point-in-time recovery**
(WAL/binlog). A backup you've never restored is not a backup.

### Interview Q&A
- **Q: What are RPO and RTO?** **RPO** (Recovery Point Objective) = max acceptable data loss
  (how far back you'd restore → drives backup/replication frequency). **RTO** (Recovery Time
  Objective) = max acceptable downtime (how fast you must recover → drives failover strategy).

## 9.5 Disaster Recovery (DR)

### Theory
Plan for region-level disasters. Strategies (cost ↑ / RTO ↓): **backup-and-restore →
pilot-light → warm standby → multi-site active-active**. Requires cross-region replication,
runbooks, and **regular DR drills / game days**.

### Interview Q&A
- **Q: HA vs DR?** HA handles component/zone failures within a region automatically (seconds);
  DR handles catastrophic region loss (minutes-hours) via another region. Different scope, RTO,
  and cost.
- **Q: Pick a DR strategy for a low-RTO app.** Warm standby or active-active multi-region with
  continuous replication; accept higher cost for near-zero RTO/RPO.

---

# Module 10 — Security Principles

## 10.1 Security Introduction

### Theory
Core goals — **CIA triad: Confidentiality, Integrity, Availability**. Principles:
**defense in depth, least privilege, zero trust, fail secure, secure by default, minimize
attack surface**. Security is layered (network, host, app, data) and continuous.

## 10.2 Authentication & Authorization

### Theory
- **AuthN (who are you):** passwords + **BCrypt/Argon2 hashing (+ salt)**, **MFA/2FA**,
  **OAuth2 / OIDC**, **SSO**, **JWT** (self-contained, stateless) vs server sessions,
  API keys, mTLS between services.
- **AuthZ (what may you do):** **RBAC** (roles), **ABAC** (attributes), scopes/claims,
  policy engines. Enforce at the edge *and* in the service.

### Practical / reference implementation
Deep dive: [`../../concepts/CORE_TOPICS.md`](../../concepts/CORE_TOPICS.md) §1. In the demo,
`auth-service` issues a **JWT (HS256, BCrypt users)**; the `api-gateway` verifies it and
forwards roles as `X-Auth-Roles`; `product-service` enforces `ROLE_ADMIN` on writes (login as
`user` → **403** on create; login as `admin` → succeeds).

### Interview Q&A
- **Q: Authentication vs authorization?** AuthN verifies identity (login); AuthZ decides
  permissions (roles/scopes). AuthN first, then AuthZ per action.
- **Q: Where do you enforce authorization in microservices?** Coarse-grained at the gateway
  (is there a valid token / role?), fine-grained inside each service (can *this* user do *this*
  on *this* resource?). Never trust the client.
- **Q: JWT pros/cons and revocation?** Stateless & scalable, but hard to revoke before expiry
  and bigger per request. Mitigate with short TTLs + refresh tokens + a revocation/deny list or
  rotating signing keys.
- **Q: How do you store passwords?** Never plaintext/reversible — salted **BCrypt/Argon2/
  scrypt** (slow, memory-hard), plus rate limiting and breach checks.

## 10.3 Data Protection

### Theory
- **Encryption at rest** (disk/DB/field-level, KMS-managed keys) and **in transit** (TLS).
- **Key management** (rotation, HSM/KMS, never in code/repos).
- **PII handling**: tokenization, masking, data minimization, retention, and compliance
  (GDPR right-to-erasure, PCI-DSS for cards, HIPAA).

### Interview Q&A
- **Q: How do you protect sensitive data end-to-end?** TLS in transit + encryption at rest +
  field-level encryption/tokenization for the most sensitive fields + strict access control +
  audit logging + key rotation via KMS.

## 10.4 Secure Communication

### Theory
**TLS/HTTPS everywhere**, HSTS, certificate management (rotation, CA, Let's Encrypt/ACM),
**mTLS** for service-to-service (identity both ways), and **secure secrets transport** (Vault/
KMS/secret managers). VPNs/private networking for internal traffic.

### Interview Q&A
- **Q: How do services authenticate each other?** mTLS (mutual certs) or signed service tokens/
  SPIFFE identities via a service mesh — not shared static passwords.

## 10.5 Network Security

### Theory
**Firewalls, security groups/NACLs, VPC/subnet segmentation (public/private), private
subnets for DBs, WAF (SQLi/XSS/OWASP), DDoS protection (rate limiting, scrubbing, anycast/
CDN), bastion hosts, no public DB access**. Segment blast radius.

### Interview Q&A
- **Q: How do you defend against DDoS?** Edge/CDN + anycast to absorb, rate limiting & WAF,
  autoscaling with caps, upstream scrubbing services, and dropping traffic as early as possible.

## 10.6 Infrastructure Security

### Theory
**Hardening & patching, least-privilege IAM roles, no long-lived static keys, secrets managers,
image scanning & signed artifacts, immutable infrastructure, audit logging/monitoring (SIEM),
compliance controls**. Treat infra as code and review it.

### Interview Q&A
- **Q: How do you manage secrets in production?** A secrets manager/KMS (Vault, AWS Secrets
  Manager) with short-lived, rotated, least-privilege credentials injected at runtime — never
  hard-coded, never committed to git.
- **Q: What is defense in depth / zero trust?** Multiple independent layers so one breach isn't
  fatal (defense in depth); trust nothing by default — authenticate/authorize every request
  even inside the network (zero trust).

---

## Recap
You can design for failure (HA, fault tolerance, backups, DR) and secure every layer (authN/Z,
encryption, network, infra). Next: [`05-design-blueprint-method.md`](05-design-blueprint-method.md)
— the step-by-step method to actually *do* a design.
