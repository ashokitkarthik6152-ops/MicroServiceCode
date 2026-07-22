# Test Report — Microservices Teaching Demo (PR #1)

**Branch:** `devin/1784554255-microservices-teaching-demo`
**How tested:** Ran the full stack locally (`./run-all.sh`: docker compose infra + 7 Spring Boot services on host), exercised the frontend at http://localhost:3000 end-to-end through the API gateway (:8080). All 5 services registered with Eureka.

## Result summary

| # | Feature | Result |
|---|---------|--------|
| 1 | Authentication (login + bad-creds 401) | ✅ PASS |
| 2 | Authorization — `user` blocked (403) | ✅ PASS |
| 3 | Authorization — `admin` create/delete | ✅ PASS |
| 4 | Orders + async messaging (RabbitMQ) | ✅ PASS |
| 5 | **Fault tolerance (Resilience4j fallback)** | ✅ **PASS (after fix)** |
| 6 | Infra sanity (Eureka + RabbitMQ queue) | ✅ PASS |

> **Update:** Item 5 originally failed (HTTP 500). A fix was pushed (`spring-boot-starter-aop` added to `order-service/pom.xml`, commit `82210dc`). I rebuilt + restarted order-service and re-verified — it now passes. See the "Re-verification" section below.

---

## 1. Authentication — PASS

Login as `user`/`user123` succeeded: JWT returned, roles `["ROLE_USER"]`, header shows "Logged in as user [ROLE_USER]". Bad credentials (`user`/`wrongpass`) returned **HTTP 401** (confirmed via gateway) with red "Invalid credentials" and stayed logged out.

| 🟢 Login OK — JWT issued | 🔴 Bad credentials → 401 |
|---|---|
| ![login](https://app.devin.ai/attachments/3e4675bd-6aab-4ceb-9a67-a78928b83b5c/ss_56800855.png) | ![401](https://app.devin.ai/attachments/d300b9c5-b966-41b9-85ca-d3fa3dea0e99/ss_24683778.png) |

## 2. Authorization — `user` blocked (403) — PASS

As `user`: GET/Refresh returned 3 products (read allowed). "Create (admin)" and "Delete (admin)" both returned **"403 Forbidden — needs ROLE_ADMIN"**; product list unchanged (still 3).

![user 403 on create](https://app.devin.ai/attachments/f2343b95-30e1-4c88-a4ae-c3b128e2e1d1/ss_b4c0043b.png)

## 3. Authorization — `admin` create/delete — PASS

Re-logged in as `admin` (roles `[ROLE_ADMIN, ROLE_USER]`). Create added a new product with a generated UUID id (count 3→4); Delete removed it (4→3). (The name field shows "TestWidgetTestWidget" only because the input retained text from the earlier user-test typing — cosmetic, not a bug.)

| 🟢 Admin create (count → 4) | 🟢 Admin delete (count → 3) |
|---|---|
| ![admin create](https://app.devin.ai/attachments/1fd6659f-22d0-40a2-bc4a-dc856f99c862/ss_026b3c3b.png) | ![admin delete](https://app.devin.ai/attachments/621c2d76-34e1-47f5-b219-1e6690ca5f91/ss_942dc0b8.png) |

## 4. Orders + async messaging — PASS

Placed order for `p1` qty 2 → order card "Laptop x2", total **$2400** (1200×2) with a real orderId (order-service resolved the product through the gateway). Notifications tab then showed matching notification cards — `notification-service` consumed the `OrderCreated` events from RabbitMQ (message text and orderIds match exactly).

| 🟢 Order placed (Laptop x2 = $2400) | 🟢 Notification consumed via RabbitMQ |
|---|---|
| ![order](https://app.devin.ai/attachments/5526be8e-6491-4a44-878b-3623d0ec413c/ss_fe548708.png) | ![notification](https://app.devin.ai/attachments/9cb954f6-bc07-479c-8e4e-c196010cbf94/ss_8875e1e7.png) |

## 5. Fault tolerance (Resilience4j circuit breaker + fallback) — ✅ PASS (after fix)

**Expected (per README & UI):** stop `product-service`, place an order → order still succeeds with a degraded product `name: "UNKNOWN (fallback)"`, `price: 0`, `total: 0`.

**After fix (commit `82210dc` — `spring-boot-starter-aop` added):** I rebuilt order-service (`aspectjweaver-1.9.22.1.jar` now bundled), restarted it, stopped `product-service` (:8082 confirmed down), and placed an order for `p1` via the frontend → **order created with the fallback product: "UNKNOWN (fallback)" x1, total $0**. Confirmed via the gateway too: `POST /api/orders` → **HTTP 200**, body `{"productName":"UNKNOWN (fallback)","total":0.0,...}`. The order-service log shows **zero errors** and the Resilience4j fallback method firing (only possible if the aspect is now woven).

| 🔴 BEFORE fix — HTTP 500 | 🟢 AFTER fix — fallback product, $0 |
|---|---|
| ![500 error](https://app.devin.ai/attachments/92c34c6c-3894-435d-bd11-20439e0818d0/ss_1388534e.png) | ![fallback ok](https://app.devin.ai/attachments/5e56088f-aa97-4830-b4fa-95f381e87323/ss_0b7cbb2f.png) |

Gateway confirmation:
```
$ curl -s -w "\nHTTP %{http_code}\n" localhost:8080/api/orders -X POST -H "Authorization: Bearer $TOKEN" -d '{"productId":"p1","quantity":1}'
{"orderId":"c5428961-...","productId":"p1","productName":"UNKNOWN (fallback)","quantity":1,"total":0.0}
HTTP 200
```

### Original failure & root cause (now resolved)
`order-service` log root cause:
```
java.lang.IllegalArgumentException: Service Instance cannot be null, serviceId: product-service
  at org.springframework.cloud.loadbalancer.blocking.client.BlockingLoadBalancerClient.execute(...)
```
The exception propagated straight to a 500 — the `@CircuitBreaker(fallbackMethod="fallback")` / `@Retry` in `order-service/.../ProductClient.java` **never fired** (no retry delay, no fallback).

Why: the Resilience4j annotations require AspectJ to be woven, but **`org.aspectj:aspectjweaver` (`spring-boot-starter-aop`) is missing from the classpath**. Verified:
- `unzip -l order-service-1.0.0.jar | grep -ci aspectj` → **0**
- No `aspectj` / `spring-boot-starter-aop` dependency in `order-service/pom.xml` or root `pom.xml`
- No Resilience4j aspect initialization in the startup log

Without the AOP aspect, `@CircuitBreaker`/`@Retry` are inert, so any product-service outage surfaces as a raw 500 instead of the taught graceful degradation. This is the demo's headline "Fault Tolerance" lesson, so it should be fixed before merge.

**Suggested fix:** add `spring-boot-starter-aop` (or `org.aspectj:aspectjweaver`) as a dependency of `order-service` (and any other service relying on Resilience4j annotations), rebuild, and re-verify the fallback returns `{"name":"UNKNOWN (fallback)","price":0.0,"degraded":true}`.

## 6. Infra sanity — PASS

- **Eureka** (:8761): all 5 app services registered **UP** (api-gateway, auth-service, notification-service, order-service, product-service).
- **RabbitMQ** (:15672, guest/guest): the `order.notifications` queue exists (classic, durable, running).

| 🟢 Eureka registrations | 🟢 RabbitMQ queue |
|---|---|
| ![eureka](https://app.devin.ai/attachments/586229ea-48bf-4102-a9cd-aa5c37a5bfb4/ss_97af5a85.png) | ![rabbitmq](https://app.devin.ai/attachments/af687c64-0380-48b1-aab3-258c550d10b0/ss_12ef577b.png) |

---

## Notes / caveats
- Zipkin tracing (optional item) was not exercised in the UI; trace IDs are present in service logs (visible in the order-service log excerpts) but I did not open a specific trace in the Zipkin UI.
- Product-service was restarted after the fault-tolerance test, so the environment is currently healthy.
