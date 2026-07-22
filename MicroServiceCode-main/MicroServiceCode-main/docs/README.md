# Microservices & System Design — Trainer Documentation

A complete, classroom-ready reference for teaching microservice architecture and system
design, mapped to the running code in this repository. Every concept below is implemented
and demoable in this project (see the root `README.md` to run it).

## Reading order

| # | Document | What it covers |
|---|---|---|
| 1 | [`architecture/ARCHITECTURE.md`](architecture/ARCHITECTURE.md) | Full C4-style architecture diagrams, component responsibilities, request/data flows |
| 2 | [`architecture/SCALING.md`](architecture/SCALING.md) | How **each service scales independently**, stateless design, autoscaling, data & DB scaling |
| 3 | [`concepts/API_GATEWAY.md`](concepts/API_GATEWAY.md) | API gateway in depth: responsibilities, patterns (BFF), pitfalls, alternatives |
| 4 | [`concepts/FAULT_TOLERANCE.md`](concepts/FAULT_TOLERANCE.md) | Circuit breaker, retry, timeout, bulkhead, rate limiting, fallback, chaos |
| 5 | [`concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md`](concepts/ORCHESTRATION_VS_CHOREOGRAPHY.md) | Saga pattern, orchestration vs choreography, trade-offs, when to use which |
| 6 | [`concepts/CORE_TOPICS.md`](concepts/CORE_TOPICS.md) | AuthN/Z, discovery, config, messaging, tracing, data-per-service, CQRS, event sourcing, CAP, idempotency, outbox, 12-factor, observability |
| 7 | [`SYSTEM_DESIGN_QA.md`](SYSTEM_DESIGN_QA.md) | **Top-1% system design interview questions & model answers** |
| 8 | [`REFERENCES.md`](REFERENCES.md) | Verified authors, books, papers, and canonical online sources |
| 9 | [`RUNNING.md`](RUNNING.md) | **How to run** — locally and on free-tier cloud (step-by-step, troubleshooting) |
| 10 | [`PLAN.md`](PLAN.md) · [`PROMPT.md`](PROMPT.md) | Original teaching plan and the reusable generation prompt |

## Full System Design course (plan, theory, practical, interview Q&A, HLD/LLD)

Beyond the microservices reference above, [`system-design/`](system-design/) is a complete,
14-module **System Design course**: every syllabus topic covered as **theory + practical lab +
interview Q&A**, plus four end-to-end **HLD + LLD case studies** (one app per domain).

| Start | What it is |
|---|---|
| [`system-design/README.md`](system-design/README.md) | Course index & reading order |
| [`system-design/COURSE_BLUEPRINT.md`](system-design/COURSE_BLUEPRINT.md) | Full plan, 10-week schedule, outcomes, module→doc map |
| [`system-design/theory/`](system-design/theory/) | Modules 1–11: networking, protocols, architecture, scalability, storage, performance, reliability, security, the design method |
| [`system-design/case-studies/`](system-design/case-studies/) | HLD+LLD: **WhatsApp**, **Amazon/Flipkart**, **YouTube/Netflix**, **Uber** |
| [`system-design/INTERVIEW_PREP.md`](system-design/INTERVIEW_PREP.md) | Modules 13–14: interview framework, HLD vs LLD, mocks, common mistakes |

## How the docs map to the code

| Concept | Doc | Code |
|---|---|---|
| API gateway | API_GATEWAY.md | `api-gateway/` |
| Authentication / authorization | CORE_TOPICS.md §1 | `auth-service/`, `api-gateway/AuthenticationFilter` |
| Service discovery / LB | CORE_TOPICS.md §2 | `discovery-server/`, `lb://` routes |
| Centralized config | CORE_TOPICS.md §3 | `config-server/`, `config-repo/` |
| Fault tolerance | FAULT_TOLERANCE.md | `order-service/ProductClient`, gateway CB |
| Messaging / async | ORCHESTRATION_VS_CHOREOGRAPHY.md, CORE_TOPICS.md §4 | `order-service`→`notification-service` (RabbitMQ) |
| Distributed tracing | CORE_TOPICS.md §5 | Micrometer + Zipkin (all services) |
| Independent scaling | SCALING.md | all services (stateless, in-memory) |

> **Note on sources.** This documentation summarizes and synthesizes the work of the
> recognized authors listed in [`REFERENCES.md`](REFERENCES.md) (Newman, Richardson, Fowler,
> Hohpe & Woolf, Nygard, Kleppmann, and the official cloud/vendor docs). Quotations are
> attributed; everything else is paraphrase. Always cite the primary source in class.
