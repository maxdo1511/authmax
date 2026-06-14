(() => {
    'use strict';

    const API = '/api/v1/admin/super';
    const TOKEN_KEY = 'authmax-super-token';

    const $ = sel => document.querySelector(sel);
    const $$ = sel => document.querySelectorAll(sel);

    function getToken() { return sessionStorage.getItem(TOKEN_KEY); }
    function setToken(t) { sessionStorage.setItem(TOKEN_KEY, t); }
    function clearToken() { sessionStorage.removeItem(TOKEN_KEY); }

    async function api(path, opts = {}) {
        const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) };
        const token = getToken();
        if (token) headers['Authorization'] = `Bearer ${token}`;
        const res = await fetch(API + path, { ...opts, headers });
        if (res.status === 401) {
            clearToken();
            showLogin();
            throw new Error('Unauthorized');
        }
        const body = await res.json().catch(() => ({}));
        if (!res.ok || body.success === false) {
            const msg = body?.error?.message || `HTTP ${res.status}`;
            throw new Error(msg);
        }
        return body.data;
    }

    function showLogin() {
        $('#login-view').hidden = false;
        $('#dashboard').hidden = true;
        $('#login-username')?.focus();
    }

    function showDashboard() {
        $('#login-view').hidden = true;
        $('#dashboard').hidden = false;
        const token = getToken();
        if (token) {
            try {
                const payload = JSON.parse(atob(token.split('.')[1]));
                $('#who').textContent = `as ${payload.sub} · expires ${new Date(payload.exp * 1000).toLocaleString()}`;
            } catch { /* token malformed — leave blank */ }
        }
        loadStats();
        loadTenants();
    }

    function toast(message, kind = 'info') {
        const el = $('#toast');
        el.textContent = message;
        el.className = 'toast' + (kind === 'error' ? ' error' : '');
        el.hidden = false;
        clearTimeout(toast._t);
        toast._t = setTimeout(() => { el.hidden = true; }, 4000);
    }

    function escapeHtml(s) {
        if (s == null) return '';
        return String(s).replace(/[&<>"']/g, c => ({
            '&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'
        }[c]));
    }

    function fmtDate(s) {
        if (!s) return '—';
        try { return new Date(s).toLocaleString(); } catch { return s; }
    }

    function boolTag(v, posLabel = 'on', negLabel = 'off') {
        if (v == null) return `<span class="tag">—</span>`;
        return v
            ? `<span class="tag ok">${posLabel}</span>`
            : `<span class="tag">${negLabel}</span>`;
    }

    // ===== Login =====
    $('#login-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        $('#login-error').hidden = true;
        const username = $('#login-username').value.trim();
        const password = $('#login-password').value;
        try {
            const res = await fetch(API + '/login', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ username, password }),
            });
            const body = await res.json();
            if (!res.ok || !body.success) throw new Error(body?.error?.message || 'Login failed');
            setToken(body.data.accessToken);
            showDashboard();
        } catch (err) {
            $('#login-error').textContent = err.message;
            $('#login-error').hidden = false;
        }
    });

    $('#logout-btn').addEventListener('click', () => {
        clearToken();
        showLogin();
    });

    // ===== Tabs =====
    $$('.tab').forEach(btn => {
        btn.addEventListener('click', () => {
            const target = btn.dataset.tab;
            $$('.tab').forEach(t => t.classList.toggle('active', t === btn));
            $$('.tab-panel').forEach(p => p.classList.toggle('active', p.id === 'tab-' + target));
            if (target === 'audit') loadAudit();
            if (target === 'routes') loadRoutes();
            if (target === 'users') loadUsers();
            if (target === 'api-keys') loadApiKeys();
            if (target === 'tenants') loadTenants();
            if (target === 'stats') loadStats();
        });
    });

    // ===== Stats =====
    async function loadStats() {
        const grid = $('#stats-grid');
        grid.innerHTML = '<div class="empty">Loading…</div>';
        try {
            const s = await api('/stats');
            grid.innerHTML = [
                ['Tenants total', s.tenantsTotal],
                ['Tenants active', s.tenantsActive],
                ['Users total', s.usersTotal],
                ['API keys', s.apiKeysTotal],
                ['Refresh tokens active', s.refreshTokensActive],
                ['Audit events / 24h', s.auditLogsLast24h],
            ].map(([k, v]) => `
                <div class="card">
                    <div class="label">${escapeHtml(k)}</div>
                    <div class="value">${escapeHtml(v ?? 0)}</div>
                </div>
            `).join('');
        } catch (e) {
            grid.innerHTML = `<div class="empty">Failed: ${escapeHtml(e.message)}</div>`;
        }
    }

    // ===== Tenants =====
    let tenantsCache = [];

    async function loadTenants() {
        const list = $('#tenants-list');
        list.innerHTML = '<div class="empty">Loading…</div>';
        try {
            const tenants = await api('/tenants');
            tenantsCache = tenants;
            populateTenantSelects(tenants);
            if (tenants.length === 0) {
                list.innerHTML = '<div class="empty">Тенантов нет. Создайте через POST /api/v1/admin/tenant.</div>';
                return;
            }
            list.innerHTML = tenants.map(renderTenantCard).join('');
        } catch (e) {
            list.innerHTML = `<div class="empty">Failed: ${escapeHtml(e.message)}</div>`;
        }
    }

    function renderTenantCard(t) {
        return `
            <div class="row-card">
                <div class="row-head">
                    <div>
                        <div class="row-title">${escapeHtml(t.name)}</div>
                        <div class="row-sub"><code>${escapeHtml(t.tenantKey)}</code></div>
                    </div>
                    <div>
                        ${boolTag(t.isActive, 'active', 'inactive')}
                        ${boolTag(t.allowRegistration, 'reg', 'no-reg')}
                        ${boolTag(t.requireEmailVerification, 'verify', 'no-verify')}
                        ${boolTag(t.require2fa, '2FA', 'no-2FA')}
                        ${boolTag(t.allowApiKeyAuth, 'api-key', '—')}
                    </div>
                </div>
                ${t.description ? `<div class="row-sub">${escapeHtml(t.description)}</div>` : ''}
                <div class="row-grid">
                    <div><div class="k">Access TTL</div><div class="v">${t.jwtAccessTtlSeconds ?? 'inherited'} s</div></div>
                    <div><div class="k">Refresh TTL</div><div class="v">${t.jwtRefreshTtlSeconds ?? 'inherited'} s</div></div>
                    <div><div class="k">Max login attempts</div><div class="v">${t.maxLoginAttempts ?? 'inherited'}</div></div>
                    <div><div class="k">Lockout</div><div class="v">${t.lockoutDurationMinutes ?? 'inherited'} m</div></div>
                    <div><div class="k">Email verify TTL</div><div class="v">${t.emailVerificationTtlHours ?? 'inherited'} h</div></div>
                    <div><div class="k">Password reset TTL</div><div class="v">${t.passwordResetTtlHours ?? 'inherited'} h</div></div>
                    <div><div class="k">Created</div><div class="v">${escapeHtml(fmtDate(t.createdAt))}</div></div>
                    <div><div class="k">Updated</div><div class="v">${escapeHtml(fmtDate(t.updatedAt))}</div></div>
                </div>
            </div>
        `;
    }

    function populateTenantSelects(tenants) {
        const opts = tenants.map(t => `<option value="${escapeHtml(t.tenantKey)}">${escapeHtml(t.name)} (${escapeHtml(t.tenantKey)})</option>`).join('');
        ['#users-tenant-select', '#keys-tenant-select'].forEach(sel => {
            const el = $(sel);
            if (!el) return;
            const prev = el.value;
            el.innerHTML = opts || '<option value="">— нет тенантов —</option>';
            if (prev && tenants.find(t => t.tenantKey === prev)) el.value = prev;
        });
    }

    $('#refresh-tenants').addEventListener('click', loadTenants);

    // ===== Users =====
    async function loadUsers() {
        const select = $('#users-tenant-select');
        const list = $('#users-list');
        const tenantKey = select.value;
        if (!tenantKey) { list.innerHTML = '<div class="empty">Выберите тенант.</div>'; return; }
        list.innerHTML = '<div class="empty">Loading…</div>';
        try {
            const users = await api(`/tenants/${encodeURIComponent(tenantKey)}/users`);
            if (users.length === 0) { list.innerHTML = '<div class="empty">Пользователей нет.</div>'; return; }
            list.innerHTML = users.map(u => `
                <div class="row-card">
                    <div class="row-head">
                        <div>
                            <div class="row-title">${escapeHtml(u.email)}</div>
                            <div class="row-sub">${escapeHtml([u.firstName, u.lastName].filter(Boolean).join(' ') || '—')}</div>
                        </div>
                        <div>
                            <span class="tag">${escapeHtml(u.role)}</span>
                            ${boolTag(u.isActive, 'active', 'inactive')}
                            ${boolTag(u.emailVerified, 'verified', 'unverified')}
                            ${boolTag(u.twoFaEnabled, '2FA', 'no-2FA')}
                        </div>
                    </div>
                    <div class="row-grid">
                        <div><div class="k">UID</div><div class="v"><code>${escapeHtml(u.uid)}</code></div></div>
                        <div><div class="k">First login</div><div class="v">${escapeHtml(fmtDate(u.firstLoginAt))}</div></div>
                        <div><div class="k">Last login</div><div class="v">${escapeHtml(fmtDate(u.lastLoginAt))}</div></div>
                    </div>
                </div>
            `).join('');
        } catch (e) {
            list.innerHTML = `<div class="empty">Failed: ${escapeHtml(e.message)}</div>`;
        }
    }

    $('#users-tenant-select').addEventListener('change', loadUsers);
    $('#refresh-users').addEventListener('click', loadUsers);

    // ===== API keys =====
    async function loadApiKeys() {
        const select = $('#keys-tenant-select');
        const list = $('#keys-list');
        const tenantKey = select.value;
        if (!tenantKey) { list.innerHTML = '<div class="empty">Выберите тенант.</div>'; return; }
        list.innerHTML = '<div class="empty">Loading…</div>';
        try {
            const keys = await api(`/tenants/${encodeURIComponent(tenantKey)}/api-keys`);
            if (keys.length === 0) { list.innerHTML = '<div class="empty">API-ключей нет.</div>'; return; }
            list.innerHTML = keys.map(k => `
                <div class="row-card">
                    <div class="row-head">
                        <div>
                            <div class="row-title">${escapeHtml(k.name)}</div>
                            <div class="row-sub"><code>${escapeHtml(k.keyPrefix)}…</code></div>
                        </div>
                        <div>
                            ${boolTag(k.isActive, 'active', 'inactive')}
                            ${(k.scopes || []).map(s => `<span class="tag">${escapeHtml(s)}</span>`).join('')}
                        </div>
                    </div>
                    ${k.description ? `<div class="row-sub">${escapeHtml(k.description)}</div>` : ''}
                    <div class="row-grid">
                        <div><div class="k">Created</div><div class="v">${escapeHtml(fmtDate(k.createdAt))}</div></div>
                        <div><div class="k">Expires</div><div class="v">${escapeHtml(fmtDate(k.expiresAt))}</div></div>
                        <div><div class="k">Last used</div><div class="v">${escapeHtml(fmtDate(k.lastUsedAt))}</div></div>
                    </div>
                </div>
            `).join('');
        } catch (e) {
            list.innerHTML = `<div class="empty">Failed: ${escapeHtml(e.message)}</div>`;
        }
    }

    $('#keys-tenant-select').addEventListener('change', loadApiKeys);
    $('#refresh-keys').addEventListener('click', loadApiKeys);

    // ===== Audit =====
    async function loadAudit() {
        const limit = $('#audit-limit').value || 50;
        const list = $('#audit-list');
        list.innerHTML = '<div class="empty">Loading…</div>';
        try {
            const events = await api(`/audit?limit=${encodeURIComponent(limit)}`);
            if (events.length === 0) { list.innerHTML = '<div class="empty">Событий нет.</div>'; return; }
            list.innerHTML = events.map(e => `
                <div class="row-card">
                    <div class="row-head">
                        <div>
                            <div class="row-title">
                                ${escapeHtml(e.action)}
                                ${e.success === false ? '<span class="tag danger">failed</span>' : '<span class="tag ok">ok</span>'}
                            </div>
                            <div class="row-sub">${escapeHtml(fmtDate(e.createdAt))}</div>
                        </div>
                        <div>
                            ${e.tenantKey ? `<span class="tag">${escapeHtml(e.tenantKey)}</span>` : ''}
                            ${e.userEmail ? `<span class="tag">${escapeHtml(e.userEmail)}</span>` : ''}
                        </div>
                    </div>
                    <div class="row-grid">
                        <div><div class="k">IP</div><div class="v">${escapeHtml(e.ipAddress || '—')}</div></div>
                        <div><div class="k">User agent</div><div class="v">${escapeHtml((e.userAgent || '').slice(0, 80))}</div></div>
                        <div><div class="k">UID</div><div class="v"><code>${escapeHtml(e.userUid || '—')}</code></div></div>
                    </div>
                    ${e.details ? `<pre class="json">${escapeHtml(e.details)}</pre>` : ''}
                </div>
            `).join('');
        } catch (e) {
            list.innerHTML = `<div class="empty">Failed: ${escapeHtml(e.message)}</div>`;
        }
    }

    $('#audit-limit').addEventListener('change', loadAudit);
    $('#refresh-audit').addEventListener('click', loadAudit);

    // ===== Routes =====
    async function loadRoutes() {
        const list = $('#routes-list');
        list.innerHTML = '<div class="empty">Loading…</div>';
        try {
            const routes = await api('/routes');
            list.innerHTML = routes.map(r => `
                <div class="row-card">
                    <div>
                        <span class="method ${escapeHtml(r.method)}">${escapeHtml(r.method)}</span>
                        <span class="path">${escapeHtml(r.path)}</span>
                    </div>
                    <div class="row-sub" style="margin-top:6px">${escapeHtml(r.description)}</div>
                </div>
            `).join('');
        } catch (e) {
            list.innerHTML = `<div class="empty">Failed: ${escapeHtml(e.message)}</div>`;
        }
    }

    // ===== Boot =====
    if (getToken()) {
        showDashboard();
    } else {
        showLogin();
    }
})();
