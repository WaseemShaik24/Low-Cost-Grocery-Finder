const API_BASE = '';

function getToken() {
    return localStorage.getItem('lgf_token');
}

function getUser() {
    try {
        const raw = localStorage.getItem('lgf_user');
        return raw ? JSON.parse(raw) : null;
    } catch {
        return null;
    }
}

function isLoggedIn() {
    return Boolean(getToken() && getUser());
}

function isAdmin() {
    const u = getUser();
    return Boolean(u && Array.isArray(u.roles) && u.roles.includes('ROLE_ADMIN'));
}

function saveAuth(authData) {
    if (authData?.token) localStorage.setItem('lgf_token', authData.token);
    if (authData?.user) localStorage.setItem('lgf_user', JSON.stringify(authData.user));
}

function clearAuth() {
    localStorage.removeItem('lgf_token');
    localStorage.removeItem('lgf_user');
}

function logout() {
    clearAuth();
    showToast('Logged out successfully', 'info');
    setTimeout(() => { window.location.href = '/index.html'; }, 400);
}

function requireAuth() {
    if (!isLoggedIn()) {
        window.location.href = '/login.html?redirect=' + encodeURIComponent(window.location.pathname + window.location.search);
        return false;
    }
    return true;
}

function requireAdmin() {
    if (!isLoggedIn()) {
        window.location.href = '/login.html?redirect=' + encodeURIComponent(window.location.pathname);
        return false;
    }
    if (!isAdmin()) {
        showToast('Administrator access required', 'danger');
        setTimeout(() => { window.location.href = '/index.html'; }, 800);
        return false;
    }
    return true;
}

async function api(path, opts = {}) {
    const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) };
    const token = getToken();
    if (token) {
        headers['Authorization'] = 'Bearer ' + token;
    }
    const res = await fetch(API_BASE + path, { ...opts, headers });
    if (res.status === 204) return null;
    let data = null;
    try { data = await res.json(); } catch { data = null; }
    if (!res.ok) {
        if (res.status === 401 && token && !path.startsWith('/api/auth/login')) {
            clearAuth();
        }
        const fieldMsg = data?.fields ? Object.values(data.fields).join(', ') : null;
        throw new Error(fieldMsg || data?.message || data?.error || `Request failed (${res.status})`);
    }
    return data;
}

function escapeHtml(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatPrice(val) {
    if (val == null || isNaN(Number(val))) return '—';
    return '₹' + Number(val).toFixed(2).replace(/\.00$/, '');
}

function renderStars(rating) {
    const r = Number(rating || 0);
    let html = '<span class="star-rating">';
    for (let i = 1; i <= 5; i++) {
        if (r >= i) html += '<i class="bi bi-star-fill"></i>';
        else if (r >= i - 0.5) html += '<i class="bi bi-star-half"></i>';
        else html += '<i class="bi bi-star"></i>';
    }
    html += '</span>';
    return html;
}

function showToast(message, type = 'success') {
    let container = document.getElementById('lgf-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'lgf-toast-container';
        container.className = 'toast-container position-fixed bottom-0 end-0 p-3';
        container.style.zIndex = '1090';
        document.body.appendChild(container);
    }
    const bgMap = {
        success: 'text-bg-success',
        danger: 'text-bg-danger',
        error: 'text-bg-danger',
        warning: 'text-bg-warning',
        info: 'text-bg-primary'
    };
    const cls = bgMap[type] || 'text-bg-dark';
    const el = document.createElement('div');
    el.className = `toast align-items-center ${cls} border-0`;
    el.setAttribute('role', 'alert');
    el.innerHTML = `
      <div class="d-flex">
        <div class="toast-body">${escapeHtml(message)}</div>
        <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button>
      </div>`;
    container.appendChild(el);
    const toast = new bootstrap.Toast(el, { delay: 3500 });
    toast.show();
    el.addEventListener('hidden.bs.toast', () => el.remove());
}

async function addToShoppingList(productId, quantity = 1) {
    if (!isLoggedIn()) {
        showToast('Please log in to save items to your shopping list', 'warning');
        setTimeout(() => { window.location.href = '/login.html?redirect=' + encodeURIComponent(window.location.pathname + window.location.search); }, 700);
        return;
    }
    try {
        const list = await api('/api/shopping-lists/items', {
            method: 'POST',
            body: JSON.stringify({ productId, quantity })
        });
        updateNavCartBadge(list?.totalQuantity || 0);
        showToast('Added to your shopping list', 'success');
    } catch (e) {
        showToast(e.message, 'danger');
    }
}

function updateNavCartBadge(count) {
    const badge = document.getElementById('nav-list-badge');
    if (!badge) return;
    if (count > 0) {
        badge.textContent = count;
        badge.classList.remove('d-none');
    } else {
        badge.classList.add('d-none');
    }
}

async function refreshNavCartBadge() {
    if (!isLoggedIn()) return;
    try {
        const list = await api('/api/shopping-lists');
        updateNavCartBadge(list?.totalQuantity || 0);
    } catch {
        // ignore
    }
}

function renderNavbar(activePage) {
    const user = getUser();
    const admin = isAdmin();
    const navHtml = `
    <nav class="navbar navbar-expand-lg bg-white border-bottom sticky-top shadow-sm">
      <div class="container">
        <a class="navbar-brand d-flex align-items-center gap-2" href="/index.html">
          <span class="bg-success text-white rounded-3 d-inline-flex align-items-center justify-content-center" style="width:36px;height:36px;">
            <i class="bi bi-cart-check-fill"></i>
          </span>
          <span class="navbar-brand-text">LowCost<span class="text-success">Grocery</span></span>
        </a>
        <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#mainNav">
          <span class="navbar-toggler-icon"></span>
        </button>
        <div class="collapse navbar-collapse" id="mainNav">
          <ul class="navbar-nav me-auto mb-2 mb-lg-0">
            <li class="nav-item"><a class="nav-link ${activePage === 'home' ? 'active fw-semibold text-success' : ''}" href="/index.html">Home</a></li>
            <li class="nav-item"><a class="nav-link ${activePage === 'products' ? 'active fw-semibold text-success' : ''}" href="/products.html">Products</a></li>
            <li class="nav-item"><a class="nav-link ${activePage === 'compare' ? 'active fw-semibold text-success' : ''}" href="/compare.html">Compare Prices</a></li>
            <li class="nav-item"><a class="nav-link ${activePage === 'stores' ? 'active fw-semibold text-success' : ''}" href="/stores.html">Stores</a></li>
            <li class="nav-item">
              <a class="nav-link ${activePage === 'shopping-list' ? 'active fw-semibold text-success' : ''}" href="/shopping-list.html">
                Shopping List <span id="nav-list-badge" class="badge rounded-pill bg-success d-none">0</span>
              </a>
            </li>
            <li class="nav-item"><a class="nav-link ${activePage === 'recommendations' ? 'active fw-semibold text-success' : ''}" href="/recommendations.html">Smart Route</a></li>
            ${admin ? `<li class="nav-item"><a class="nav-link ${activePage === 'admin' ? 'active fw-semibold text-danger' : 'text-danger'}" href="/admin.html"><i class="bi bi-shield-lock me-1"></i>Admin</a></li>` : ''}
          </ul>
          <div class="d-flex align-items-center gap-2">
            ${user ? `
              <div class="dropdown">
                <button class="btn btn-outline-success dropdown-toggle btn-sm" type="button" data-bs-toggle="dropdown">
                  <i class="bi bi-person-circle me-1"></i>${escapeHtml(user.fullName)}
                </button>
                <ul class="dropdown-menu dropdown-menu-end">
                  <li><a class="dropdown-item" href="/profile.html"><i class="bi bi-person me-2"></i>My Profile</a></li>
                  <li><a class="dropdown-item" href="/shopping-list.html"><i class="bi bi-basket me-2"></i>Shopping List</a></li>
                  ${admin ? `<li><a class="dropdown-item text-danger" href="/admin.html"><i class="bi bi-speedometer2 me-2"></i>Admin Dashboard</a></li>` : ''}
                  <li><hr class="dropdown-divider"></li>
                  <li><button class="dropdown-item text-danger" onclick="logout()"><i class="bi bi-box-arrow-right me-2"></i>Logout</button></li>
                </ul>
              </div>
            ` : `
              <a href="/login.html" class="btn btn-outline-success btn-sm">Login</a>
              <a href="/register.html" class="btn btn-success btn-sm">Register</a>
            `}
          </div>
        </div>
      </div>
    </nav>`;
    const target = document.getElementById('app-navbar');
    if (target) target.innerHTML = navHtml;
    refreshNavCartBadge();
}

function renderFooter() {
    const footerHtml = `
    <footer class="footer-dark py-5 mt-5">
      <div class="container">
        <div class="row g-4">
          <div class="col-md-4">
            <h5 class="text-white fw-bold mb-3"><i class="bi bi-cart-check-fill text-success me-2"></i>LowCostGrocery India</h5>
            <p class="small">Helping households across India compare live grocery prices by state, city, and 6-digit PIN code.</p>
          </div>
          <div class="col-md-4">
            <h6 class="text-white fw-semibold mb-3">Quick Links</h6>
            <ul class="list-unstyled small d-grid gap-2">
              <li><a href="/products.html">Browse Grocery Products</a></li>
              <li><a href="/compare.html">Pan-India Price Comparison</a></li>
              <li><a href="/stores.html">Store Directory</a></li>
              <li><a href="/shopping-list.html">My Shopping List</a></li>
              <li><a href="/recommendations.html">Single vs Multi-Store Optimizer</a></li>
            </ul>
          </div>
          <div class="col-md-4">
            <h6 class="text-white fw-semibold mb-3">Contact & Support</h6>
            <ul class="list-unstyled small d-grid gap-2">
              <li><i class="bi bi-geo-alt me-2 text-success"></i>Pan-India Grocery Coverage</li>
              <li><i class="bi bi-envelope me-2 text-success"></i>support@lowcostgrocery.in</li>
              <li><i class="bi bi-clock me-2 text-success"></i>Mon - Sun: 7:00 AM - 10:00 PM</li>
            </ul>
          </div>
        </div>
        <hr class="border-secondary my-4">
        <div class="d-flex flex-column flex-sm-row justify-content-between small">
          <span>&copy; 2026 Low Cost Grocery Finder (Smart Grocery Finder Transformation)</span>
          <span>Built with Spring Boot 3, MySQL, Flyway &amp; Bootstrap 5</span>
        </div>
      </div>
    </footer>`;
    const target = document.getElementById('app-footer');
    if (target) target.innerHTML = footerHtml;
}
