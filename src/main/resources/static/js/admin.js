let adminProducts = [];
let adminStores = [];
let adminCategories = [];
let adminCities = [];
let adminStates = [];

document.addEventListener('DOMContentLoaded', async () => {
    renderNavbar('admin');
    renderFooter();
    if (!requireAdmin()) return;

    await loadAllAdminData();

    document.getElementById('admin-product-form').addEventListener('submit', saveProduct);
    document.getElementById('admin-store-form').addEventListener('submit', saveStore);
    document.getElementById('admin-price-form').addEventListener('submit', savePrice);
    document.getElementById('admin-cat-form').addEventListener('submit', saveCategory);
    document.getElementById('admin-city-form').addEventListener('submit', saveCity);
    document.getElementById('admin-city-filter').addEventListener('input', renderAdminCities);
});

async function loadAllAdminData() {
    await Promise.all([
        loadStats(),
        loadCategories(),
        loadProducts(),
        loadStores(),
        loadPrices(),
        loadUsers(),
        loadReviews(),
        loadTelemetry()
    ]);
}

async function loadStats() {
    const s = await api('/api/admin/stats');
    const cards = [
        { label: 'Users', val: s.totalUsers, icon: 'bi-people-fill', color: 'primary' },
        { label: 'Products', val: s.totalProducts, icon: 'bi-box-seam-fill', color: 'success' },
        { label: 'Stores', val: s.totalStores, icon: 'bi-shop', color: 'warning' },
        { label: 'Price Records', val: s.totalPriceRecords, icon: 'bi-tags-fill', color: 'info' },
        { label: 'Reviews', val: s.totalReviews, icon: 'bi-star-fill', color: 'danger' }
    ];
    document.getElementById('admin-stats').innerHTML = cards.map(c => `
      <div class="col-6 col-md">
        <div class="card stat-card p-3">
          <div class="d-flex justify-content-between align-items-center">
            <div>
              <div class="small text-muted">${c.label}</div>
              <div class="fs-3 fw-bold">${c.val}</div>
            </div>
            <i class="bi ${c.icon} fs-2 text-${c.color} opacity-75"></i>
          </div>
        </div>
      </div>
    `).join('');
}

async function loadCategories() {
    adminCategories = await api('/api/categories');
    document.getElementById('ap-cat').innerHTML = adminCategories.map(c => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join('');
    document.getElementById('admin-cats-tbody').innerHTML = adminCategories.map(c => `
      <tr>
        <td>${c.id}</td>
        <td class="fw-semibold">${escapeHtml(c.name)}</td>
        <td><code>${escapeHtml(c.slug)}</code></td>
        <td>${c.productCount}</td>
        <td><button onclick="deleteCategory(${c.id})" class="btn btn-sm btn-outline-danger">Delete</button></td>
      </tr>
    `).join('');
}

async function loadProducts() {
    const page = await api('/api/products?size=100&sortBy=id&sortDir=asc');
    adminProducts = page.content || [];
    document.getElementById('apr-product').innerHTML = adminProducts.map(p => `<option value="${p.id}">${escapeHtml(p.name)} (${escapeHtml(p.unitSize || '')})</option>`).join('');
    document.getElementById('admin-products-tbody').innerHTML = adminProducts.map(p => `
      <tr>
        <td>${p.id}</td>
        <td class="fw-semibold">${escapeHtml(p.name)}</td>
        <td>${escapeHtml(p.brand || '')}</td>
        <td>${escapeHtml(p.unitSize || '')}</td>
        <td>${escapeHtml(p.categoryName || '')}</td>
        <td>${p.available ? '<span class="badge bg-success-subtle text-success">Available</span>' : '<span class="badge bg-secondary">Hidden</span>'}</td>
        <td>
          <button onclick="editProduct(${p.id})" class="btn btn-sm btn-outline-primary me-1">Edit</button>
          <button onclick="deleteProduct(${p.id})" class="btn btn-sm btn-outline-danger">Delete</button>
        </td>
      </tr>
    `).join('');
}

async function loadStores() {
    adminStores = await api('/api/stores');
    document.getElementById('apr-store').innerHTML = adminStores.map(s => `<option value="${s.id}">${escapeHtml(s.name)} (${escapeHtml(s.locality)})</option>`).join('');
    document.getElementById('admin-stores-tbody').innerHTML = adminStores.map(s => `
      <tr>
        <td>${s.id}</td>
        <td class="fw-semibold">${escapeHtml(s.name)}</td>
        <td>${escapeHtml(s.locality)}</td>
        <td>(${s.xCoordinate}, ${s.yCoordinate})</td>
        <td>${s.active ? '<span class="badge bg-success-subtle text-success">Active</span>' : '<span class="badge bg-secondary">Inactive</span>'}</td>
        <td>
          <button onclick="editStore(${s.id})" class="btn btn-sm btn-outline-primary me-1">Edit</button>
          <button onclick="deleteStore(${s.id})" class="btn btn-sm btn-outline-danger">Delete</button>
        </td>
      </tr>
    `).join('');
}

async function loadPrices() {
    const prices = await api('/api/admin/prices');
    document.getElementById('admin-prices-tbody').innerHTML = prices.map(pr => `
      <tr>
        <td>${escapeHtml(pr.storeName)}</td>
        <td>${escapeHtml(pr.productName)} (${escapeHtml(pr.unitSize || '')})</td>
        <td class="fw-bold text-success">${formatPrice(pr.price)}</td>
        <td class="text-muted">${formatPrice(pr.mrp)}</td>
        <td>${pr.inStock ? pr.stockQuantity : '<span class="badge bg-secondary">Out</span>'}</td>
        <td><button onclick="deletePrice(${pr.id})" class="btn btn-sm btn-outline-danger">Remove</button></td>
      </tr>
    `).join('');
}

async function loadUsers() {
    const users = await api('/api/admin/users');
    document.getElementById('admin-users-tbody').innerHTML = users.map(u => `
      <tr>
        <td>${u.id}</td>
        <td class="fw-semibold">${escapeHtml(u.fullName)}</td>
        <td>${escapeHtml(u.email)}</td>
        <td>${escapeHtml(u.preferredLocality || '—')}</td>
        <td>${u.roles.map(r => `<span class="badge bg-light text-dark border me-1">${r}</span>`).join('')}</td>
        <td>${u.active ? '<span class="badge bg-success">Active</span>' : '<span class="badge bg-danger">Disabled</span>'}</td>
        <td><button onclick="toggleUser(${u.id})" class="btn btn-sm btn-outline-secondary">Toggle Active</button></td>
      </tr>
    `).join('');
}

async function loadReviews() {
    const reviews = await api('/api/admin/reviews');
    document.getElementById('admin-reviews-tbody').innerHTML = reviews.map(r => `
      <tr>
        <td>${escapeHtml(r.userName)}</td>
        <td>${escapeHtml(r.productName || r.storeName || '')}</td>
        <td>${renderStars(r.rating)}</td>
        <td>${escapeHtml(r.comment)}</td>
        <td><button onclick="deleteAdminReview(${r.id})" class="btn btn-sm btn-outline-danger">Delete</button></td>
      </tr>
    `).join('');
}

function editProduct(id) {
    const p = adminProducts.find(x => x.id === id);
    if (!p) return;
    document.getElementById('prod-form-title').textContent = 'Edit Product #' + id;
    document.getElementById('ap-id').value = p.id;
    document.getElementById('ap-name').value = p.name;
    document.getElementById('ap-brand').value = p.brand || '';
    document.getElementById('ap-unit').value = p.unitSize || '';
    document.getElementById('ap-cat').value = p.categoryId || '';
    document.getElementById('ap-avail').value = String(p.available);
    document.getElementById('ap-desc').value = p.description || '';
    document.getElementById('ap-img').value = p.imageUrl || '';
}

function resetProductForm() {
    document.getElementById('prod-form-title').textContent = 'Add New Product';
    document.getElementById('admin-product-form').reset();
    document.getElementById('ap-id').value = '';
}

async function saveProduct(e) {
    e.preventDefault();
    const id = document.getElementById('ap-id').value;
    const payload = {
        name: document.getElementById('ap-name').value.trim(),
        brand: document.getElementById('ap-brand').value.trim(),
        unitSize: document.getElementById('ap-unit').value.trim(),
        categoryId: Number(document.getElementById('ap-cat').value),
        available: document.getElementById('ap-avail').value === 'true',
        description: document.getElementById('ap-desc').value.trim(),
        imageUrl: document.getElementById('ap-img').value.trim()
    };
    try {
        await api(id ? `/api/admin/products/${id}` : '/api/admin/products', {
            method: id ? 'PUT' : 'POST',
            body: JSON.stringify(payload)
        });
        showToast('Product saved!', 'success');
        resetProductForm();
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function deleteProduct(id) {
    try {
        await api(`/api/admin/products/${id}`, { method: 'DELETE' });
        showToast('Product deleted', 'info');
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

function editStore(id) {
    const s = adminStores.find(x => x.id === id);
    if (!s) return;
    document.getElementById('store-form-title').textContent = 'Edit Store #' + id;
    document.getElementById('as-id').value = s.id;
    document.getElementById('as-name').value = s.name;
    document.getElementById('as-locality').value = s.locality || '';
    document.getElementById('as-address').value = s.address || '';
    document.getElementById('as-pin').value = s.postalCode || '';
    document.getElementById('as-x').value = s.xCoordinate;
    document.getElementById('as-y').value = s.yCoordinate;
    document.getElementById('as-phone').value = s.contactPhone || '';
    document.getElementById('as-active').value = String(s.active);
}

function resetStoreForm() {
    document.getElementById('store-form-title').textContent = 'Add Store';
    document.getElementById('admin-store-form').reset();
    document.getElementById('as-id').value = '';
}

async function saveStore(e) {
    e.preventDefault();
    const id = document.getElementById('as-id').value;
    const payload = {
        name: document.getElementById('as-name').value.trim(),
        locality: document.getElementById('as-locality').value.trim(),
        address: document.getElementById('as-address').value.trim(),
        postalCode: document.getElementById('as-pin').value.trim(),
        xCoordinate: Number(document.getElementById('as-x').value || 50),
        yCoordinate: Number(document.getElementById('as-y').value || 50),
        contactPhone: document.getElementById('as-phone').value.trim(),
        active: document.getElementById('as-active').value === 'true'
    };
    try {
        await api(id ? `/api/admin/stores/${id}` : '/api/admin/stores', {
            method: id ? 'PUT' : 'POST',
            body: JSON.stringify(payload)
        });
        showToast('Store saved!', 'success');
        resetStoreForm();
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function deleteStore(id) {
    try {
        await api(`/api/admin/stores/${id}`, { method: 'DELETE' });
        showToast('Store deleted', 'info');
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function savePrice(e) {
    e.preventDefault();
    const price = Number(document.getElementById('apr-price').value);
    const mrpVal = document.getElementById('apr-mrp').value;
    try {
        await api('/api/admin/prices', {
            method: 'POST',
            body: JSON.stringify({
                storeId: Number(document.getElementById('apr-store').value),
                productId: Number(document.getElementById('apr-product').value),
                price,
                mrp: mrpVal ? Number(mrpVal) : price,
                inStock: true,
                stockQuantity: 50
            })
        });
        showToast('Store price updated!', 'success');
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function deletePrice(id) {
    try {
        await api(`/api/admin/prices/${id}`, { method: 'DELETE' });
        showToast('Price removed', 'info');
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function saveCategory(e) {
    e.preventDefault();
    try {
        await api('/api/admin/categories', {
            method: 'POST',
            body: JSON.stringify({
                name: document.getElementById('ac-name').value.trim(),
                description: document.getElementById('ac-desc').value.trim()
            })
        });
        showToast('Category added!', 'success');
        document.getElementById('admin-cat-form').reset();
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function deleteCategory(id) {
    try {
        await api(`/api/admin/categories/${id}`, { method: 'DELETE' });
        showToast('Category deleted', 'info');
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function toggleUser(id) {
    try {
        await api(`/api/admin/users/${id}/toggle-active`, { method: 'PATCH' });
        showToast('User status updated', 'success');
        await loadUsers();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function deleteAdminReview(id) {
    try {
        await api(`/api/admin/reviews/${id}`, { method: 'DELETE' });
        showToast('Review deleted', 'info');
        await loadAllAdminData();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function loadTelemetry() {
    const [t, states, cities] = await Promise.all([
        api('/api/admin/telemetry'),
        api('/api/locations/states'),
        api('/api/admin/cities')
    ]);
    adminStates = states || [];
    adminCities = cities || [];

    document.getElementById('acit-state').innerHTML = adminStates.map(s => `<option value="${s.id}">${escapeHtml(s.name)}</option>`).join('');
    renderAdminCities();

    const summaryCards = [
        { label: 'Indian States/UTs', val: t.supportedStatesCount },
        { label: 'Supported Cities', val: t.supportedCitiesCount },
        { label: 'Cached PINs', val: t.cachedLocationCount },
        { label: 'Live API History', val: t.livePriceHistoryCount },
        { label: 'Demo Store Prices', val: t.demoStorePriceCount },
        { label: 'API Calls (Failed)', val: `${t.totalApiCalls} (${t.failedApiCalls})` }
    ];
    document.getElementById('telemetry-summary').innerHTML = summaryCards.map(c => `
      <div class="col-6 col-md-2">
        <div class="card stat-card p-3">
          <div class="small text-muted">${c.label}</div>
          <div class="fs-5 fw-bold">${c.val}</div>
        </div>
      </div>
    `).join('') + `
      <div class="col-12 small text-muted">
        API Key Configured: <strong>${t.apiKeyConfigured ? 'YES' : 'NO'}</strong> ·
        Last Successful Sync: <strong>${t.lastSuccessfulSync ? new Date(t.lastSuccessfulSync).toLocaleString('en-IN') : 'None yet'}</strong>
        ${t.lastCreditsRemaining ? ` · Remaining Credits: <strong>${escapeHtml(t.lastCreditsRemaining)}</strong>` : ''}
      </div>`;

    document.getElementById('admin-pincov-tbody').innerHTML = (t.pincodeCoverage || []).length
        ? t.pincodeCoverage.map(pc => `
          <tr>
            <td class="fw-semibold">${escapeHtml(pc.pincode)}</td>
            <td>${pc.totalChecks}</td>
            <td class="text-success fw-semibold">${pc.successfulPlatforms}</td>
            <td>${pc.lastCheckedAt ? new Date(pc.lastCheckedAt).toLocaleString('en-IN') : '—'}</td>
          </tr>
        `).join('')
        : '<tr><td colspan="4" class="text-center text-muted py-2">No PIN code queries yet.</td></tr>';

    document.getElementById('admin-loccache-tbody').innerHTML = (t.cachedLocations || []).length
        ? t.cachedLocations.map(lc => `
          <tr>
            <td class="fw-semibold">${escapeHtml(lc.pincode)}</td>
            <td>${escapeHtml(lc.cityName || '')}, ${escapeHtml(lc.stateName || '')}</td>
            <td><code>${escapeHtml(lc.provider)}</code></td>
          </tr>
        `).join('')
        : '<tr><td colspan="3" class="text-center text-muted py-2">No cached PIN lookups yet.</td></tr>';

    document.getElementById('admin-platforms-tbody').innerHTML = (t.platforms || []).map(pl => `
      <tr>
        <td><code>${escapeHtml(pl.code)}</code></td>
        <td class="fw-semibold">${escapeHtml(pl.displayName)}</td>
        <td>${pl.requiresPincode ? 'Yes' : 'No'}</td>
        <td>${pl.totalRequests}</td>
        <td>${pl.failedRequests}</td>
        <td>${pl.lastSuccessAt ? new Date(pl.lastSuccessAt).toLocaleString('en-IN') : '—'}</td>
        <td class="text-danger">${escapeHtml(pl.lastError || '—')}</td>
        <td>${pl.active ? '<span class="badge bg-success">Active</span>' : '<span class="badge bg-secondary">Disabled</span>'}</td>
        <td><button onclick="togglePlatform(${pl.id})" class="btn btn-sm btn-outline-secondary">Toggle</button></td>
      </tr>
    `).join('');

    document.getElementById('admin-synclogs-tbody').innerHTML = (t.recentLogs || []).length
        ? t.recentLogs.map(l => `
          <tr>
            <td>${new Date(l.checkedAt).toLocaleString('en-IN')}</td>
            <td>${escapeHtml(l.platformCode)}</td>
            <td>${escapeHtml(l.pincode || '—')}</td>
            <td>${escapeHtml(l.queryText || '—')}</td>
            <td><span class="badge ${l.status === 'OK' ? 'bg-success' : 'bg-warning text-dark'}">${escapeHtml(l.status)}</span></td>
            <td>${l.httpStatus || '—'}</td>
            <td>${l.resultCount}</td>
            <td class="text-danger">${escapeHtml(l.errorMessage || '—')}</td>
          </tr>
        `).join('')
        : '<tr><td colspan="8" class="text-center text-muted py-3">No API sync logs recorded yet.</td></tr>';
}

function renderAdminCities() {
    const q = (document.getElementById('admin-city-filter')?.value || '').trim().toLowerCase();
    const list = q ? adminCities.filter(c =>
        c.name.toLowerCase().includes(q) ||
        (c.state?.name || '').toLowerCase().includes(q) ||
        c.defaultPincode.includes(q)
    ) : adminCities;

    document.getElementById('admin-cities-tbody').innerHTML = list.map(c => `
      <tr>
        <td>${escapeHtml(c.state?.name || '')}</td>
        <td class="fw-semibold">${escapeHtml(c.name)}</td>
        <td><code>${escapeHtml(c.defaultPincode)}</code></td>
        <td>${c.latitude.toFixed(4)}, ${c.longitude.toFixed(4)}</td>
        <td>
          <button onclick="editCity(${c.id})" class="btn btn-sm btn-outline-primary me-1">Edit</button>
          <button onclick="deleteCity(${c.id})" class="btn btn-sm btn-outline-danger">Delete</button>
        </td>
      </tr>
    `).join('');
}

function editCity(id) {
    const c = adminCities.find(x => x.id === id);
    if (!c) return;
    document.getElementById('city-form-title').textContent = 'Edit City #' + id;
    document.getElementById('acit-id').value = c.id;
    document.getElementById('acit-state').value = c.state?.id || '';
    document.getElementById('acit-name').value = c.name;
    document.getElementById('acit-pin').value = c.defaultPincode;
    document.getElementById('acit-lat').value = c.latitude;
    document.getElementById('acit-lon').value = c.longitude;
}

function resetCityForm() {
    document.getElementById('city-form-title').textContent = 'Add / Update Pan-India City';
    document.getElementById('admin-city-form').reset();
    document.getElementById('acit-id').value = '';
}

async function saveCity(e) {
    e.preventDefault();
    const id = document.getElementById('acit-id').value;
    const payload = {
        stateId: Number(document.getElementById('acit-state').value),
        name: document.getElementById('acit-name').value.trim(),
        defaultPincode: document.getElementById('acit-pin').value.trim(),
        latitude: Number(document.getElementById('acit-lat').value),
        longitude: Number(document.getElementById('acit-lon').value)
    };
    try {
        await api(id ? `/api/admin/cities/${id}` : '/api/admin/cities', {
            method: id ? 'PUT' : 'POST',
            body: JSON.stringify(payload)
        });
        showToast('City saved!', 'success');
        resetCityForm();
        await loadTelemetry();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function deleteCity(id) {
    try {
        await api(`/api/admin/cities/${id}`, { method: 'DELETE' });
        showToast('City deleted', 'info');
        await loadTelemetry();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function togglePlatform(id) {
    try {
        await api(`/api/admin/platforms/${id}/toggle`, { method: 'PATCH' });
        showToast('Platform status updated', 'success');
        await loadTelemetry();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}
