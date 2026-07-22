# Test Plan — Microservices Teaching Demo (PR #1)

All UI testing via the frontend at http://localhost:3000. Calls go through gateway :8080/api.
Environment already set up: infra via docker compose, 7 services running & registered with Eureka.

Code references informing plan:
- Auth: `auth-service` issues JWT; gateway `AuthenticationFilter.java:25` open prefixes, verifies JWT else 401.
- Authz: `product-service/ProductController.java:54-58` `requireAdmin` → 403 if roles lack ROLE_ADMIN.
- Orders/fallback: `order-service/ProductClient.java:24-37` `@CircuitBreaker` fallback → name "UNKNOWN (fallback)", price 0.
- Messaging: order publishes OrderCreated; `notification-service/NotificationListener.java:19` `@RabbitListener` consumes.
- Frontend paths: `frontend/index.html` tabs; `frontend/app.js` handlers.

## Test 1 — Authentication (Login tab)
1. Click "user / user123" chip, click Login.
   - PASS: output shows `token` (JWT string), `roles: ["ROLE_USER"]`, header "Logged in as user [ROLE_USER]".
2. Logout, type username `user` / password `wrongpass`, Login.
   - PASS: output shows error (red) with HTTP 401 / unauthorized. FAIL if it logs in.

## Test 2 — Authorization (Products tab), logged in as `user`
1. Products tab → Refresh.
   - PASS: 3 product cards (Laptop, Mechanical Keyboard, 27-inch Monitor); output "Loaded 3 products".
2. Enter name "TestWidget", price 5, click "Create (admin)".
   - PASS: output red "403 Forbidden — needs ROLE_ADMIN"; product list still 3 (no TestWidget).
3. Click "Delete (admin)" on a product card.
   - PASS: output red "403 Forbidden — needs ROLE_ADMIN"; product remains.

## Test 3 — Authorization succeeds as `admin`
1. Login tab → admin/admin123 chip → Login. Header shows [ROLE_ADMIN, ROLE_USER].
2. Products → Create name "TestWidget" price 5.
   - PASS: output shows created product JSON with generated id; list now shows TestWidget card. FAIL if 403.
3. Delete the TestWidget card.
   - PASS: output "Deleted <id>"; card disappears; count back to 3.

## Test 4 — Orders + async messaging (as admin, still logged in)
1. Orders tab → productId `p1`, qty 2 → Place order.
   - PASS: order card "Laptop x2", total $2400 (1200*2), an orderId shown. FAIL if productName UNKNOWN or total 0.
2. Notifications tab → Refresh.
   - PASS: at least one notification card referencing the order (mentions Laptop / orderId). FAIL if empty.
   (Proves order-service→product-service call + RabbitMQ publish + notification-service consume.)

## Test 5 — Fault tolerance / circuit breaker fallback
1. Kill product-service process (shell). Confirm :8082 down.
2. Orders tab → productId `p1`, qty 1 → Place order.
   - PASS: order still created but card shows "UNKNOWN (fallback) x1", total $0. Demonstrates fallback.
   - FAIL if the order request errors out / no order created, or product resolves normally.
3. Restart product-service afterward.

## Supporting evidence (not primary)
- Eureka UI :8761 shows 5 app services registered.
- RabbitMQ UI :15672 (guest/guest) shows `order.notifications` queue.
- Zipkin :9411 trace spanning gateway→order→product (best-effort).
