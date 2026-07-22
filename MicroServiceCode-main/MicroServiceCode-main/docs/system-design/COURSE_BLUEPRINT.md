# System Design — Complete Course Plan & Blueprint

A complete, classroom-ready plan for a **System Design** course. It expands the 14-module
syllabus (see the *System Design course content* outline) into a teachable program with, for
**every topic**:

- **Theory** — the concept, why it exists, trade-offs, and the vocabulary interviewers expect.
- **Practical** — a hands-on lab, most of them runnable against the microservices demo in this
  repo (see the root [`README.md`](../../README.md)); the rest use small standalone tools.
- **Interview Q&A** — questions and model answers, so learning is exam-ready from day one.

And four end-to-end **HLD + LLD case studies**, one per domain:

| Domain | App designed | Doc |
|---|---|---|
| Chat / messaging | **WhatsApp** | [`case-studies/01-chat-whatsapp.md`](case-studies/01-chat-whatsapp.md) |
| E‑commerce | **Amazon / Flipkart** | [`case-studies/02-ecommerce-amazon.md`](case-studies/02-ecommerce-amazon.md) |
| Video streaming | **YouTube / Netflix** | [`case-studies/03-video-streaming-netflix.md`](case-studies/03-video-streaming-netflix.md) |
| Travel / mobility | **Uber / Ola** | [`case-studies/04-travel-uber.md`](case-studies/04-travel-uber.md) |

---

## 1. Who this is for & outcomes

**Audience.** Working developers (1–8 yrs), final-year CS students, and anyone preparing for
mid‑to‑senior system‑design interviews.

**On completion a learner can:**
1. Explain every building block of a large-scale system (LB, cache, CDN, queue, DB, shard,
   replica) and *when* to reach for each.
2. Estimate scale (QPS, storage, bandwidth) and reason about bottlenecks with back-of-the-
   envelope math.
3. Drive a 45‑minute interview: clarify → estimate → API/data model → HLD → deep-dive →
   trade-offs → wrap-up.
4. Produce both **HLD** (boxes/arrows, data flow, scaling) and **LLD** (class/schema/API
   design, sequence diagrams) for a real product.
5. Map their résumé projects onto system-design vocabulary.

---

## 2. Module map → where it is taught

The syllabus has 14 modules. They are grouped into five theory documents plus an interview
document and the case studies.

| Module | Topic | Taught in |
|---|---|---|
| 1 | Introduction to System Design | [`theory/01-foundations-networking-protocols.md`](theory/01-foundations-networking-protocols.md) |
| 2 | Networking & Communication | ” |
| 3 | Protocols | ” |
| 4 | Architectural Patterns | [`theory/02-architecture-web-scalability.md`](theory/02-architecture-web-scalability.md) |
| 5 | Web Concepts | ” |
| 6 | Scalability | ” |
| 7 | Storage & Databases | [`theory/03-storage-performance.md`](theory/03-storage-performance.md) |
| 8 | Performance Optimization | ” |
| 9 | Reliability & Availability | [`theory/04-reliability-security.md`](theory/04-reliability-security.md) |
| 10 | Security Principles | ” |
| 11 | System Design Blueprint (method) | [`theory/05-design-blueprint-method.md`](theory/05-design-blueprint-method.md) |
| 12 | Practical Case Studies | [`case-studies/`](case-studies/) (+ URL shortener, BookMyShow, Twitter feed as exercises) |
| 13 | Interview Preparation | [`INTERVIEW_PREP.md`](INTERVIEW_PREP.md) |
| 14 | Mock Interviews & Case Practice | ” |

> This project's existing microservices deep-dives (API gateway, fault tolerance,
> orchestration vs choreography, core topics) live in [`../concepts/`](../concepts/) and are
> referenced throughout as the "reference implementation."

---

## 3. Suggested schedule (10 weeks, ~2 sessions/week)

| Week | Focus | Deliverable |
|---|---|---|
| 1 | Modules 1–3: fundamentals, networking, protocols | Draw the path of a browser request end-to-end |
| 2 | Module 4: architectural patterns (monolith → microservices, EDA) | Refactor a monolith on paper into services |
| 3 | Module 5–6: web concepts, scalability | Load-test the demo gateway; add a second replica |
| 4 | Module 7: storage & databases | Pick DBs for 3 given workloads; justify |
| 5 | Module 8: performance (caching, queues, concurrency) | Add a cache; measure hit ratio |
| 6 | Module 9–10: reliability, availability, security | Kill a service; observe circuit breaker; secure an endpoint |
| 7 | Module 11: the design method (the framework) | Estimate scale for a given product |
| 8 | Case study 1 & 2: WhatsApp + Amazon | Present HLD to the class |
| 9 | Case study 3 & 4: Netflix + Uber | Present LLD (schema + APIs) |
| 10 | Modules 13–14: interview prep + mock interviews | Two recorded 45‑min mocks |

---

## 4. How theory + practical + interview fit together

Each theory document follows the same repeating shape, so every syllabus sub-topic is covered
three ways:

```
## <Sub-topic>
  ### Theory        — what/why/trade-offs
  ### Practical     — a lab (mostly against this repo's running services)
  ### Interview Q&A — 2–4 questions with model answers
```

**Reference implementation for the labs.** The repo already runs eight Spring Boot services
(discovery, config, gateway, auth, product, order, notification) plus RabbitMQ, Zipkin and a
frontend. Bring it up once (`./run-all.sh`) and most practical labs reuse it:

| Topic to demo | Practical hook in this repo |
|---|---|
| Client–server, DNS, ports | Browser → `:3000` frontend → `:8080` gateway |
| API gateway, reverse proxy | `api-gateway` routes, CORS, JWT filter |
| Load balancing / discovery | Eureka + `lb://` URIs; start 2 instances of a service |
| Stateless services & scaling | JWT (no server session) → run N replicas |
| Caching | Add a cache in `product-service` (lab) |
| Messaging queue / async / EDA | `order-service` → RabbitMQ → `notification-service` |
| Fault tolerance / availability | Resilience4j circuit breaker + `/fallback` |
| AuthN/AuthZ / secure comms | `auth-service` JWT, role check, HTTPS notes |
| Observability / tracing | Zipkin traces, Actuator health/metrics |

---

## 5. Assessment

- **Weekly quizzes** — pulled from each theory doc's Interview Q&A.
- **Two design submissions** — one HLD (boxes + data flow + scale estimate) and one LLD
  (schema + API contract + one sequence diagram) for products *not* in the case studies
  (e.g. Bitly, BookMyShow, Twitter feed — the Module-12 exercise set).
- **Final mock interview** — graded on the six-step framework in [`INTERVIEW_PREP.md`](INTERVIEW_PREP.md).

---

## 6. Reading order

1. This blueprint.
2. Theory docs 01 → 05 in order.
3. The four case studies.
4. [`INTERVIEW_PREP.md`](INTERVIEW_PREP.md) and the microservices Q&A at
   [`../SYSTEM_DESIGN_QA.md`](../SYSTEM_DESIGN_QA.md).
5. [`../REFERENCES.md`](../REFERENCES.md) for canonical books/papers.
