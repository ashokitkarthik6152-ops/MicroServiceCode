// All calls go through the API gateway (single entry point).
// Derive the gateway host from the page's own host so this works both locally
// (localhost) and on a cloud VM (the VM's public IP/hostname), not just localhost.
const GATEWAY = `${window.location.protocol}//${window.location.hostname}:8080/api`;

let token = localStorage.getItem("token") || null;
let user = JSON.parse(localStorage.getItem("user") || "null");

// ---- tab switching ----
document.querySelectorAll("#tabs button").forEach((btn) => {
  btn.addEventListener("click", () => {
    document.querySelectorAll("#tabs button").forEach((b) => b.classList.remove("active"));
    document.querySelectorAll(".tab").forEach((t) => t.classList.remove("active"));
    btn.classList.add("active");
    document.getElementById(btn.dataset.tab).classList.add("active");
  });
});

// ---- helpers ----
function authHeaders(extra = {}) {
  const h = { "Content-Type": "application/json", ...extra };
  if (token) h["Authorization"] = "Bearer " + token;
  return h;
}
function show(id, data, isError = false) {
  const el = document.getElementById(id);
  el.textContent = typeof data === "string" ? data : JSON.stringify(data, null, 2);
  el.className = "output" + (isError ? " err" : "");
}
function renderSession() {
  const w = document.getElementById("whoami");
  const btn = document.getElementById("logoutBtn");
  if (user) {
    w.textContent = `Logged in as ${user.username} [${user.roles.join(", ")}]`;
    btn.hidden = false;
  } else {
    w.textContent = "Not logged in";
    btn.hidden = true;
  }
}
async function api(path, options = {}) {
  const res = await fetch(GATEWAY + path, options);
  const text = await res.text();
  let body;
  try { body = text ? JSON.parse(text) : null; } catch { body = text; }
  return { ok: res.ok, status: res.status, body };
}

// ---- login ----
function fillLogin(u, p) {
  document.getElementById("username").value = u;
  document.getElementById("password").value = p;
}
document.getElementById("loginForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const username = document.getElementById("username").value;
  const password = document.getElementById("password").value;
  const r = await api("/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username, password }),
  });
  if (r.ok) {
    token = r.body.token;
    user = { username: r.body.username, roles: r.body.roles };
    localStorage.setItem("token", token);
    localStorage.setItem("user", JSON.stringify(user));
    renderSession();
    show("loginOut", { message: "Login OK. JWT stored.", ...r.body });
  } else {
    show("loginOut", r.body || ("HTTP " + r.status), true);
  }
});
document.getElementById("logoutBtn").addEventListener("click", () => {
  token = null; user = null;
  localStorage.removeItem("token"); localStorage.removeItem("user");
  renderSession();
});

// ---- products ----
async function loadProducts() {
  const r = await api("/products", { headers: authHeaders() });
  if (r.ok) {
    const list = document.getElementById("productList");
    list.innerHTML = r.body.map((p) =>
      `<div class="card"><h4>${p.name}</h4><p>id: <code>${p.id}</code></p><p>price: $${p.price}</p>
       <button onclick="deleteProduct('${p.id}')">Delete (admin)</button></div>`).join("");
    show("productOut", `Loaded ${r.body.length} products`);
  } else {
    show("productOut", r.body || ("HTTP " + r.status), true);
  }
}
async function createProduct() {
  const name = document.getElementById("pName").value;
  const price = parseFloat(document.getElementById("pPrice").value || "0");
  const r = await api("/products", { method: "POST", headers: authHeaders(), body: JSON.stringify({ name, price }) });
  show("productOut", r.ok ? r.body : (r.status === 403 ? "403 Forbidden — needs ROLE_ADMIN" : r.body), !r.ok);
  if (r.ok) loadProducts();
}
async function deleteProduct(id) {
  const r = await api("/products/" + id, { method: "DELETE", headers: authHeaders() });
  show("productOut", r.ok ? "Deleted " + id : (r.status === 403 ? "403 Forbidden — needs ROLE_ADMIN" : r.body), !r.ok);
  if (r.ok) loadProducts();
}

// ---- orders ----
async function createOrder() {
  const productId = document.getElementById("oProductId").value;
  const quantity = parseInt(document.getElementById("oQty").value || "1", 10);
  const r = await api("/orders", { method: "POST", headers: authHeaders(), body: JSON.stringify({ productId, quantity }) });
  show("orderOut", r.ok ? r.body : r.body, !r.ok);
  if (r.ok) loadOrders();
}
async function loadOrders() {
  const r = await api("/orders", { headers: authHeaders() });
  if (r.ok) {
    document.getElementById("orderList").innerHTML = r.body.map((o) =>
      `<div class="card"><h4>${o.productName} x${o.quantity}</h4><p>order: <code>${o.orderId}</code></p><p>total: $${o.total}</p></div>`).join("");
    show("orderOut", `Loaded ${r.body.length} orders`);
  } else {
    show("orderOut", r.body || ("HTTP " + r.status), true);
  }
}

// ---- notifications ----
async function loadNotifications() {
  const r = await api("/notifications", { headers: authHeaders() });
  if (r.ok) {
    document.getElementById("notifList").innerHTML = r.body.map((n) =>
      `<div class="card"><p>${n.message}</p><p class="hint">${n.at}</p></div>`).join("") || "<p class='hint'>No notifications yet.</p>";
    show("notifOut", `Loaded ${r.body.length} notifications`);
  } else {
    show("notifOut", r.body || ("HTTP " + r.status), true);
  }
}

renderSession();
