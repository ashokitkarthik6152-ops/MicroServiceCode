# References — Verified Authors & Sources

Every concept in this documentation set is drawn from the recognized, widely-cited sources
below. Prefer the primary source when teaching; cite the author.

## Books (canonical)
- **Sam Newman — *Building Microservices*, 2nd ed. (O'Reilly, 2021).** The reference on
  service boundaries, integration, deployment, and the "distributed monolith" warning.
- **Sam Newman — *Monolith to Microservices* (O'Reilly, 2019).** Migration, Strangler Fig.
- **Chris Richardson — *Microservices Patterns* (Manning, 2018).** Saga, API composition,
  CQRS, transactional outbox, database-per-service. Companion site below.
- **Michael T. Nygard — *Release It!*, 2nd ed. (Pragmatic Bookshelf, 2018).** Stability
  patterns: circuit breaker, bulkhead, timeout, fail fast, steady state.
- **Martin Kleppmann — *Designing Data-Intensive Applications* (O'Reilly, 2017).**
  Replication, partitioning, consistency, consensus, CAP/quorums, stream processing.
- **Gregor Hohpe & Bobby Woolf — *Enterprise Integration Patterns* (Addison-Wesley, 2003).**
  Messaging patterns: pub/sub, competing consumers, message channels, DLQ.
- **Eric Evans — *Domain-Driven Design* (Addison-Wesley, 2003).** Bounded contexts.
- **Martin Fowler & others — *Patterns of Enterprise Application Architecture*.**
- **Betsy Beyer et al. (Google) — *Site Reliability Engineering* (O'Reilly, 2016).** SLIs/
  SLOs/error budgets, monitoring.
- **Alex Xu — *System Design Interview*, Vol. 1 & 2 (2020/2022).** Interview framework and
  worked designs (rate limiter, notifications, feeds, etc.).

## Authoritative online sources
- **Martin Fowler — martinfowler.com:** "Microservices" (with James Lewis),
  "Circuit Breaker", "Strangler Fig Application", "CQRS", "BoundedContext",
  "Smart endpoints and dumb pipes".
- **Chris Richardson — microservices.io:** the Microservice Architecture pattern language
  (API Gateway, Saga, Database per Service, Externalized Configuration, Service Discovery,
  Transactional Outbox).
- **Sam Newman — samnewman.io:** "Backends For Frontends" (BFF).
- **The Twelve-Factor App — 12factor.net** (Adam Wiggins / Heroku).
- **Google Cloud & AWS & Microsoft Azure architecture centers** — vendor-neutral pattern
  docs; Azure "Cloud Design Patterns" is especially good (Retry, Circuit Breaker, Bulkhead,
  Gateway Aggregation, Ambassador, Sidecar, Strangler Fig, CQRS, Event Sourcing).
- **Netflix Tech Blog** — Hystrix, Chaos Engineering, resilience at scale.
- **CNCF / OpenTelemetry docs** — telemetry standards; **Zipkin** & **Jaeger** docs.

## Papers & standards
- **Hector Garcia-Molina & Kenneth Salem — "Sagas" (ACM SIGMOD, 1987).** Original saga
  concept.
- **Eric Brewer — CAP theorem (2000 keynote; 2012 "CAP Twelve Years Later").**
- **Daniel Abadi — PACELC (2012).**
- **Lamport — Paxos; Ongaro & Ousterhout — Raft (2014).** Consensus.
- **W3C Trace Context** — `traceparent`/`tracestate` propagation standard.
- **RFC 6749 (OAuth 2.0), RFC 7519 (JWT); OpenID Connect Core.**

## Tooling docs referenced by this project
- Spring Cloud (Gateway, Netflix Eureka, Config, LoadBalancer), Spring Boot, Spring Security.
- Resilience4j (circuit breaker, retry, bulkhead, rate limiter, time limiter).
- RabbitMQ; Micrometer Tracing; Zipkin.

> Attribution note: this documentation *summarizes and synthesizes* the above works for
> teaching. Direct quotations are marked and attributed inline; all other text is paraphrase.
