import {
  api, session, esc, fmtDT, fmtDate, money, weekday, dayLabel, ageText,
  initial, withBusy, bumpUnread, clearUnread,
  SPECIES, SPECIES_EMOJI, PERIOD, APPT_STATUS, badge, icon, toast, openModal, openForm, confirmDialog, emptyState
} from '../core.js';
import { doLogout as logout } from './owner.js';

function statusActions(a) {
  if (a.status === 'BOOKED') return `<button class="btn primary tiny" data-checkin="${a.id}">签到</button>`;
  if (a.status === 'CHECKED_IN') return `<button class="btn primary tiny" data-start="${a.id}">开始接诊</button>`;
  if (a.status === 'IN_CONSULT') return `<a class="btn primary tiny" href="#/v/consult/${a.id}">继续接诊</a>`;
  if (a.status === 'FINISHED') return `<button class="btn ghost tiny" data-record="${a.id}">查看病历</button>`;
  return '';
}

export async function consolePage(ctx) {
  const data = await api('/api/vet/console');
  if (!ctx.alive()) return;
  const { vet, queue, stats, upcoming } = data;

  ctx.body.innerHTML = `
    <header class="page-head">
      <div>
        <h1 class="page-title">${esc(vet.name)}，${greetingText()}</h1>
        <p class="page-sub">${esc(vet.deptName)} · ${esc(vet.title || '')} · 今日已排 ${queue.length} 位患者</p>
      </div>
      <div class="head-actions">
        <a class="btn ghost small" href="#/v/schedule">我的排班</a>
      </div>
    </header>

    <section class="stat-grid">
      <div class="stat-card"><span>今日预约</span><b>${stats.todayTotal}</b><small>位患者</small></div>
      <div class="stat-card warn"><span>候诊</span><b>${stats.waiting}</b><small>待接诊</small></div>
      <div class="stat-card stat-brand"><span>就诊中</span><b>${stats.inConsult}</b><small>正在进行</small></div>
      <div class="stat-card ok"><span>今日完成</span><b>${stats.finished}</b><small>累计 ${stats.finishedTotal}</small></div>
      <div class="stat-card money"><span>今日收入</span><b>${money(stats.todayRevenue)}</b><small>共 ${stats.patients} 位患者</small></div>
    </section>

    <section class="card">
      <header class="section-head"><h2>今日候诊队列</h2>
        <span class="muted">按取号顺序叫号</span></header>
      <div class="queue-list">
        ${queue.map((a) => `<article class="queue-item ${a.status === 'IN_CONSULT' ? 'active' : ''}">
          <div class="queue-no">${a.queueNo}</div>
          <div class="queue-main">
            <div class="queue-top">
              <b>${esc(a.petName)}</b>
              <small>${esc(SPECIES[a.petSpecies] || '')} ${a.petBreed ? '· ' + esc(a.petBreed) : ''}</small>
              ${badge(APPT_STATUS, a.status)}
            </div>
            <p class="queue-symptom">${esc(a.symptom || '未填写主诉')}</p>
            <p class="queue-meta">${esc(a.ownerName)} · ${esc(a.ownerPhone || '')} · ${esc(PERIOD[a.period] || '')} ${esc(fmtDate(a.workDate))}</p>
          </div>
          <div class="queue-actions">${statusActions(a)}</div>
        </article>`).join('') || emptyState('今天没有预约', '可以在排班页查看后续门诊安排')}
      </div>
    </section>

    <section class="card">
      <header class="section-head"><h2>接下来的排班</h2><span class="muted">未来 8 个时段</span></header>
      <div class="schedule-strip">
        ${upcoming.map((s) => `<div class="schedule-chip">
          <b>${dayLabel(s.workDate)}</b><small>${esc(s.periodText)}</small>
          <span>${s.booked}/${s.capacity}</span>
        </div>`).join('') || '<p class="muted">暂无排班</p>'}
      </div>
    </section>`;

  ctx.body.querySelectorAll('[data-checkin]').forEach((b) => b.addEventListener('click', async () => {
    const res = await withBusy(b, () => api(`/api/appointments/${b.dataset.checkin}/check-in`, { method: 'POST' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已签到', 'success');
    ctx.refresh();
  }));
  ctx.body.querySelectorAll('[data-start]').forEach((b) => b.addEventListener('click', async () => {
    const res = await withBusy(b, () => api(`/api/appointments/${b.dataset.start}/start`, { method: 'POST' }));
    if (!res.ok || !ctx.alive()) return;
    location.hash = '#/v/consult/' + b.dataset.start;
  }));
  ctx.body.querySelectorAll('[data-record]').forEach((b) => b.addEventListener('click', async () => {
    const a = await api(`/api/appointments/${b.dataset.record}`);
    if (!ctx.alive()) return;
    openRecord(a);
  }));
}

function greetingText() {
  const h = new Date().getHours();
  if (h < 6) return '辛苦了';
  if (h < 11) return '早上好';
  if (h < 14) return '中午好';
  if (h < 18) return '下午好';
  return '晚上好';
}

function openRecord(a) {
  openModal({
    title: a.petName + ' 的病历',
    width: 640,
    body: `<div class="record-modal">
      <div class="record-top">
        <span>${esc(a.apptNo)}</span><span>${esc(a.deptName)}</span><span>${esc(a.vetName)}</span>
      </div>
      <dl class="kv-grid">
        <div><dt>体温</dt><dd>${a.record?.temperature ?? '—'} ℃</dd></div>
        <div><dt>体重</dt><dd>${a.record?.weightKg ?? '—'} kg</dd></div>
        <div><dt>复诊日期</dt><dd>${a.record?.followUpDate || '—'}</dd></div>
      </dl>
      <div class="record-block"><dt>主诉</dt><p>${esc(a.record?.chiefComplaint || '—')}</p></div>
      <div class="record-block"><dt>诊断</dt><p class="strong">${esc(a.record?.diagnosis || '—')}</p></div>
      <div class="record-block"><dt>治疗</dt><p>${esc(a.record?.treatment || '—')}</p></div>
      <div class="record-block"><dt>医嘱</dt><p>${esc(a.record?.advice || '—')}</p></div>
      ${a.prescription ? `<div class="record-block"><dt>处方</dt>
        <div class="rx-list">${a.prescription.items.map((i) => `<div class="rx-item">
          <div><b>${esc(i.medicineName)}</b><small>${esc(i.spec || '')} × ${i.qty}</small><p>${esc(i.dosage || '')}</p></div>
          <span>${money(i.amount)}</span></div>`).join('')}</div></div>` : ''}
    </div>`
  });
}

/* ------------------------- 接诊 ------------------------- */

export async function consult(ctx) {
  const id = ctx.params[0];
  const a = await api(`/api/appointments/${id}`);
  if (!ctx.alive()) return;
  const pet = await api(`/api/pets/${a.petId}`).catch(() => null);
  if (!ctx.alive()) return;
  const medicines = await api('/api/medicines');
  if (!ctx.alive()) return;
  const rx = [];
  const [statusText, statusTone] = APPT_STATUS[a.status] || [a.status, 'muted'];

  if (a.status === 'FINISHED') {
    openRecord(a);
  }

  ctx.body.innerHTML = `
    <header class="page-head detail-head">
      <a class="back" href="#/v/console">${icon('back', 18)} 返回门诊</a>
      <span class="badge badge-${statusTone}">${esc(statusText)}</span>
    </header>

    <div class="consult-grid">
      <section class="card patient-card">
        <div class="patient-head">
          <span class="pet-avatar lg">${SPECIES_EMOJI[a.petSpecies] || '🐾'}</span>
          <div>
            <h1>${esc(a.petName)} <small>${esc(SPECIES[a.petSpecies] || '')}${a.petBreed ? ' · ' + esc(a.petBreed) : ''}</small></h1>
            <p>${esc(a.ownerName)} · ${esc(a.ownerPhone || '')}</p>
          </div>
          <div class="queue-tag"><b>${a.queueNo}</b><small>号</small></div>
        </div>
        <dl class="kv-grid">
          <div><dt>年龄</dt><dd>${pet ? ageText(pet.ageMonths) : '—'}</dd></div>
          <div><dt>体重</dt><dd>${pet?.weightKg ? pet.weightKg + ' kg' : '—'}</dd></div>
          <div><dt>过敏史</dt><dd class="danger-text">${esc(pet?.allergy || '无')}</dd></div>
          <div><dt>绝育</dt><dd>${pet?.sterilized ? '已绝育' : '未绝育'}</dd></div>
        </dl>
        <div class="symptom-box"><span>主诉</span><p>${esc(a.symptom || '未填写')}</p></div>
        ${pet?.note ? `<p class="pet-note">备注：${esc(pet.note)}</p>` : ''}
        ${a.status === 'BOOKED' ? `<button class="btn primary block" id="checkin">确认到院签到</button>` : ''}
        ${a.status === 'CHECKED_IN' ? `<button class="btn primary block" id="start">开始接诊</button>` : ''}
      </section>

      <section class="card">
        <h2 class="card-title">电子病历</h2>
        <label class="field"><span>主诉 *</span>
          <textarea id="chief" rows="2">${esc(a.symptom || '')}</textarea></label>
        <div class="field-row">
          <label class="field"><span>体温（℃）</span><input id="temperature" type="number" step="0.1" placeholder="38.5" /></label>
          <label class="field"><span>体重（kg）</span><input id="weight" type="number" step="0.1" value="${pet?.weightKg ?? ''}" /></label>
        </div>
        <label class="field"><span>诊断 *</span>
          <input id="diagnosis" placeholder="例如：急性胃肠炎" /></label>
        <label class="field"><span>治疗方案</span>
          <textarea id="treatment" rows="2" placeholder="止吐、补液、口服药物"></textarea></label>
        <label class="field"><span>医嘱</span>
          <textarea id="advice" rows="2" placeholder="少量多餐，48 小时后复诊"></textarea></label>
        <label class="field"><span>复诊日期</span><input id="followup" type="date" /></label>
      </section>

      <section class="card rx-card">
        <h2 class="card-title">处方 <span class="card-extra" id="rx-count">0 种</span></h2>
        <div class="med-search">
          <input id="med-search" placeholder="搜索药品名称或编码，点击添加" />
        </div>
        <div class="med-picker" id="med-picker"></div>
        <div class="rx-items" id="rx-items"><p class="muted">尚未添加药品</p></div>
        <div class="rx-total"><span>药费合计</span><b class="amount" id="rx-total">¥0.00</b></div>
        <div class="consult-foot">
          <button class="btn primary block" id="finish">完成接诊并生成账单</button>
          <p class="fine">提交后会自动生成病历、处方并扣减药品库存，同时生成待支付账单。</p>
        </div>
      </section>
    </div>`;

  const picker = ctx.body.querySelector('#med-picker');
  const rxBox = ctx.body.querySelector('#rx-items');
  const search = ctx.body.querySelector('#med-search');

  function paintPicker() {
    const kw = search.value.trim().toLowerCase();
    const list = medicines
      .filter((m) => m.status === 1)
      .filter((m) => !kw || m.name.toLowerCase().includes(kw) || (m.code || '').toLowerCase().includes(kw))
      .slice(0, 8);
    picker.innerHTML = list.map((m) => `<button class="med-chip" data-med="${m.id}" ${m.stock <= 0 ? 'disabled' : ''}>
      <b>${esc(m.name)}</b><small>${esc(m.spec || '')} · ${money(m.price)} · 库存 ${m.stock}</small></button>`).join('')
      || '<p class="muted small">没有匹配的药品</p>';
    picker.querySelectorAll('[data-med]').forEach((b) => b.addEventListener('click', () => {
      const med = medicines.find((m) => String(m.id) === b.dataset.med);
      if (rx.some((r) => r.medicineId === med.id)) {
        toast('该药品已在处方中', 'warn');
        return;
      }
      rx.push({ medicineId: med.id, name: med.name, spec: med.spec, unit: med.unit, price: Number(med.price), qty: 1, dosage: '', days: 3, stock: med.stock });
      paintRx();
    }));
  }

  function paintRx() {
    ctx.body.querySelector('#rx-count').textContent = rx.length + ' 种';
    if (!rx.length) {
      rxBox.innerHTML = '<p class="muted">尚未添加药品</p>';
    } else {
      rxBox.innerHTML = rx.map((r, idx) => `<div class="rx-edit" data-idx="${idx}">
        <div class="rx-edit-head"><b>${esc(r.name)}</b><small>${esc(r.spec || '')} · ${money(r.price)}/${esc(r.unit || '件')}</small>
          <button class="icon-btn tiny" data-remove="${idx}" aria-label="移除">✕</button></div>
        <div class="rx-edit-row">
          <label class="mini-field"><span>数量</span><input type="number" min="1" value="${r.qty}" data-qty="${idx}" /></label>
          <label class="mini-field"><span>天数</span><input type="number" min="1" value="${r.days}" data-days="${idx}" /></label>
          <label class="mini-field grow"><span>用法用量</span><input value="${esc(r.dosage)}" data-dosage="${idx}" placeholder="每次半片，每日 2 次" /></label>
        </div>
        <div class="rx-edit-sum">小计 <b>${money(r.qty * r.price)}</b> ${r.qty > r.stock ? '<em class="danger-text">超出库存</em>' : ''}</div>
      </div>`).join('');
      rxBox.querySelectorAll('[data-remove]').forEach((b) => b.addEventListener('click', () => {
        rx.splice(Number(b.dataset.remove), 1);
        paintRx();
      }));
      rxBox.querySelectorAll('[data-qty]').forEach((el) => el.addEventListener('input', () => {
        const idx = Number(el.dataset.qty);
        const qty = Math.min(999, Math.max(1, Number(el.value) || 1));
        rx[idx].qty = qty;
        if (el.value !== '' && Number(el.value) > 999) el.value = String(qty);
        updateRxRow(idx);
        paintRxTotal();
      }));
      rxBox.querySelectorAll('[data-days]').forEach((el) => el.addEventListener('input', () => {
        const idx = Number(el.dataset.days);
        const days = Math.min(365, Math.max(1, Number(el.value) || 1));
        rx[idx].days = days;
        if (el.value !== '' && Number(el.value) > 365) el.value = String(days);
      }));
      rxBox.querySelectorAll('[data-dosage]').forEach((el) => el.addEventListener('input', () => {
        rx[Number(el.dataset.dosage)].dosage = el.value;
      }));
    }
    paintRxTotal();
  }

  function updateRxRow(idx) {
    const row = rxBox.querySelector(`.rx-edit[data-idx="${idx}"]`);
    const r = rx[idx];
    if (!row || !r) return;
    const sum = row.querySelector('.rx-edit-sum');
    if (sum) {
      sum.innerHTML = `小计 <b>${money(r.qty * r.price)}</b> ${r.qty > r.stock ? '<em class="danger-text">超出库存</em>' : ''}`;
    }
  }

  function paintRxTotal() {
    const total = rx.reduce((s, r) => s + r.qty * r.price, 0);
    ctx.body.querySelector('#rx-total').textContent = money(total);
  }

  search.addEventListener('input', paintPicker);
  paintPicker();
  paintRx();

  const checkin = ctx.body.querySelector('#checkin');
  checkin?.addEventListener('click', async () => {
    const res = await withBusy(checkin, () => api(`/api/appointments/${id}/check-in`, { method: 'POST' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已签到', 'success');
    ctx.refresh();
  });
  const start = ctx.body.querySelector('#start');
  start?.addEventListener('click', async () => {
    const res = await withBusy(start, () => api(`/api/appointments/${id}/start`, { method: 'POST' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已开始接诊', 'success');
    ctx.refresh();
  });

  ctx.body.querySelector('#finish').addEventListener('click', async () => {
    if (a.status !== 'IN_CONSULT') {
      toast('请先开始接诊', 'warn');
      return;
    }
    const body = {
      chiefComplaint: ctx.body.querySelector('#chief').value.trim(),
      temperature: numOrNull(ctx.body.querySelector('#temperature').value),
      weightKg: numOrNull(ctx.body.querySelector('#weight').value),
      diagnosis: ctx.body.querySelector('#diagnosis').value.trim(),
      treatment: ctx.body.querySelector('#treatment').value.trim(),
      advice: ctx.body.querySelector('#advice').value.trim(),
      followUpDate: ctx.body.querySelector('#followup').value || null,
      items: rx.map((r) => ({ medicineId: r.medicineId, qty: r.qty, dosage: r.dosage, days: r.days }))
    };
    if (!body.chiefComplaint || !body.diagnosis) {
      toast('请填写主诉与诊断结论', 'warn');
      return;
    }
    if (rx.some((r) => r.qty > r.stock)) {
      toast('处方中有药品超出库存，请调整数量', 'warn');
      return;
    }
    if (!(await confirmDialog('完成后将生成病历与账单，且不能撤回。确定完成接诊吗？', { okText: '完成接诊' }))) return;
    if (!ctx.alive()) return;
    const btn = ctx.body.querySelector('#finish');
    const res = await withBusy(btn, () => api(`/api/appointments/${id}/finish`, { method: 'POST', body }), { text: '提交中…' });
    if (!res.ok || !ctx.alive()) return;
    const done = res.value;
    toast('接诊完成，账单已生成：' + money(done.bill?.totalAmount || 0), 'success', 3600);
    location.hash = '#/v/console';
  });
}

function numOrNull(v) {
  const n = Number(v);
  return v === '' || Number.isNaN(n) ? null : n;
}

/* ------------------------- 排班 ------------------------- */

export async function schedule(ctx) {
  const list = await api('/api/vet/schedules');
  if (!ctx.alive()) return;
  ctx.body.innerHTML = `
    <header class="page-head">
      <div><h1 class="page-title">我的排班</h1><p class="page-sub">未来 8 个门诊时段</p></div>
    </header>
    <section class="card">
      <div class="schedule-list">
        ${list.map((s) => `<div class="schedule-row">
          <div class="schedule-date"><b>${dayLabel(s.workDate)}</b><small>${esc(fmtDate(s.workDate))} ${weekday(s.workDate)}</small></div>
          <div class="schedule-period">${esc(s.periodText)}</div>
          <div class="schedule-bar"><span style="width:${s.capacity ? Math.min(100, (s.booked / s.capacity) * 100) : 0}%"></span></div>
          <div class="schedule-num">${s.booked}/${s.capacity}</div>
        </div>`).join('') || emptyState('暂无排班', '请联系管理员为你生成排班')}
      </div>
    </section>`;
}

/* ------------------------- 消息 / 我的 ------------------------- */

export async function messages(ctx) {
  const raw = ctx.query.get('type') || '';
  const type = ['APPOINTMENT', 'BILL', 'SYSTEM'].includes(raw) ? raw : '';
  const list = await api('/api/messages' + (type ? `?type=${type}` : ''));
  if (!ctx.alive()) return;
  const tabs = [['', '全部'], ['APPOINTMENT', '预约'], ['BILL', '账单'], ['SYSTEM', '系统']];
  ctx.body.innerHTML = `
    <header class="page-head">
      <div><h1 class="page-title">消息中心</h1><p class="page-sub">共 ${list.length} 条消息</p></div>
      <button class="btn ghost small" id="read-all">全部已读</button>
    </header>
    <div class="tabs">${tabs.map(([v, l]) =>
      `<a class="tab ${type === v ? 'active' : ''}" href="#/v/messages${v ? '?type=' + v : ''}" ${type === v ? 'aria-current="page"' : ''}>${l}</a>`).join('')}</div>
    <div class="msg-list">
      ${list.map((m) => `<article class="msg-item ${m.isRead ? '' : 'unread'}" data-msg="${m.id}"
        data-biz-type="${esc(m.bizType || '')}" data-biz-id="${m.bizId ?? ''}"
        tabindex="0" role="button" aria-label="${esc(m.title || '消息')}">
        <span class="msg-icon">${m.type === 'BILL' ? '💳' : m.type === 'APPOINTMENT' ? '🗓️' : '📢'}</span>
        <div class="msg-body"><div class="msg-top"><b>${esc(m.title)}</b><small>${fmtDT(m.createdAt)}</small></div>
        <p>${esc(m.content)}</p></div></article>`).join('') || emptyState('暂无消息')}
    </div>`;
  const readAll = ctx.body.querySelector('#read-all');
  readAll.addEventListener('click', async () => {
    const res = await withBusy(readAll, () => api('/api/messages/read-all', { method: 'POST' }), { text: '处理中…' });
    if (!res.ok || !ctx.alive()) return;
    ctx.body.querySelectorAll('.msg-item.unread').forEach((el) => el.classList.remove('unread'));
    clearUnread();
    toast('已全部已读', 'success');
  });

  const openMessage = async (el) => {
    if (el.classList.contains('unread')) {
      el.classList.remove('unread');
      bumpUnread(-1);
      try {
        await api(`/api/messages/${el.dataset.msg}/read`, { method: 'POST' });
      } catch {
        if (ctx.alive() && el.isConnected) {
          el.classList.add('unread');
          bumpUnread(1);
        }
        return;
      }
    }
    if (!ctx.alive()) return;
    // 医生端没有独立账单页，账单/预约相关消息统一回到今日门诊。
    if (el.dataset.bizType === 'BILL' || el.dataset.bizType === 'APPOINTMENT') ctx.go('/v/console');
  };

  ctx.body.querySelectorAll('[data-msg]').forEach((el) => {
    el.addEventListener('click', () => openMessage(el));
    el.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        openMessage(el);
      }
    });
  });
}

export async function profile(ctx) {
  const data = await api('/api/vet/console');
  if (!ctx.alive()) return;
  const user = session.user;
  const { vet, stats } = data;
  ctx.body.innerHTML = `
    <section class="profile-hero">
      <span class="avatar xl">${esc(initial(user.nickname, '医'))}</span>
      <h1>${esc(user.nickname)}</h1>
      <p>${esc(vet.deptName)} · ${esc(vet.title || '')} · ${esc(vet.specialty || '')}</p>
    </section>
    <section class="stat-row">
      <div><b>${stats.finishedTotal}</b><span>累计接诊</span></div>
      <div><b>${stats.todayTotal}</b><span>今日患者</span></div>
      <div><b>${money(stats.todayRevenue)}</b><span>今日收入</span></div>
    </section>
    <section class="card">
      <h2 class="card-title">执业信息</h2>
      <dl class="kv-grid">
        <div><dt>所属科室</dt><dd>${esc(vet.deptName)}</dd></div>
        <div><dt>职称</dt><dd>${esc(vet.title || '—')}</dd></div>
        <div><dt>诊费</dt><dd>${money(vet.consultFee)}</dd></div>
        <div><dt>每日号源</dt><dd>${vet.dailyQuota}</dd></div>
      </dl>
      <p class="record-time">${esc(vet.intro || '')}</p>
    </section>
    <section class="menu-list">
      <button class="menu-row" id="change-pwd"><span>🔒 修改密码</span>${icon('arrow', 16)}</button>
      <a class="menu-row" href="#/v/schedule"><span>🗓️ 我的排班</span>${icon('arrow', 16)}</a>
      <button class="menu-row" id="logout"><span>🚪 退出登录</span>${icon('arrow', 16)}</button>
    </section>
    <p class="version">宠康 PawCare · 医生工作台</p>`;

  ctx.body.querySelector('#change-pwd').addEventListener('click', () => openForm({
    title: '修改密码',
    fields: [
      { name: 'oldPassword', label: '原密码', type: 'password', required: true },
      { name: 'newPassword', label: '新密码', type: 'password', required: true, hint: '至少 6 位，需含字母和数字', pattern: '^(?=.*[A-Za-z])(?=.*\\d).+$' }
    ],
    onSubmit: async (data) => {
      await api('/api/auth/password', { method: 'PUT', body: data });
      if (!ctx.alive()) return;
      toast('密码已修改，请重新登录', 'success');
      setTimeout(() => logout(), 800);
    }
  }));
  ctx.body.querySelector('#logout').addEventListener('click', () => logout());
}
