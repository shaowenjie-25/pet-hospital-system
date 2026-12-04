/**
 * 前端基础设施：会话、REST 客户端、格式化、提示、弹窗与表单。
 * 没有构建步骤，浏览器直接以 ES Module 加载。
 */

const TOKEN_KEY = 'pawcare.token';
const USER_KEY = 'pawcare.user';

export const session = {
  get token() {
    return localStorage.getItem(TOKEN_KEY);
  },
  get user() {
    try {
      return JSON.parse(localStorage.getItem(USER_KEY) || 'null');
    } catch {
      return null;
    }
  },
  save(token, user) {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  },
  update(user) {
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  },
  clear() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }
};

export class ApiError extends Error {
  constructor(message, code, status) {
    super(message);
    this.code = code;
    this.status = status;
  }
}

export async function api(path, { method = 'GET', body, silent = false } = {}) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (session.token) headers.Authorization = 'Bearer ' + session.token;
  let res;
  try {
    res = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body)
    });
  } catch (e) {
    if (!silent) toast('网络连接失败，请确认服务已启动', 'error');
    throw new ApiError('网络连接失败，请确认服务已启动', 0, 0);
  }
  let json = null;
  try {
    json = await res.json();
  } catch {
    json = { code: res.status, message: '服务返回异常' };
  }
  if (res.status === 401) {
    // 首屏可能没有 hash（直接访问站点根路径），此时同样算登录页。
    const hashPath = location.hash.replace(/^#/, '');
    const onLoginPage = !hashPath || hashPath.startsWith('/login');
    session.clear();
    if (!onLoginPage) {
      location.hash = '#/login';
      toast('登录已过期，请重新登录', 'warn');
    }
    // 登录页的 401 是「账号或密码错误」，不能提示成登录过期。
    throw new ApiError(json.message || (onLoginPage ? '账号或密码错误' : '请先登录'), 40101, 401);
  }
  if (!res.ok || json.code !== 0) {
    const err = new ApiError(json.message || '请求失败', json.code, res.status);
    if (!silent) toast(err.message, 'error');
    throw err;
  }
  return json.data;
}

/* ------------------------- 格式化 ------------------------- */

export function esc(value) {
  return String(value ?? '').replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));
}

export function fmtDT(value) {
  if (!value) return '—';
  return String(value).replace('T', ' ').slice(0, 16);
}

export function fmtDate(value) {
  if (!value) return '—';
  return String(value).slice(0, 10);
}

export function money(value) {
  return '¥' + Number(value || 0).toFixed(2);
}

export function weekday(dateStr) {
  const d = new Date(dateStr + 'T00:00:00');
  return ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()] || '';
}

export function dayLabel(dateStr) {
  const today = new Date();
  const d = new Date(dateStr + 'T00:00:00');
  const diff = Math.round((d - new Date(today.getFullYear(), today.getMonth(), today.getDate())) / 86400000);
  if (diff === 0) return '今天';
  if (diff === 1) return '明天';
  if (diff === 2) return '后天';
  return (d.getMonth() + 1) + '月' + d.getDate() + '日';
}

/** 本地时区的 YYYY-MM-DD，避免 toISOString 在 UTC+8 凌晨少一天。 */
export function ymd(date = new Date()) {
  const d = date instanceof Date ? date : new Date(date);
  if (Number.isNaN(d.getTime())) return '';
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** 在本地日期字符串上加减天数，返回 YYYY-MM-DD。 */
export function addDays(dateStr, days) {
  const d = new Date(String(dateStr) + 'T00:00:00');
  if (Number.isNaN(d.getTime())) return '';
  d.setDate(d.getDate() + Number(days || 0));
  return ymd(d);
}

/** 取昵称的第一个字符（按 Unicode 码点，emoji 不会被截断）。 */
export function initial(name, fallback = '🐾') {
  const first = Array.from(String(name || '').trim())[0];
  return first || fallback;
}

export function ageText(months) {
  if (months === null || months === undefined) return '年龄未知';
  if (months < 12) return months + ' 个月';
  const y = Math.floor(months / 12);
  const m = months % 12;
  return m ? y + ' 岁 ' + m + ' 个月' : y + ' 岁';
}

/* ------------------------- 枚举文案 ------------------------- */

export const SPECIES = { DOG: '狗狗', CAT: '猫咪', RABBIT: '兔子', BIRD: '鸟类', OTHER: '其他' };
export const SPECIES_EMOJI = { DOG: '🐶', CAT: '🐱', RABBIT: '🐰', BIRD: '🐦', OTHER: '🐾' };
export const GENDER = { M: '公', F: '母', U: '未知' };
export const PERIOD = { AM: '上午', PM: '下午' };
export const APPT_STATUS = {
  BOOKED: ['已预约', 'info'],
  CHECKED_IN: ['已签到', 'warn'],
  IN_CONSULT: ['就诊中', 'brand'],
  FINISHED: ['已完成', 'ok'],
  CANCELLED: ['已取消', 'muted'],
  NO_SHOW: ['爽约', 'muted']
};
export const BILL_STATUS = {
  UNPAID: ['待支付', 'warn'],
  PAID: ['已支付', 'ok'],
  REFUNDED: ['已退款', 'muted']
};
export const ROLE_TEXT = { OWNER: '宠物主人', VET: '医生', ADMIN: '管理员' };export const PAY_METHOD = { WECHAT: '微信支付', ALIPAY: '支付宝', CASH: '现金', CARD: '银行卡' };
export const MSG_TYPE = { APPOINTMENT: '预约', BILL: '账单', SYSTEM: '系统' };
export const NOTICE_TYPE = { HEALTH: '健康提醒', ACTIVITY: '活动', SYSTEM: '公告' };

export function badge(map, value) {
  const [text, tone] = map[value] || [value || '—', 'muted'];
  return `<span class="badge badge-${tone}">${esc(text)}</span>`;
}

export function homeOf(user) {
  if (!user) return '/login';
  if (user.role === 'ADMIN') return '/admin/dashboard';
  if (user.role === 'VET') return '/v/console';
  return '/u/home';
}

/* ------------------------- 图标 ------------------------- */

const ICONS = {
  home: '<path d="M3 10.5 12 3l9 7.5"/><path d="M5.5 9.5V21h13V9.5"/>',
  calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M8 3v4M16 3v4M3 10h18"/>',
  bill: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M7 9h10M7 13h6"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 3.6-6 8-6s8 2 8 6"/>',
  bell: '<path d="M18 8a6 6 0 1 0-12 0c0 7-3 8-3 8h18s-3-1-3-8"/><path d="M10.3 21a2 2 0 0 0 3.4 0"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  check: '<path d="m4 12 5 5L20 6"/>',
  arrow: '<path d="m9 6 6 6-6 6"/>',
  back: '<path d="m15 6-6 6 6 6"/>',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><path d="m16 17 5-5-5-5"/><path d="M21 12H9"/>',
  paw: '<circle cx="7" cy="8" r="2"/><circle cx="12" cy="6" r="2"/><circle cx="17" cy="8" r="2"/><path d="M12 11c-3 0-5 2.5-5 4.5S9 19 12 19s5-1.5 5-3.5S15 11 12 11z"/>',
  pill: '<rect x="3" y="8" width="18" height="8" rx="4" transform="rotate(-45 12 12)"/><path d="M8.5 8.5l7 7"/>',
  chart: '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2"/>',
  users: '<circle cx="9" cy="8" r="3.5"/><path d="M2 20c0-3.5 3-5.5 7-5.5s7 2 7 5.5"/><path d="M17 8a3 3 0 1 1 0 6M22 20c0-2.6-1.3-4.3-3.5-5"/>',
  calendarPlus: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M8 3v4M16 3v4M3 10h18M12 13v6M9 16h6"/>',
  folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>'
};

export function icon(name, size = 20) {
  return `<svg class="icon" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"
    aria-hidden="true">${ICONS[name] || ICONS.paw}</svg>`;
}

/* ------------------------- 提示与弹窗 ------------------------- */

export function toast(message, tone = 'info', ms = 2600) {
  const root = document.getElementById('toast-root');
  if (!root) return;
  while (root.children.length >= 3) root.firstElementChild.remove();
  const el = document.createElement('div');
  el.className = 'toast toast-' + tone;
  el.textContent = message;
  root.appendChild(el);
  requestAnimationFrame(() => el.classList.add('show'));
  setTimeout(() => {
    el.classList.remove('show');
    setTimeout(() => el.remove(), 220);
  }, ms);
}

/** 通知 app.js 的未读角标做本地增减，避免为了一个红点整页刷新。 */
export function bumpUnread(delta) {
  window.dispatchEvent(new CustomEvent('pawcare:unread', { detail: { delta } }));
}

export function clearUnread() {
  window.dispatchEvent(new CustomEvent('pawcare:unread', { detail: { count: 0 } }));
}

/* ------------------------- 防重复提交 ------------------------- */

/**
 * 禁用按钮并显示处理中文案，结束后恢复；返回 { ok, value } / { ok:false, error }，
 * 调用方无需再写 try/catch，也不会产生 unhandled rejection。
 */
export async function withBusy(btn, fn, { text = '处理中…' } = {}) {
  if (!btn || btn.dataset.busy === '1') return { ok: false, error: null, busy: true };
  const prevHtml = btn.innerHTML;
  const prevDisabled = btn.disabled;
  btn.dataset.busy = '1';
  btn.disabled = true;
  btn.textContent = text;
  try {
    return { ok: true, value: await fn() };
  } catch (error) {
    if (!(error instanceof ApiError)) console.warn(error);
    return { ok: false, error };
  } finally {
    delete btn.dataset.busy;
    if (btn.isConnected) {
      btn.disabled = prevDisabled;
      btn.innerHTML = prevHtml;
    }
  }
}

export const once = withBusy;

let modalCloser = null;
let modalSeq = 0;

const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

export function openModal({ title, body, actions = [], width = 520, onClose }) {
  closeModal();
  const root = document.getElementById('modal-root');
  if (!root) return null;
  const prevFocus = document.activeElement;
  const titleId = 'modal-title-' + (++modalSeq);
  const wrap = document.createElement('div');
  wrap.className = 'modal-mask';
  wrap.innerHTML = `
    <section class="modal" style="max-width:${Math.max(280, Number(width) || 520)}px"
      role="dialog" aria-modal="true" aria-labelledby="${titleId}" tabindex="-1">
      <header class="modal-head">
        <h3 id="${titleId}">${esc(title)}</h3>
        <button type="button" class="icon-btn" data-close aria-label="关闭">✕</button>
      </header>
      <div class="modal-body">${body}</div>
      ${actions.length ? `<footer class="modal-foot">${actions.map((a, i) =>
        `<button type="button" class="btn ${a.class || ''}" data-action="${i}">${esc(a.label)}</button>`).join('')}</footer>` : ''}
    </section>`;
  root.appendChild(wrap);
  document.body.classList.add('modal-open');
  requestAnimationFrame(() => wrap.classList.add('show'));

  let closed = false;
  const modalEl = wrap.querySelector('.modal');
  const focusables = () => Array.from(wrap.querySelectorAll(FOCUSABLE)).filter((el) => el.getClientRects().length > 0);
  const onKeydown = (e) => {
    if (e.key === 'Escape') {
      e.preventDefault();
      close();
      return;
    }
    if (e.key !== 'Tab') return;
    const list = focusables();
    if (!list.length) {
      e.preventDefault();
      modalEl.focus();
      return;
    }
    const first = list[0];
    const last = list[list.length - 1];
    if (e.shiftKey && (document.activeElement === first || !wrap.contains(document.activeElement))) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  };
  const close = () => {
    if (closed) return;
    closed = true;
    document.removeEventListener('keydown', onKeydown, true);
    wrap.classList.remove('show');
    setTimeout(() => wrap.remove(), 180);
    if (modalCloser === close) modalCloser = null;
    document.body.classList.remove('modal-open');
    if (prevFocus && prevFocus.isConnected && typeof prevFocus.focus === 'function') {
      try { prevFocus.focus(); } catch { /* 页面已切换，忽略 */ }
    }
    onClose && onClose();
  };
  modalCloser = close;
  document.addEventListener('keydown', onKeydown, true);
  wrap.addEventListener('click', (e) => {
    if (e.target === wrap || e.target.closest('[data-close]')) close();
  });
  actions.forEach((a, i) => {
    wrap.querySelector(`[data-action="${i}"]`).addEventListener('click', () => {
      if (!a.onClick) {
        close();
        return;
      }
      try {
        const ret = a.onClick({ close, root: wrap });
        if (ret && typeof ret.catch === 'function') {
          ret.catch((err) => { if (!(err instanceof ApiError)) console.warn(err); });
        }
      } catch (err) {
        if (!(err instanceof ApiError)) console.warn(err);
      }
    });
  });
  const preferred = wrap.querySelector('.modal-body input:not([type="hidden"]), .modal-body select, .modal-body textarea')
    || wrap.querySelector('.modal-foot .btn.primary')
    || wrap.querySelector('[data-close]');
  if (preferred) setTimeout(() => { if (!closed) preferred.focus(); }, 60);
  else setTimeout(() => { if (!closed) modalEl.focus(); }, 60);
  return { el: wrap, close };
}

export function closeModal() {
  if (modalCloser) modalCloser();
}

export function confirmDialog(message, { title = '请确认', okText = '确定', danger = false } = {}) {
  return new Promise((resolve) => {
    // close() 会先触发 onClose，这里保证结果只定稿一次，避免“确定”被 onClose 的 false 覆盖。
    let done = false;
    const finish = (value) => {
      if (done) return;
      done = true;
      resolve(value);
    };
    openModal({
      title,
      body: `<p class="confirm-text">${esc(message)}</p>`,
      width: 420,
      actions: [
        { label: '取消', class: 'ghost', onClick: ({ close }) => { finish(false); close(); } },
        { label: okText, class: danger ? 'danger' : 'primary', onClick: ({ close }) => { finish(true); close(); } }
      ],
      onClose: () => finish(false)
    });
  });
}

/**
 * 通用表单弹窗。fields: [{ name, label, type, value, options, placeholder, required, hint, colspan }]
 */
export function openForm({ title, fields, submitText = '保存', onSubmit, width = 560, intro = '' }) {
  const body = `
    ${intro ? `<p class="form-intro">${esc(intro)}</p>` : ''}
    <form class="form-grid" id="modal-form">
      ${fields.map((f) => fieldHtml(f)).join('')}
    </form>`;
  const modal = openModal({
    title,
    body,
    width,
    actions: [
      { label: '取消', class: 'ghost' },
      {
        label: submitText,
        class: 'primary',
        onClick: async ({ close }) => {
          const form = modal.el.querySelector('#modal-form');
          // 数字字段先按 min/max clamp，避免把负数/超大值提交给后端。
          form.querySelectorAll('input[type="number"]').forEach((el) => {
            const f = fields.find((x) => x.name === el.name);
            if (!f || el.value === '') return;
            const n = Number(el.value);
            if (Number.isNaN(n)) return;
            let clamped = n;
            if (f.min !== undefined) clamped = Math.max(Number(f.min), clamped);
            if (f.max !== undefined) clamped = Math.min(Number(f.max), clamped);
            if (String(clamped) !== el.value) el.value = String(clamped);
          });
          if (typeof form.reportValidity === 'function' && !form.reportValidity()) return;
          const data = collectForm(form);
          const missing = fields.find((f) => f.required && (data[f.name] === '' || data[f.name] === null || data[f.name] === undefined));
          if (missing) {
            toast('请填写「' + missing.label + '」', 'warn');
            const input = form.querySelector(`[name="${missing.name}"]`);
            if (input) input.focus();
            return;
          }
          const badPattern = fields.find((f) => f.pattern && data[f.name] !== '' &&
            !new RegExp(f.pattern).test(String(data[f.name])));
          if (badPattern) {
            toast('「' + badPattern.label + '」格式不正确', 'warn');
            const input = form.querySelector(`[name="${badPattern.name}"]`);
            if (input) input.focus();
            return;
          }
          const btn = modal.el.querySelector('.modal-foot .btn.primary');
          const result = await withBusy(btn, () => onSubmit(data), { text: '提交中…' });
          if (result.ok) close();
        }
      }
    ]
  });
  return modal;
}

function fieldHtml(f) {
  const value = f.value ?? '';
  const cls = f.colspan === 2 ? 'span-2' : '';
  if (f.type === 'select') {
    return `<label class="field ${cls}"><span>${esc(f.label)}${f.required ? ' *' : ''}</span>
      <select name="${f.name}">${(f.options || []).map((o) =>
        `<option value="${esc(o.value)}" ${String(o.value) === String(value) ? 'selected' : ''}>${esc(o.label)}</option>`).join('')}</select>
      ${f.hint ? `<em>${esc(f.hint)}</em>` : ''}</label>`;
  }
  if (f.type === 'textarea') {
    return `<label class="field ${cls}"><span>${esc(f.label)}${f.required ? ' *' : ''}</span>
      <textarea name="${f.name}" rows="${f.rows || 3}" placeholder="${esc(f.placeholder || '')}">${esc(value)}</textarea>
      ${f.hint ? `<em>${esc(f.hint)}</em>` : ''}</label>`;
  }
  if (f.type === 'checkbox') {
    return `<label class="field ${cls} checkbox"><input type="checkbox" name="${f.name}" ${value ? 'checked' : ''}/>
      <span>${esc(f.label)}</span></label>`;
  }
  return `<label class="field ${cls}"><span>${esc(f.label)}${f.required ? ' *' : ''}</span>
    <input type="${f.type || 'text'}" name="${f.name}" value="${esc(value)}"
      placeholder="${esc(f.placeholder || '')}" ${f.step ? `step="${esc(f.step)}"` : ''}
      ${f.min !== undefined ? `min="${esc(f.min)}"` : ''} ${f.max !== undefined ? `max="${esc(f.max)}"` : ''}
      ${f.pattern ? `pattern="${esc(f.pattern)}"` : ''}
      ${f.maxlength ? `maxlength="${Number(f.maxlength)}"` : ''}/>
    ${f.hint ? `<em>${esc(f.hint)}</em>` : ''}</label>`;
}

export function collectForm(form) {
  const data = {};
  new FormData(form).forEach((v, k) => {
    data[k] = typeof v === 'string' ? v.trim() : v;
  });
  form.querySelectorAll('input[type="checkbox"]').forEach((el) => {
    data[el.name] = el.checked;
  });
  return data;
}

export function emptyState(text, hint = '') {
  return `<div class="empty"><div class="empty-icon">🐾</div><p>${esc(text)}</p>
    ${hint ? `<small>${esc(hint)}</small>` : ''}</div>`;
}

export function skeleton(rows = 3, type = 'card') {
  return `<div class="skeleton-wrap">${`<div class="skeleton skeleton-${esc(type)}"></div>`.repeat(rows)}</div>`;
}
