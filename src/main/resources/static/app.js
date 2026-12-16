const state = {
    parts: [],
    compatibilities: [],
    orders: [],
    customers: [],
    adminSummary: null,
    cart: new Map(),
    user: null,
    csrfToken: "",
    view: "overview",
    filters: { search: "", category: "", stock: "" },
    toastTimer: null
};

const $ = (selector) => document.querySelector(selector);
const money = (value) => new Intl.NumberFormat("en-US", {
    style: "currency", currency: "USD", maximumFractionDigits: 2
}).format(Number(value || 0));
const escapeHtml = (value) => String(value ?? "").replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
})[character]);
const partColors = ["", "blue", "amber", "mint", "rose"];
const partSymbols = ["▧", "◈", "⌁", "⌘", "▤"];
const orderStatuses = ["NEW", "CONFIRMED", "READY", "COMPLETED", "CANCELLED"];

async function api(url, options = {}) {
    const method = (options.method || "GET").toUpperCase();
    const headers = { "Content-Type": "application/json", ...options.headers };
    if (!["GET", "HEAD", "OPTIONS"].includes(method) && state.csrfToken) {
        headers["X-XSRF-TOKEN"] = state.csrfToken;
    }
    const response = await fetch(url, { ...options, method, headers, credentials: "same-origin" });
    if (!response.ok) {
        let message = `Request failed (${response.status})`;
        try {
            const body = await response.json();
            message = body.detail || body.message || body.error || message;
        } catch (error) {
            if (!(error instanceof SyntaxError)) throw error;
        }
        throw new Error(message);
    }
    if (response.status === 204) return null;
    const body = await response.text();
    return body.trim() ? JSON.parse(body) : null;
}

function renderRecentOrders() {
    const orders = state.orders.slice(0, 5);
    $("#admin-recent-orders").innerHTML = orders.map((order) => {
        const items = order.items.map((item) => `${escapeHtml(item.partName)} × ${item.quantity}`).join(", ");
        return `<tr><td class="price-cell">#${order.id}</td><td><span class="part-details"><strong>${escapeHtml(order.customerName)}</strong><span>${escapeHtml(order.customerEmail)}</span></span></td><td>${formatDate(order.createdAt)}</td><td class="order-lines">${items}</td><td class="price-cell">${money(order.total)}</td><td><span class="status-badge ${order.status === "NEW" ? "low-stock" : order.status === "CANCELLED" ? "out-stock" : "in-stock"}">${statusLabel(order.status)}</span></td></tr>`;
    }).join("");
    $("#admin-orders-empty").classList.toggle("hidden", orders.length > 0);
    $("#admin-orders-count").textContent = `${state.orders.length} order(s)`;
}

async function refreshCsrf() {
    const result = await api("/api/auth/csrf");
    state.csrfToken = result.token;
}

function isAdmin() {
    return state.user?.role === "ADMIN";
}

function stockStatus(part) {
    if (part.quantity === 0) return { text: "Out of stock", className: "out-stock", bar: "out" };
    if (part.quantity <= part.reorderLevel) return { text: "Low stock", className: "low-stock", bar: "low" };
    return { text: "In stock", className: "in-stock", bar: "" };
}

function stockCell(part) {
    const status = stockStatus(part);
    const percentage = Math.min(100, Math.max(4, part.quantity / Math.max(part.reorderLevel * 2, 1) * 100));
    return `<td class="stock-cell"><span class="stock-count">${part.quantity} <span class="status-badge ${status.className}">${status.text}</span></span><div class="stock-track"><span class="${status.bar}" style="width:${percentage}%"></span></div></td>`;
}

function rowActions(part) {
    if (isAdmin()) {
        return `<div class="row-actions"><button class="row-action" data-edit-part="${part.id}">Edit</button><button class="row-action delete" data-delete-part="${part.id}">Delete</button></div>`;
    }
    if (state.user?.role === "CUSTOMER") {
        return `<div class="row-actions"><button class="row-action order-action" data-add-cart="${part.id}" ${part.quantity < 1 ? "disabled" : ""}>${part.quantity < 1 ? "Unavailable" : "Add to cart"}</button></div>`;
    }
    return `<div class="row-actions"><button class="row-action" data-signin-order>Sign in to order</button></div>`;
}

function partRow(part, index, actions = true) {
    const color = partColors[index % partColors.length];
    const symbol = partSymbols[index % partSymbols.length];
    return `<tr>
        <td><div class="part-cell"><span class="part-icon ${color}">${symbol}</span><span class="part-details"><strong>${escapeHtml(part.name)}</strong><span>${escapeHtml(part.sku)}</span></span></div></td>
        <td><span class="category-pill">${escapeHtml(part.category)}</span></td>
        <td>${escapeHtml(part.brand)}</td>
        ${stockCell(part)}
        <td class="price-cell">${money(part.unitPrice)}</td>
        <td class="location-cell">${escapeHtml(part.shelfLocation || "—")}</td>
        <td>${actions ? rowActions(part) : ""}</td>
    </tr>`;
}

function renderPartTables() {
    const filtered = state.parts.filter((part) => {
        const search = state.filters.search.toLowerCase();
        const matchesSearch = !search || [part.name, part.sku, part.brand, part.category]
            .some((value) => String(value || "").toLowerCase().includes(search));
        const matchesCategory = !state.filters.category || part.category === state.filters.category;
        const matchesStock = !state.filters.stock
            || (state.filters.stock === "low" && part.quantity > 0 && part.quantity <= part.reorderLevel)
            || (state.filters.stock === "out" && part.quantity === 0)
            || (state.filters.stock === "healthy" && part.quantity > part.reorderLevel);
        return matchesSearch && matchesCategory && matchesStock;
    });
    const overviewParts = filtered.slice(0, 5);
    $("#overview-parts").innerHTML = overviewParts.map((part, index) => partRow(part, index, state.user?.role === "CUSTOMER")).join("");
    $("#inventory-parts").innerHTML = filtered.map((part, index) => partRow(part, index)).join("");
    $("#overview-empty").classList.toggle("hidden", overviewParts.length > 0);
    $("#inventory-empty").classList.toggle("hidden", filtered.length > 0);
    $("#overview-count").textContent = `Showing ${overviewParts.length} of ${state.parts.length} parts`;
    $("#inventory-count").textContent = `Showing ${filtered.length} of ${state.parts.length} parts`;
    $("#inventory-heading-count").textContent = state.parts.length;
    $("#nav-part-count").textContent = state.parts.length;
}

function renderDashboard(dashboard, adminSummary) {
    if (!dashboard) return;
    $("#stat-parts").textContent = dashboard.totalParts.toLocaleString();
    $("#stat-units").textContent = dashboard.totalUnits.toLocaleString();
    $("#stat-low").textContent = dashboard.lowStock.toLocaleString();
    $("#stat-value").textContent = money(dashboard.inventoryValue);
    $("#stat-customers").textContent = Number(adminSummary?.customers || 0).toLocaleString();
    $("#stat-orders").textContent = Number(adminSummary?.orders || 0).toLocaleString();
    $("#stat-new-orders").textContent = Number(adminSummary?.newOrders || 0).toLocaleString();
    $("#low-stock-caption").textContent = dashboard.lowStock === 1
        ? "Part needs a stock check" : "Parts at or below reorder level";
}

function renderAttention() {
    const attention = state.parts.filter((part) => part.quantity <= part.reorderLevel)
        .sort((a, b) => a.quantity - b.quantity);
    $("#attention-count").textContent = attention.length;
    $("#attention-list").innerHTML = attention.length
        ? attention.slice(0, 4).map((part) => `<div class="attention-item ${part.quantity === 0 ? "out" : ""}">
            <span class="attention-indicator"></span><span class="attention-info"><strong>${escapeHtml(part.name)}</strong><span>${escapeHtml(part.sku)} · ${escapeHtml(part.brand)}</span></span>
            <span class="attention-qty">${part.quantity === 0 ? "Out of stock" : `${part.quantity} left`}</span></div>`).join("")
        : `<div class="empty-state">All parts are above their reorder levels.</div>`;
}

function renderCompatibilities() {
    const search = $("#fitment-search").value.trim().toLowerCase();
    const filtered = state.compatibilities.filter((item) => [item.make, item.model, item.partName, item.sku]
        .some((value) => String(value || "").toLowerCase().includes(search)));
    $("#fitment-rows").innerHTML = filtered.map((item) => `<tr>
        <td><div class="compat-vehicle"><span class="vehicle-icon">⌁</span><span><strong>${escapeHtml(item.make)} ${escapeHtml(item.model)}</strong><small>Vehicle application</small></span></div></td>
        <td>${item.yearFrom}–${item.yearTo}</td><td>${escapeHtml(item.engine || "—")}</td>
        <td>${escapeHtml(item.partName)}</td><td><span class="category-pill">${escapeHtml(item.sku)}</span></td>
        <td>${isAdmin() ? `<div class="row-actions"><button class="row-action delete" data-delete-fitment="${item.id}">Remove</button></div>` : ""}</td>
    </tr>`).join("");
    $("#fitment-empty").classList.toggle("hidden", filtered.length > 0);
    $("#fitment-count").textContent = `Showing ${filtered.length} of ${state.compatibilities.length} fitments`;
    $("#fitment-heading-count").textContent = state.compatibilities.length;
    const recent = [...state.compatibilities].reverse().slice(0, 3);
    $("#recent-fitments").innerHTML = recent.length
        ? recent.map((item) => `<div class="fitment-item"><span class="vehicle-icon">⌁</span><span class="fitment-info"><strong>${escapeHtml(item.make)} ${escapeHtml(item.model)}</strong><span>${item.yearFrom}–${item.yearTo} · ${escapeHtml(item.engine || "All engines")}</span></span><span class="fitment-part">${escapeHtml(item.partName)}</span></div>`).join("")
        : `<div class="empty-state">Add a vehicle fitment to get started.</div>`;
}

function renderCategories() {
    const select = $("#category-filter");
    const selected = state.filters.category;
    const categories = [...new Set(state.parts.map((part) => part.category))]
        .sort((a, b) => a.localeCompare(b));
    select.innerHTML = `<option value="">All categories</option>${categories.map((category) =>
        `<option value="${escapeHtml(category)}">${escapeHtml(category)}</option>`).join("")}`;
    select.value = selected;
}

function renderPartOptions(selectedId = "") {
    const select = $("#fitment-part-select");
    const previousValue = selectedId || select.value;
    select.innerHTML = `<option value="">Choose a part...</option>${state.parts.map((part) =>
        `<option value="${part.id}">${escapeHtml(part.name)} · ${escapeHtml(part.sku)}</option>`).join("")}`;
    select.value = previousValue;
}

function renderAccess() {
    const admin = isAdmin();
    const customer = state.user?.role === "CUSTOMER";
    document.querySelectorAll("[data-admin-only]").forEach((element) => element.classList.toggle("hidden", !admin));
    document.querySelectorAll("[data-auth-only]").forEach((element) => element.classList.toggle("hidden", !state.user));
    $("#cart-open-button").classList.toggle("hidden", !customer);
    $("#auth-open-button").classList.toggle("hidden", Boolean(state.user));
    $("#top-avatar").classList.toggle("hidden", !state.user);
    $("#signout-button").classList.toggle("hidden", !state.user);
    $("#orders-nav-label").textContent = admin ? "All orders" : "My orders";
    $("#profile-name").textContent = state.user?.name || "Welcome";
    $("#profile-role").textContent = admin ? "Administrator" : customer ? "Customer account" : "Browse as a guest";
    const initials = state.user?.name?.trim().split(/\s+/).slice(0, 2).map((name) => name[0]).join("").toUpperCase() || "?";
    $("#profile-avatar").textContent = initials;
    $("#top-avatar").textContent = initials;
    $("#overview-eyebrow").textContent = admin ? "YOUR BUSINESS AT A GLANCE" : "PARTS FOR EVERY JOURNEY";
    $("#overview-title").innerHTML = admin
        ? `Good to see you, ${escapeHtml(state.user.name.split(/\s+/)[0])} <span class="wave">✦</span>`
        : `Find the right part <span class="wave">✦</span>`;
    $("#overview-subtitle").textContent = admin
        ? "Here’s what’s happening with your parts inventory today."
        : "Explore our catalog and find parts that fit your vehicle.";
    $("#inventory-subtitle").textContent = admin
        ? "Manage parts, stock levels, and storage locations."
        : "Browse available parts, prices, and stock levels.";
    $("#overview-lower").classList.toggle("hidden", !admin);
    $("#admin-orders-card").classList.toggle("hidden", !admin);
    renderPartTables();
    renderCompatibilities();
    renderCart();
}

async function refresh() {
    try {
        const [parts, compatibilities] = await Promise.all([
            api("/api/parts"), api("/api/compatibility")
        ]);
        state.parts = parts;
        state.compatibilities = compatibilities;
        if (isAdmin()) {
            const [dashboard, summary, orders] = await Promise.all([
                api("/api/dashboard"), api("/api/admin/summary"), api("/api/orders")
            ]);
            state.adminSummary = summary;
            state.orders = orders;
            renderDashboard(dashboard, summary);
            renderRecentOrders();
        }
        renderPartTables();
        renderAttention();
        renderCompatibilities();
        renderCategories();
        renderPartOptions();
        renderCart();
    } catch (error) {
        showToast(`Could not load inventory: ${error.message}`, true);
    }
}

function showToast(message, isError = false) {
    const toast = $("#toast");
    toast.textContent = message;
    toast.classList.toggle("error", isError);
    toast.classList.add("show");
    window.clearTimeout(state.toastTimer);
    state.toastTimer = window.setTimeout(() => toast.classList.remove("show"), 3200);
}

async function setView(view) {
    state.view = view;
    document.querySelectorAll(".view-panel").forEach((panel) => panel.classList.add("hidden"));
    $(`#${view}-view`).classList.remove("hidden");
    document.querySelectorAll(".nav-link").forEach((link) => link.classList.toggle("active", link.dataset.view === view));
    const labels = { overview: "Overview", inventory: "Inventory", compatibility: "Compatibility", orders: isAdmin() ? "All orders" : "My orders", customers: "Customers" };
    $("#breadcrumb-current").textContent = labels[view];
    if (view === "orders") await loadOrders();
    if (view === "customers") await loadCustomers();
}

function openPartDialog(part = null) {
    const form = $("#part-form");
    form.reset();
    $("#part-form-error").classList.add("hidden");
    $("#part-id").value = part?.id || "";
    $("#part-dialog-title").textContent = part ? "Edit part" : "Add a part";
    $("#part-submit-button").textContent = part ? "Save changes" : "Save part";
    if (part) {
        for (const [key, value] of Object.entries(part)) {
            const field = form.elements.namedItem(key);
            if (field && key !== "id") field.value = value ?? "";
        }
    }
    $("#part-dialog").showModal();
}

function showFormError(element, message) {
    element.textContent = message;
    element.classList.remove("hidden");
}

function closeDialog(id) {
    $(`#${id}`).close();
}

async function submitPart(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const id = $("#part-id").value;
    const button = $("#part-submit-button");
    const error = $("#part-form-error");
    error.classList.add("hidden");
    button.disabled = true;
    try {
        const payload = Object.fromEntries(new FormData(form).entries());
        delete payload.id;
        payload.quantity = Number(payload.quantity);
        payload.reorderLevel = Number(payload.reorderLevel);
        payload.unitPrice = Number(payload.unitPrice);
        await api(id ? `/api/parts/${id}` : "/api/parts", {
            method: id ? "PUT" : "POST", body: JSON.stringify(payload)
        });
        closeDialog("part-dialog");
        showToast(id ? "Part updated successfully." : "Part added to your inventory.");
        await refresh();
    } catch (submitError) {
        showFormError(error, submitError.message);
    } finally {
        button.disabled = false;
    }
}

async function submitFitment(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const error = $("#fitment-form-error");
    error.classList.add("hidden");
    try {
        const payload = Object.fromEntries(new FormData(form).entries());
        payload.yearFrom = Number(payload.yearFrom);
        payload.yearTo = Number(payload.yearTo);
        await api(`/api/parts/${payload.partId}/compatibility`, {
            method: "POST", body: JSON.stringify(payload)
        });
        closeDialog("fitment-dialog");
        showToast("Vehicle compatibility added.");
        await refresh();
    } catch (submitError) {
        showFormError(error, submitError.message);
    }
}

function setAuthMode(mode) {
    const registering = mode === "register";
    const administrator = mode === "admin";
    $("#login-form").classList.toggle("hidden", registering);
    $("#register-form").classList.toggle("hidden", !registering);
    document.querySelectorAll(".auth-tab").forEach((tab) => tab.classList.toggle("active",
        tab.dataset.authMode === mode || (mode === "login" && tab.dataset.authMode === "customer")));
    $("#login-role").value = administrator ? "ADMIN" : "CUSTOMER";
    $("#auth-title").textContent = registering ? "Create your account"
        : administrator ? "Administrator sign in" : "Welcome back";
    $("#auth-subtitle").textContent = registering
        ? "Create a customer account to place and track orders."
        : administrator ? "Sign in with your configured administrator account."
            : "Sign in to order parts and track your purchases.";
    $("#login-submit-button").textContent = administrator ? "Sign in as administrator" : "Sign in";
}

async function submitLogin(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const error = $("#login-error");
    error.classList.add("hidden");
    try {
        const payload = Object.fromEntries(new FormData(form).entries());
        state.user = await api("/api/auth/login", { method: "POST", body: JSON.stringify(payload) });
        state.csrfToken = "";
        await refreshCsrf();
        form.reset();
        closeDialog("auth-dialog");
        renderAccess();
        showToast(`Welcome, ${state.user.name.split(/\s+/)[0]}!`);
        await refresh();
    } catch (loginError) {
        showFormError(error, loginError.message);
    }
}

async function submitRegistration(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const error = $("#register-error");
    error.classList.add("hidden");
    try {
        const payload = Object.fromEntries(new FormData(form).entries());
        await api("/api/auth/register", { method: "POST", body: JSON.stringify(payload) });
        const loginPayload = { email: payload.email, password: payload.password };
        state.user = await api("/api/auth/login", { method: "POST", body: JSON.stringify(loginPayload) });
        state.csrfToken = "";
        await refreshCsrf();
        form.reset();
        closeDialog("auth-dialog");
        renderAccess();
        showToast("Your customer account is ready.");
        await refresh();
    } catch (registrationError) {
        showFormError(error, registrationError.message);
    }
}

async function signOut() {
    try {
        await refreshCsrf();
        await api("/api/auth/logout", { method: "POST" });
        state.user = null;
        state.cart.clear();
        state.csrfToken = "";
        renderAccess();
        setView("overview");
        await refreshCsrf();
        await refresh();
        setAuthMode("login");
        $("#auth-dialog").showModal();
        showToast("You have signed out.");
    } catch (error) {
        showToast(`Could not sign out: ${error.message}`, true);
    }
}

function renderCart() {
    const cartEntries = [...state.cart.entries()];
    const count = cartEntries.reduce((sum, [, quantity]) => sum + quantity, 0);
    $("#cart-count").textContent = count;
    $("#cart-items").innerHTML = cartEntries.length
        ? cartEntries.map(([id, quantity]) => {
            const part = state.parts.find((item) => item.id === id);
            if (!part) return "";
            return `<div class="cart-item"><div><strong>${escapeHtml(part.name)}</strong><span>${escapeHtml(part.sku)} · ${money(part.unitPrice)} each</span></div><div class="quantity-control"><button data-cart-change="${id}" data-delta="-1" aria-label="Remove one">−</button><span>${quantity}</span><button data-cart-change="${id}" data-delta="1" aria-label="Add one">+</button></div><strong>${money(part.unitPrice * quantity)}</strong></div>`;
        }).join("")
        : `<div class="empty-state">Your cart is empty. Add a part from the inventory.</div>`;
    const total = cartEntries.reduce((sum, [id, quantity]) => {
        const part = state.parts.find((item) => item.id === id);
        return sum + (part ? part.unitPrice * quantity : 0);
    }, 0);
    $("#cart-total").textContent = money(total);
    $("#checkout-button").disabled = count === 0;
}

function addToCart(partId) {
    const part = state.parts.find((item) => item.id === partId);
    if (!part || part.quantity === 0) {
        showToast("This part is currently out of stock.", true);
        return;
    }
    const requested = (state.cart.get(partId) || 0) + 1;
    if (requested > part.quantity) {
        showToast(`Only ${part.quantity} unit(s) are currently available.`, true);
        return;
    }
    state.cart.set(partId, requested);
    renderCart();
    showToast(`${part.name} added to your cart.`);
}

async function checkout() {
    const error = $("#cart-error");
    error.classList.add("hidden");
    const items = [...state.cart.entries()].map(([partId, quantity]) => ({ partId, quantity }));
    try {
        await api("/api/orders", { method: "POST", body: JSON.stringify({ items }) });
        state.cart.clear();
        renderCart();
        closeDialog("cart-dialog");
        showToast("Your order has been placed.");
        await refresh();
        await setView("orders");
    } catch (checkoutError) {
        showFormError(error, checkoutError.message);
    }
}

function formatDate(value) {
    return new Intl.DateTimeFormat("en", { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

function statusLabel(status) {
    return ({ NEW: "New", CONFIRMED: "Confirmed", READY: "Ready for pickup", COMPLETED: "Completed", CANCELLED: "Cancelled" })[status] || status;
}

async function loadOrders() {
    try {
        state.orders = await api("/api/orders");
        renderOrders();
    } catch (error) {
        showToast(`Could not load orders: ${error.message}`, true);
    }
}

function renderOrders() {
    const admin = isAdmin();
    $("#orders-title").textContent = admin ? "All orders" : "My orders";
    $("#orders-subtitle").textContent = admin
        ? "Review customer orders and update their fulfilment status."
        : "Track the status and details of your spare-parts orders.";
    $("#orders-card-subtitle").textContent = admin
        ? "Orders placed by registered customers."
        : "Your recent orders appear here.";
    $("#orders-head").innerHTML = `<tr><th>ORDER</th>${admin ? "<th>CUSTOMER</th>" : ""}<th>DATE</th><th>ITEMS</th><th>TOTAL</th><th>STATUS</th>${admin ? "<th>UPDATE</th>" : ""}</tr>`;
    $("#orders-rows").innerHTML = state.orders.map((order) => {
        const items = order.items.map((item) => `${escapeHtml(item.partName)} × ${item.quantity}`).join("<br>");
        const status = admin && !["COMPLETED", "CANCELLED"].includes(order.status)
            ? `<span class="status-badge ${order.status === "NEW" ? "low-stock" : "in-stock"}">${statusLabel(order.status)}</span>`
            : `<span class="status-badge ${order.status === "CANCELLED" ? "out-stock" : "in-stock"}">${statusLabel(order.status)}</span>`;
        const validNextStatuses = ({
            NEW: ["CONFIRMED", "CANCELLED"],
            CONFIRMED: ["READY", "CANCELLED"],
            READY: ["COMPLETED", "CANCELLED"],
            COMPLETED: [],
            CANCELLED: []
        })[order.status] || [];
        const options = [order.status, ...validNextStatuses].map((value) => `<option value="${value}" ${order.status === value ? "selected" : ""}>${statusLabel(value)}</option>`).join("");
        return `<tr><td class="price-cell">#${order.id}</td>${admin ? `<td><span class="part-details"><strong>${escapeHtml(order.customerName)}</strong><span>${escapeHtml(order.customerEmail)}</span></span></td>` : ""}<td>${formatDate(order.createdAt)}</td><td class="order-lines">${items}</td><td class="price-cell">${money(order.total)}</td><td>${status}</td>${admin ? `<td><select class="select-filter order-status-select" data-order-status="${order.id}" ${["COMPLETED", "CANCELLED"].includes(order.status) ? "disabled" : ""}>${options}</select></td>` : ""}</tr>`;
    }).join("");
    $("#orders-empty").classList.toggle("hidden", state.orders.length > 0);
    $("#orders-heading-count").textContent = state.orders.length;
    $("#orders-count").textContent = `${state.orders.length} order(s)`;
}

async function loadCustomers() {
    try {
        state.customers = await api("/api/admin/customers");
        $("#customers-rows").innerHTML = state.customers.map((customer) => {
            const initials = customer.name.trim().split(/\s+/).slice(0, 2).map((value) => value[0]).join("").toUpperCase();
            return `<tr><td><div class="customer-cell"><span class="avatar">${escapeHtml(initials)}</span><strong>${escapeHtml(customer.name)}</strong></div></td><td>${escapeHtml(customer.email)}</td><td>${formatDate(customer.createdAt)}</td><td>${customer.orderCount} order(s)</td></tr>`;
        }).join("");
        $("#customers-empty").classList.toggle("hidden", state.customers.length > 0);
        $("#customers-heading-count").textContent = state.customers.length;
        $("#customers-count").textContent = `${state.customers.length} registered customer(s)`;
    } catch (error) {
        showToast(`Could not load customers: ${error.message}`, true);
    }
}

async function updateOrderStatus(event) {
    const select = event.target.closest("[data-order-status]");
    if (!select) return;
    const orderId = Number(select.dataset.orderStatus);
    const order = state.orders.find((item) => item.id === orderId);
    if (!order) return;
    try {
        await api(`/api/admin/orders/${orderId}`, {
            method: "PATCH", body: JSON.stringify({ status: select.value })
        });
        showToast(`Order #${orderId} updated.`);
        await loadOrders();
        await refresh();
    } catch (error) {
        showToast(error.message, true);
        await loadOrders();
    }
}

async function handleTableAction(event) {
    const editButton = event.target.closest("[data-edit-part]");
    const deleteButton = event.target.closest("[data-delete-part]");
    const deleteFitmentButton = event.target.closest("[data-delete-fitment]");
    const addCartButton = event.target.closest("[data-add-cart]");
    const changeCartButton = event.target.closest("[data-cart-change]");
    if (editButton) {
        const part = state.parts.find((item) => item.id === Number(editButton.dataset.editPart));
        if (part) openPartDialog(part);
    }
    if (deleteButton) {
        const part = state.parts.find((item) => item.id === Number(deleteButton.dataset.deletePart));
        if (!part || !window.confirm(`Delete "${part.name}"? This cannot be undone.`)) return;
        try {
            await api(`/api/parts/${part.id}`, { method: "DELETE" });
            showToast("Part deleted.");
            await refresh();
        } catch (error) {
            showToast(error.message, true);
        }
    }
    if (deleteFitmentButton) {
        const fitment = state.compatibilities.find((item) => item.id === Number(deleteFitmentButton.dataset.deleteFitment));
        if (!fitment || !window.confirm(`Remove ${fitment.make} ${fitment.model} compatibility?`)) return;
        try {
            await api(`/api/compatibility/${fitment.id}`, { method: "DELETE" });
            showToast("Vehicle compatibility removed.");
            await refresh();
        } catch (error) {
            showToast(error.message, true);
        }
    }
    if (addCartButton) addToCart(Number(addCartButton.dataset.addCart));
    if (event.target.closest("[data-signin-order]")) {
        setAuthMode("login");
        $("#auth-dialog").showModal();
    }
    if (changeCartButton) {
        const id = Number(changeCartButton.dataset.cartChange);
        const quantity = (state.cart.get(id) || 0) + Number(changeCartButton.dataset.delta);
        const part = state.parts.find((item) => item.id === id);
        if (quantity <= 0) state.cart.delete(id);
        else if (part && quantity <= part.quantity) state.cart.set(id, quantity);
        else showToast(`Only ${part?.quantity || 0} unit(s) are available.`, true);
        renderCart();
    }
}

function setTheme(theme) {
    document.documentElement.dataset.theme = theme;
    localStorage.setItem("partsdesk-theme", theme);
    const dark = theme === "dark";
    $("#theme-symbol").textContent = dark ? "☀" : "☾";
    $("#theme-toggle").setAttribute("aria-label", dark ? "Switch to light theme" : "Switch to dark theme");
    $("#theme-toggle").title = dark ? "Switch to light theme" : "Switch to dark theme";
}

async function initializeUser() {
    await refreshCsrf();
    state.user = await api("/api/auth/me");
    if (!state.user.authenticated) state.user = null;
}

async function init() {
    $("#today-label").textContent = new Intl.DateTimeFormat("en-US", {
        weekday: "short", month: "short", day: "numeric"
    }).format(new Date());
    setTheme(localStorage.getItem("partsdesk-theme") || "light");
    document.querySelectorAll(".nav-link").forEach((link) => link.addEventListener("click", () => setView(link.dataset.view)));
    document.querySelectorAll("[data-go]").forEach((button) => button.addEventListener("click", () => setView(button.dataset.go)));
    $("#add-part-button").addEventListener("click", () => openPartDialog());
    $("#inventory-add-button").addEventListener("click", () => openPartDialog());
    $("#add-fitment-button").addEventListener("click", () => {
        renderPartOptions();
        $("#fitment-form").reset();
        $("#fitment-form-error").classList.add("hidden");
        $("#fitment-dialog").showModal();
    });
    document.querySelectorAll("[data-close]").forEach((button) => button.addEventListener("click", () => closeDialog(button.dataset.close)));
    document.querySelectorAll("[data-auth-mode]").forEach((button) => button.addEventListener("click", () => setAuthMode(button.dataset.authMode)));
    $("#part-form").addEventListener("submit", submitPart);
    $("#fitment-form").addEventListener("submit", submitFitment);
    $("#login-form").addEventListener("submit", submitLogin);
    $("#register-form").addEventListener("submit", submitRegistration);
    $("#signout-button").addEventListener("click", signOut);
    $("#auth-open-button").addEventListener("click", () => {
        setAuthMode("customer");
        $("#auth-dialog").showModal();
    });
    $("#cart-open-button").addEventListener("click", () => {
        $("#cart-error").classList.add("hidden");
        renderCart();
        $("#cart-dialog").showModal();
    });
    $("#checkout-button").addEventListener("click", checkout);
    $("#theme-toggle").addEventListener("click", () => setTheme(document.documentElement.dataset.theme === "dark" ? "light" : "dark"));
    $("#overview-search").addEventListener("input", (event) => {
        state.filters.search = event.target.value.trim();
        $("#inventory-search").value = event.target.value;
        renderPartTables();
    });
    $("#inventory-search").addEventListener("input", (event) => {
        state.filters.search = event.target.value.trim();
        $("#overview-search").value = event.target.value;
        renderPartTables();
    });
    $("#category-filter").addEventListener("change", (event) => {
        state.filters.category = event.target.value;
        renderPartTables();
    });
    $("#stock-filter").addEventListener("change", (event) => {
        state.filters.stock = event.target.value;
        $("#overview-filter").classList.toggle("filtered", Boolean(event.target.value));
        renderPartTables();
    });
    $("#overview-filter").addEventListener("click", () => {
        setView("inventory");
        $("#stock-filter").focus();
    });
    $("#fitment-search").addEventListener("input", renderCompatibilities);
    $("#orders-rows").addEventListener("change", updateOrderStatus);
    document.body.addEventListener("click", handleTableAction);
    try {
        await initializeUser();
    } catch (error) {
        showToast(`Could not initialize account security: ${error.message}`, true);
    }
    renderAccess();
    await refresh();
}

document.addEventListener("DOMContentLoaded", init);
