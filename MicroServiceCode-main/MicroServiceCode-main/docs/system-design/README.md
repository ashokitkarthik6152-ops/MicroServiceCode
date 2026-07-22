# System Design — Complete Course (Plan, Theory, Practical, Interview Q&A, HLD/LLD)

A complete, classroom-ready **System Design** program. It expands the 14-module *System Design
course content* syllabus into teachable material where **every topic** is covered three ways —
**theory**, a **practical lab** (mostly against this repo's running microservices demo), and
**interview Q&A** — plus four full **HLD + LLD case studies**, one app per domain.

> Start here: **[`COURSE_BLUEPRINT.md`](COURSE_BLUEPRINT.md)** — the full plan, schedule,
> outcomes, and module→document map.

## Contents

| Doc | Syllabus modules | What it covers |
|---|---|---|
| [`COURSE_BLUEPRINT.md`](COURSE_BLUEPRINT.md) | all | Course plan, 10-week schedule, outcomes, assessment, how theory/practical/interview fit |
| [`theory/01-foundations-networking-protocols.md`](theory/01-foundations-networking-protocols.md) | 1–3 | Intro, networking (DNS, LB, proxy, CDN, gateway), protocols (TCP/UDP, HTTP, REST, gRPC, WebSocket) |
| [`theory/02-architecture-web-scalability.md`](theory/02-architecture-web-scalability.md) | 4–6 | Architectural patterns, microservices, EDA, web concepts (state, CORS, security), scalability & LB |
| [`theory/03-storage-performance.md`](theory/03-storage-performance.md) | 7–8 | CAP, SQL vs NoSQL, sharding, replication, object storage, caching, queues, concurrency, query tuning |
| [`theory/04-reliability-security.md`](theory/04-reliability-security.md) | 9–10 | Reliability/availability, HA, fault tolerance, backup/DR, authN/Z, encryption, network/infra security |
| [`theory/05-design-blueprint-method.md`](theory/05-design-blueprint-method.md) | 11 | The step-by-step design method (clarify → estimate → HLD → tech/infra decisions) |
| [`case-studies/`](case-studies/) | 12 | Four HLD+LLD designs: WhatsApp, Amazon, Netflix/YouTube, Uber |
| [`INTERVIEW_PREP.md`](INTERVIEW_PREP.md) | 13–14 | Interview framework, capacity estimation, HLD vs LLD, mocks, common mistakes, résumé mapping |

## Case studies (one app per domain)

| Domain | App | Doc |
|---|---|---|
| Chat / messaging | WhatsApp | [`case-studies/01-chat-whatsapp.md`](case-studies/01-chat-whatsapp.md) |
| E‑commerce | Amazon / Flipkart | [`case-studies/02-ecommerce-amazon.md`](case-studies/02-ecommerce-amazon.md) |
| Video streaming | YouTube / Netflix | [`case-studies/03-video-streaming-netflix.md`](case-studies/03-video-streaming-netflix.md) |
| Travel / mobility | Uber / Ola | [`case-studies/04-travel-uber.md`](case-studies/04-travel-uber.md) |

## Reading order
1. [`COURSE_BLUEPRINT.md`](COURSE_BLUEPRINT.md)
2. `theory/01` → `theory/05` in order
3. The four case studies in [`case-studies/`](case-studies/)
4. [`INTERVIEW_PREP.md`](INTERVIEW_PREP.md) + the deep-dive [`../SYSTEM_DESIGN_QA.md`](../SYSTEM_DESIGN_QA.md)

## The running demo is the lab
Most practical labs use this repository's live microservices (gateway, discovery, config, JWT
auth/authz, Resilience4j fault tolerance, RabbitMQ messaging, Zipkin tracing). Bring it up with
`./run-all.sh` (see the root [`README.md`](../../README.md)) and follow the "Practical" section
in each theory doc. Deep-dive concept docs live in [`../concepts/`](../concepts/) and the
architecture in [`../architecture/`](../architecture/).

> **Sources.** Concepts are synthesized from the canonical authors in
> [`../REFERENCES.md`](../REFERENCES.md) (Newman, Richardson, Kleppmann, Nygard, Hohpe & Woolf,
> Alex Xu, Google SRE, and official cloud docs). Cite the primary source when teaching.
