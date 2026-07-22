# Running the Application — Local & Free Cloud

Two supported ways to run the full system (7 Spring Boot services + RabbitMQ + Zipkin +
frontend):

- **A. Local** — on your own machine.
- **B. Free cloud** — on a single always-free VM (recommended) or free PaaS.

> **Resource note.** This is 7 JVM services + RabbitMQ + Zipkin. Budget **~3–4 GB RAM** for
> the whole stack. That rules out the tiniest free tiers (1 GB). The Docker heap is capped
> (`-XX:MaxRAMPercentage=75 -XX:+UseSerialGC`) to keep each service lean.

---

## A. Run locally

### A.1 Prerequisites
| Tool | Version | Check |
|---|---|---|
| Java (JDK) | 17 | `java -version` |
| Maven | 3.6+ | `mvn -version` |
| Docker + Docker Compose | recent | `docker --version` / `docker compose version` |
| Git | any | `git --version` |

Install hints: Java 17 via [Temurin/Adoptium](https://adoptium.net) or `sdkman`; Docker via
[Docker Desktop](https://www.docker.com/products/docker-desktop/) (Win/Mac) or your distro's
package (Linux). No database needed — services use in-memory stores.

### A.2 Option 1 — everything in Docker (simplest, one command)
```bash
git clone https://github.com/Neelakarthik/MicroServiceCode.git
cd MicroServiceCode
docker compose -f docker-compose.full.yml up --build
```
This builds and starts all 7 services + RabbitMQ + Zipkin + the frontend. First build
downloads dependencies (a few minutes); later starts are fast. Then open:

| UI | URL |
|---|---|
| **Frontend** | http://localhost:3000 |
| Eureka (registry) | http://localhost:8761 |
| Zipkin (tracing) | http://localhost:9411 |
| RabbitMQ (guest/guest) | http://localhost:15672 |

Stop with `Ctrl+C`, then `docker compose -f docker-compose.full.yml down`.

### A.3 Option 2 — services on the host, infra in Docker (best for development)
Runs infra in containers but the services as plain jars so you can debug/hot-reload.
```bash
docker compose up -d          # RabbitMQ, Zipkin, frontend only
mvn -DskipTests package       # build all module jars
./run-all.sh                  # starts the 7 services in dependency order (logs/ folder)
# ...
./stop-all.sh                 # stops services + infra
```
`run-all.sh` starts them in the correct order (discovery → config → gateway → the rest) with
startup delays so they register with Eureka.

### A.4 Login & smoke test
Demo users: `admin/admin123` (ROLE_ADMIN,ROLE_USER), `user/user123` (ROLE_USER).
```bash
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | jq -r .token)
curl -s localhost:8080/api/products -H "Authorization: Bearer $TOKEN" | jq
```

### A.5 Local troubleshooting
| Symptom | Cause / fix |
|---|---|
| Service exits / OOM | Not enough RAM. Use Option 2, or start fewer services, or raise Docker's memory limit (Docker Desktop → Settings → Resources → 4+ GB). |
| `Port already in use` | Another process holds 8080/8761/5672/… Stop it or change the port mapping in the compose file. |
| Order returns fallback product | `product-service` isn't up/registered yet — wait ~30s after start; check http://localhost:8761. |
| Frontend can't reach API | Gateway not up, or CORS/host mismatch. The frontend calls `<page-host>:8080`; ensure port 8080 is reachable. |
| Notifications empty | RabbitMQ not healthy yet, or no order placed. Check http://localhost:15672. |
| Build fails downloading deps | Corporate proxy/offline. Configure Maven `settings.xml` mirror or run behind a network with Maven Central access. |

---

## B. Run in the cloud for free

### B.1 Recommended: Oracle Cloud "Always Free" VM (best fit)
Oracle Cloud's **Always Free** tier includes generous **Ampere ARM (A1)** instances — up to
**4 OCPUs and 24 GB RAM total, free forever** (not a 12-month trial). That is plenty for the
whole stack via `docker-compose.full.yml`. This project's images build on ARM too.

Steps:
1. Create a free Oracle Cloud account → **Compute → Instances → Create instance**.
2. Shape: **VM.Standard.A1.Flex** (Ampere ARM). Assign e.g. 2 OCPU / 12 GB (within the free
   allowance). Image: **Ubuntu 22.04**. Add/download an SSH key.
3. **Networking:** in the instance's VCN **Security List / Network Security Group**, add
   ingress rules for TCP **3000, 8080, 8761, 9411, 15672** from `0.0.0.0/0` (demo only —
   lock this down for anything real). Also open the OS firewall:
   `sudo iptables -I INPUT -p tcp -m multiport --dports 3000,8080,8761,9411,15672 -j ACCEPT`
   (or `ufw allow`).
4. SSH in and install Docker:
   ```bash
   sudo apt-get update && sudo apt-get install -y docker.io docker-compose-plugin git
   sudo usermod -aG docker $USER && newgrp docker
   ```
5. Deploy:
   ```bash
   git clone https://github.com/Neelakarthik/MicroServiceCode.git
   cd MicroServiceCode
   docker compose -f docker-compose.full.yml up --build -d
   ```
6. Open `http://<VM_PUBLIC_IP>:3000`. The frontend auto-targets `<that host>:8080` for the
   gateway (no code change needed — see `frontend/app.js`).

> **Why not the other big clouds' free VMs?** AWS `t2.micro`, GCP `e2-micro`, and Azure
> B1s free VMs are ~1 GB RAM — too small for 7 JVMs. They work only if you run a subset.
> GCP's e2-micro (Always Free, us regions) can host infra + 2–3 services at most.

### B.2 Free PaaS options (spin-down / limited, good for a demo)
These deploy containers without managing a VM, but free tiers are constrained:

| Platform | Free offer | Fit for this app |
|---|---|---|
| **Render** | Free web services (spin down after 15 min idle, 512 MB each) | Deploy the **gateway + a couple services** + a free RabbitMQ (CloudAMQP add-on). Running all 7 hits limits. |
| **Fly.io** | Small shared-cpu VMs, a few free `256 MB` machines | Host 2–3 services + a Fly RabbitMQ; bump memory per machine as needed (may cost). |
| **Railway** | Trial credit ($5), not perpetually free | One-off demos; whole stack fits until credit runs out. |
| **Koyeb** | 1 free web service | Only a single service; use for the gateway pointing at external infra. |
| **Google Cloud Run** | Generous free requests, scale-to-zero | Great for **stateless** services, but Eureka/long-lived registry and RabbitMQ don't fit its request model well. |

For a truly free *always-on* full stack, **B.1 (Oracle Always Free VM)** is the cleanest.

### B.3 Managed free infra (mix with PaaS)
- **CloudAMQP** — free "Little Lemur" RabbitMQ plan. Point services at it via
  `SPRING_RABBITMQ_HOST/PORT/USERNAME/PASSWORD` (and enable SSL if required).
- Tracing: run Zipkin in a container, or drop tracing in the cloud demo (set
  `MANAGEMENT_TRACING_SAMPLING_PROBABILITY=0`).

### B.4 Cloud configuration knobs (already wired via env vars)
Every service reads these overrides (Spring relaxed binding), set in
`docker-compose.full.yml`:

| Env var | Purpose |
|---|---|
| `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | Eureka registry URL (container hostname) |
| `SPRING_CONFIG_IMPORT` | config-server URL (optional) |
| `SPRING_RABBITMQ_HOST` / `_PORT` / `_USERNAME` / `_PASSWORD` | broker connection |
| `MANAGEMENT_ZIPKIN_TRACING_ENDPOINT` | trace collector URL |
| `JAVA_OPTS` | heap/GC tuning per container |

To point at external infra (e.g. CloudAMQP), just change these env values — no code change.

### B.5 Hardening before real use (not needed for a class demo)
- Put everything behind the gateway; expose **only** 3000 (frontend) and 8080 (gateway).
  Keep 8761/9411/15672 private.
- Terminate TLS (HTTPS) at a reverse proxy / the platform's edge.
- Replace the shared HS256 JWT secret with per-env secrets (or RS256 + JWKS); load secrets
  from the platform's secret store, not `application.yml`.
- Give each service a real database instead of in-memory stores.
- Set restrictive CORS (not `*`) and lock down security-group ingress.

---

## Quick decision guide
- **Just want to see it?** → Local, `docker compose -f docker-compose.full.yml up --build`.
- **Developing/debugging a service?** → Local Option 2 (`docker compose up -d` + `run-all.sh`).
- **Free, always-on, full stack in the cloud?** → Oracle Cloud Always Free ARM VM (B.1).
- **Quick shareable demo link, don't mind spin-down?** → Render/Fly.io with a subset + CloudAMQP.
