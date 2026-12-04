import { session, icon, api, skeleton, esc, initial, closeModal, toast, ROLE_TEXT, homeOf } from './core.js';
import * as loginView from './views/login.js';
import * as owner from './views/owner.js';
import * as vet from './views/vet.js';
import * as admin from './views/admin.js';

const routes = [
  { test: /^\/login$/, page: loginView.loginPage, public: true },
  { test: /^\/u\/home$/, page: owner.home, role: 'OWNER' },
  { test: /^\/u\/pets$/, page: owner.pets, role: 'OWNER' },
  { test: /^\/u\/book$/, page: owner.book, role: 'OWNER' },
  { test: /^\/u\/appointments$/, page: owner.appointments, role: 'OWNER' },
  { test: /^\/u\/appointments\/(\d+)$/, page: owner.appointmentDetail, role: 'OWNER' },
  { test: /^\/u\/bills$/, page: owner.bills, role: 'OWNER' },
  { test: /^\/u\/messages$/, page: owner.messages, role: 'OWNER' },
  { test: /^\/u\/profile$/, page: owner.profile, role: 'OWNER' },

  { test: /^\/v\/console$/, page: vet.consolePage, role: 'VET' },
  { test: /^\/v\/consult\/(\d+)$/, page: vet.consult, role: 'VET' },
  { test: /^\/v\/schedule$/, page: vet.schedule, role: 'VET' },
  { test: /^\/v\/messages$/, page: vet.messages, role: 'VET' },
  { test: /^\/v\/profile$/, page: vet.profile, role: 'VET' },

  { test: /^\/admin\/dashboard$/, page: admin.dashboard, role: 'ADMIN' },
  { test: /^\/admin\/appointments$/, page: admin.appointments, role: 'ADMIN' },
  { test: /^\/admin\/bills$/, page: admin.bills, role: 'ADMIN' },
  { test: /^\/admin\/reports$/, page: admin.reports, role: 'ADMIN' },
  { test: /^\/admin\/departments$/, page: admin.departments, role: 'ADMIN' },
  { test: /^\/admin\/vets$/, page: admin.vets, role: 'ADMIN' },
  { test: /^\/admin\/schedules$/, page: admin.schedules, role: 'ADMIN' },
  { test: /^\/admin\/medicines$/, page: admin.medicines, role: 'ADMIN' },
  { test: /^\/admin\/users$/, page: admin.users, role: 'ADMIN' },
  { test: /^\/admin\/notices$/, page: admin.notices, role: 'ADMIN' }
];

function parseHash() {
  const raw = location.hash.replace(/^#/, '') || '/login';
  const [path, qs] = raw.split('?');
  return { path, query: new URLSearchParams(qs || '') };
}

/* ------------------------- 三端骨架 ------------------------- */

const ownerTabs = [
  { path: '/u/home', label: '首页', icon: 'home' },
  { path: '/u/appointments', label: '预约', icon: 'calendar' },
  { path: '/u/bills', label: '账单', icon: 'bill' },
  { path: '/u/profile', label: '我的', icon: 'user' }
];

function ownerShell(user, path) {
  return `<div class="owner-shell">
    <header class="owner-top">
      <a class="brand-mini" href="#/u/home"><span class="brand-dot">🐾</span> 宠康</a>
      <div class="top-actions">
        <a class="icon-btn" href="#/u/messages" aria-label="消息">${icon('bell', 20)}<span id="nav-badge" class="nav-dot" hidden></span></a>
      </div>
    </header>
    <main id="page-body" class="owner-body">${skeleton(4, 'card')}</main>
    <nav class="tabbar" aria-label="主导航">
      ${ownerTabs.map((t) => `<a href="#${t.path}" class="${path === t.path ? 'active' : ''}" ${path === t.path ? 'aria-current="page"' : ''}>
        ${icon(t.icon, 21)}<span>${t.label}</span></a>`).join('')}
    </nav>
  </div>`;
}

const vetTabs = [
  { path: '/v/console', label: '今日门诊', icon: 'calendar' },
  { path: '/v/schedule', label: '我的排班', icon: 'calendarPlus' },
  { path: '/v/messages', label: '消息', icon: 'bell' },
  { path: '/v/profile', label: '我的', icon: 'user' }
];

function vetShell(user, path) {
  return `<div class="desk-shell">
    <header class="desk-top">
      <a class="brand" href="#/v/console"><span class="brand-mark">🐾</span>
        <span><b>宠康 PawCare</b><small>医生工作台</small></span></a>
      <nav class="desk-nav" aria-label="医生导航">
        ${vetTabs.map((t) => `<a href="#${t.path}" class="${path === t.path ? 'active' : ''}" ${path === t.path ? 'aria-current="page"' : ''}>${t.label}</a>`).join('')}
      </nav>
      <div class="desk-user">
        <span class="avatar">${esc(initial(user?.nickname, '医'))}</span>
        <span class="desk-user-name">${esc(user?.nickname || '')}</span>
      </div>
    </header>
    <main id="page-body" class="desk-body">${skeleton(4, 'card')}</main>
  </div>`;
}

const adminNav = [
  { path: '/admin/dashboard', label: '数据看板', icon: 'chart' },
  { path: '/admin/appointments', label: '预约管理', icon: 'calendar' },
  { path: '/admin/bills', label: '账单管理', icon: 'bill' },
  { path: '/admin/reports', label: '经营报表', icon: 'chart' },
  { path: '/admin/departments', label: '科室管理', icon: 'folder' },
  { path: '/admin/vets', label: '医生管理', icon: 'users' },
  { path: '/admin/schedules', label: '排班管理', icon: 'calendarPlus' },
  { path: '/admin/medicines', label: '药品库存', icon: 'pill' },
  { path: '/admin/users', label: '用户管理', icon: 'user' },
  { path: '/admin/notices', label: '公告管理', icon: 'bell' }
];

function adminShell(user, path) {
  return `<div class="admin-shell">
    <aside class="sidebar">
      <a class="brand" href="#/admin/dashboard"><span class="brand-mark">🐾</span>
        <span><b>宠康</b><small>管理后台</small></span></a>
      <nav class="side-nav" aria-label="管理导航">
        ${adminNav.map((n) => `<a href="#${n.path}" class="${path === n.path ? 'active' : ''}" ${path === n.path ? 'aria-current="page"' : ''}>
          ${icon(n.icon, 18)}<span>${n.label}</span></a>`).join('')}
      </nav>
      <div class="side-user">
        <span class="avatar">${esc(initial(user?.nickname, '管'))}</span>
        <div><b>${esc(user?.nickname || '')}</b><small>${ROLE_TEXT[user?.role] || ''}</small></div>
      </div>
    </aside>
    <div class="admin-main">
      <header class="admin-top">
        <span class="admin-crumb">${esc(adminNav.find((n) => n.path === path)?.label || '管理后台')}</span>
        <div class="top-actions">
          <a class="icon-btn" href="#/admin/dashboard" aria-label="消息">${icon('bell', 20)}<span id="nav-badge" class="nav-dot" hidden></span></a>
          <button class="btn ghost small" data-logout>${icon('logout', 15)}退出登录</button>
        </div>
      </header>
      <main id="page-body" class="admin-body">${skeleton(5, 'table')}</main>
    </div>
  </div>`;
}

/* ------------------------- 路由 ------------------------- */

let renderSeq = 0;
let activeView = null;

function makeCtx(seq, { body, path, query, match, user }) {
  const ctx = {
    body,
    path,
    query,
    params: match ? match.slice(1) : [],
    user,
    go: (p) => { location.hash = '#' + p; },
    // 页面切换/重新渲染后，旧的异步流程必须停止操作 DOM。
    alive: () => seq === renderSeq && activeView?.seq === seq && document.body.contains(body),
    refresh: () => (ctx.alive() ? refresh() : Promise.resolve())
  };
  ctx.reload = ctx.refresh;
  return ctx;
}

async function render({ scroll = true } = {}) {
  const seq = ++renderSeq;
  activeView = null;
  const { path, query } = parseHash();
  const route = routes.find((r) => r.test.test(path));
  if (!route) {
    location.hash = '#/login';
    return;
  }
  const user = session.user;
  if (!route.public && !user) {
    location.hash = '#/login';
    return;
  }
  if (route.public && user && path === '/login') {
    location.hash = '#' + homeOf(user);
    return;
  }
  if (route.role && user && user.role !== route.role) {
    location.hash = '#' + homeOf(user);
    return;
  }
  closeModal();
  const app = document.getElementById('app');
  if (route.role === 'OWNER') app.innerHTML = ownerShell(user, path);
  else if (route.role === 'VET') app.innerHTML = vetShell(user, path);
  else if (route.role === 'ADMIN') app.innerHTML = adminShell(user, path);
  else app.innerHTML = '<main id="page-body"></main>';

  const body = document.getElementById('page-body');
  const match = path.match(route.test);
  const ctx = makeCtx(seq, { body, path, query, match, user });
  activeView = { seq, ctx, route, match, path, query };
  try {
    await route.page(ctx);
  } catch (e) {
    if (seq !== renderSeq) return;
    console.error(e);
    body.innerHTML = `<div class="empty"><div class="empty-icon">😿</div>
      <p>页面加载失败</p><small>${esc(e.message || '请稍后重试')}</small>
      <button class="btn ghost" onclick="location.reload()">重新加载</button></div>`;
  }
  if (seq !== renderSeq) return;
  if (scroll) window.scrollTo({ top: 0 });
  updateUnread();
}

/** 只重新执行当前路由的 page，不重建 shell、不滚动到顶部。 */
async function refresh() {
  const view = activeView;
  if (!view) return;
  const seq = ++renderSeq;
  const ctx = makeCtx(seq, {
    body: view.ctx.body,
    path: view.path,
    query: view.query,
    match: view.match,
    user: session.user
  });
  activeView = { ...view, seq, ctx };
  try {
    await view.route.page(ctx);
  } catch (e) {
    if (seq !== renderSeq) return;
    console.error(e);
    toast('刷新失败，请稍后重试', 'error');
  }
  if (seq !== renderSeq) return;
  updateUnread();
}

/* ------------------------- 未读数与实时消息 ------------------------- */

let unreadCount = 0;

function paintUnread() {
  document.querySelectorAll('#nav-badge').forEach((el) => {
    el.hidden = unreadCount === 0;
    el.textContent = unreadCount > 9 ? '9+' : String(unreadCount);
  });
}

export async function updateUnread() {
  if (!session.token) {
    unreadCount = 0;
    paintUnread();
    return;
  }
  try {
    const data = await api('/api/messages/unread-count', { silent: true });
    unreadCount = data.count || 0;
    paintUnread();
  } catch {
    /* 未读数失败不打扰用户 */
  }
}

// 消息中心在本地标记已读时只更新角标，不整页刷新。
window.addEventListener('pawcare:unread', (e) => {
  const detail = e.detail || {};
  if (typeof detail.count === 'number') unreadCount = Math.max(0, detail.count);
  else unreadCount = Math.max(0, unreadCount + Number(detail.delta || 0));
  paintUnread();
});

let ws = null;
let wsRetry = 0;
let wsPing = null;
let wsReconnect = null;

function stopPing() {
  if (wsPing) {
    clearInterval(wsPing);
    wsPing = null;
  }
}

function clearReconnect() {
  if (wsReconnect) {
    clearTimeout(wsReconnect);
    wsReconnect = null;
  }
}

function startPing(socket) {
  stopPing();
  wsPing = setInterval(() => {
    if (ws !== socket) {
      stopPing();
      return;
    }
    if (socket.readyState !== WebSocket.OPEN) return;
    try {
      socket.send('ping');
    } catch {
      try { socket.close(); } catch { /* 忽略 */ }
    }
  }, 30000);
}

function scheduleReconnect() {
  if (!session.token || wsReconnect) return;
  // 无限重连，指数退避，上限 30s。
  const delay = Math.min(30000, 1000 * Math.pow(2, Math.min(wsRetry, 5)));
  wsRetry += 1;
  wsReconnect = setTimeout(() => {
    wsReconnect = null;
    connectWs();
  }, delay);
}

function connectWs() {
  if (!session.token) return;
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return;
  const proto = location.protocol === 'https:' ? 'wss' : 'ws';
  let socket;
  try {
    socket = new WebSocket(`${proto}://${location.host}/ws?token=${encodeURIComponent(session.token)}`);
  } catch {
    scheduleReconnect();
    return;
  }
  ws = socket;
  socket.addEventListener('open', () => {
    if (ws !== socket) return;
    wsRetry = 0;
    startPing(socket);
  });
  socket.addEventListener('message', (event) => {
    if (ws !== socket) return;
    let payload = null;
    try {
      payload = JSON.parse(event.data);
    } catch {
      return;
    }
    if (payload.type === 'MESSAGE') {
      const m = payload.message;
      toast('新消息：' + (m?.title || '') + ' — ' + (m?.content || '').slice(0, 40), 'info', 3600);
      updateUnread();
      window.dispatchEvent(new CustomEvent('pawcare:message', { detail: m }));
    } else if (payload.type === 'UNREAD') {
      updateUnread();
    }
  });
  socket.addEventListener('close', () => {
    if (ws !== socket) return;
    ws = null;
    stopPing();
    if (session.token) scheduleReconnect();
  });
  socket.addEventListener('error', () => {
    if (ws !== socket) return;
    try { socket.close(); } catch { /* 忽略 */ }
  });
}

/** 只有与当前页面相关的消息才重跑当前 page。 */
function shouldRefreshForMessage(m) {
  const path = activeView?.path;
  if (!path || !m) return false;
  const id = Number(m.bizId);
  if (m.bizType === 'BILL') {
    return path === '/u/bills' || path.startsWith('/u/appointments')
      || path === '/v/console' || path === '/u/messages' || path === '/v/messages';
  }
  if (m.bizType === 'APPOINTMENT') {
    if (['/u/home', '/u/appointments', '/v/console', '/admin/appointments', '/u/messages', '/v/messages'].includes(path)) return true;
    if (path.startsWith('/u/appointments/')) return Number(path.split('/').pop()) === id;
    if (path.startsWith('/v/consult/')) return Number(path.split('/').pop()) === id;
  }
  return false;
}

window.addEventListener('hashchange', () => {
  render();
});

/** 管理端顶栏退出登录（shell 会随路由重建，用事件委托）。 */
document.addEventListener('click', (e) => {
  if (e.target.closest('[data-logout]')) owner.doLogout();
});

window.addEventListener('pawcare:login', () => {
  wsRetry = 0;
  clearReconnect();
  connectWs();
});
window.addEventListener('pawcare:logout', () => {
  clearReconnect();
  stopPing();
  wsRetry = 0;
  if (ws) {
    const old = ws;
    ws = null;
    try { old.close(); } catch { /* 忽略 */ }
  }
});
window.addEventListener('pawcare:refresh', () => refresh());
window.addEventListener('pawcare:message', (e) => {
  if (shouldRefreshForMessage(e.detail)) refresh();
});
window.addEventListener('online', () => {
  if (!session.token) return;
  clearReconnect();
  wsRetry = 0;
  if (!ws || ws.readyState > WebSocket.OPEN) connectWs();
});

render();
connectWs();
