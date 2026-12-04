import {
  api, session, esc, fmtDT, fmtDate, money, weekday, dayLabel, ageText,
  ymd, initial, withBusy, bumpUnread, clearUnread,
  SPECIES, SPECIES_EMOJI, GENDER, PERIOD, APPT_STATUS, BILL_STATUS, PAY_METHOD, MSG_TYPE,
  badge, icon, toast, openModal, openForm, confirmDialog, emptyState
} from '../core.js';

/* ------------------------- 小工具 ------------------------- */

function greeting() {
  const h = new Date().getHours();
  if (h < 6) return '夜深了';
  if (h < 11) return '早上好';
  if (h < 14) return '中午好';
  if (h < 18) return '下午好';
  return '晚上好';
}

function petEmoji(pet) {
  return SPECIES_EMOJI[pet?.species] || '🐾';
}

function apptCard(a, { compact = false } = {}) {
  const [text, tone] = APPT_STATUS[a.status] || [a.status, 'muted'];
  return `<a class="appt-card" href="#/u/appointments/${a.id}">
    <div class="appt-time">
      <b>${esc(PERIOD[a.period] || '')}</b>
      <span>${esc(fmtDate(a.workDate))}</span>
    </div>
    <div class="appt-main">
      <div class="appt-title">
        <span class="pet-dot">${petEmoji({ species: a.petSpecies })}</span>
        <b>${esc(a.petName)}</b>
        ${compact ? '' : `<span class="muted">· ${esc(a.deptName)} / ${esc(a.vetName)}</span>`}
      </div>
      <p class="appt-sub">${esc(a.symptom || '未填写症状')}</p>
      ${compact ? '' : `<p class="appt-sub">取号 ${a.queueNo} 号 · 诊费 ${money(a.fee)}</p>`}
    </div>
    <span class="badge badge-${tone}">${esc(text)}</span>
  </a>`;
}

/* ------------------------- 首页 ------------------------- */

export async function home(ctx) {
  const [pets, appts, notices] = await Promise.all([
    api('/api/pets'),
    api('/api/appointments'),
    api('/api/notices')
  ]);
  if (!ctx.alive()) return;
  // 只看今天及以后：历史上前一天签到后未完成的预约不应再被当作“下一次就诊”。
  const todayStr = ymd();
  const active = appts
    .filter((a) => ['BOOKED', 'CHECKED_IN', 'IN_CONSULT'].includes(a.status) && a.workDate >= todayStr)
    .sort((a, b) => (a.workDate + a.period).localeCompare(b.workDate + b.period))[0];
  const depts = await api('/api/departments');
  if (!ctx.alive()) return;

  ctx.body.innerHTML = `
    <section class="greet">
      <p class="greet-sub">${greeting()}，${esc(session.user?.nickname || '')}</p>
      <h1>今天也要照顾好毛孩子</h1>
      <p class="greet-note">${pets.length} 只宠物 · ${appts.length} 条就诊记录 · ${notices.length} 条院方公告</p>
    </section>

    ${active ? `
      <section class="hero-card">
        <div class="hero-top">
          <span class="hero-label">下一次就诊</span>
          ${badge(APPT_STATUS, active.status)}
        </div>
        <div class="hero-body">
          <div class="hero-avatar">${petEmoji({ species: active.petSpecies })}</div>
          <div>
            <h2>${esc(active.petName)} · ${esc(active.deptName)}</h2>
            <p>${esc(fmtDate(active.workDate))}（${weekday(active.workDate)}）${esc(PERIOD[active.period] || '')} · ${esc(active.vetName)}</p>
            <p class="hero-queue">取号 <b>${active.queueNo}</b> 号</p>
          </div>
        </div>
        <div class="hero-actions">
          <a class="btn ghost small" href="#/u/appointments/${active.id}">查看详情</a>
          ${active.status === 'BOOKED' ? `<button class="btn ghost small" data-cancel="${active.id}">取消预约</button>` : ''}
        </div>
      </section>` : `
      <section class="hero-card empty-hero">
        <div class="hero-avatar">🐾</div>
        <div>
          <h2>${pets.length ? '还没有进行中的预约' : '还没有宠物档案'}</h2>
          <p>${pets.length
            ? `为 ${esc(pets[0].name)} 安排一次门诊吧，随时可以取消。`
            : '先添加一只毛孩子的档案，就能预约挂号了。'}</p>
        </div>
        ${pets.length
          ? '<a class="btn primary small" href="#/u/book">立即预约</a>'
          : '<a class="btn primary small" href="#/u/pets">添加宠物</a>'}
      </section>`}

    <section class="quick-grid">
      <a class="quick-item" href="#/u/book"><span class="quick-icon">🩺</span><b>预约挂号</b><small>选科室医生</small></a>
      <a class="quick-item" href="#/u/pets"><span class="quick-icon">🐾</span><b>我的宠物</b><small>${pets.length} 只档案</small></a>
      <a class="quick-item" href="#/u/bills"><span class="quick-icon">💳</span><b>我的账单</b><small>在线支付</small></a>
      <a class="quick-item" href="#/u/messages"><span class="quick-icon">🔔</span><b>消息中心</b><small>就诊提醒</small></a>
    </section>

    <section class="section">
      <header class="section-head"><h2>科室导航</h2><a class="link" href="#/u/book">全部科室 ${icon('arrow', 14)}</a></header>
      <div class="dept-grid">
        ${depts.map((d) => `<a class="dept-card" href="#/u/book?dept=${d.id}">
          <span class="dept-icon">${esc(d.icon || '🏥')}</span>
          <b>${esc(d.name)}</b>
          <small>${d.vetCount} 位医生</small>
        </a>`).join('')}
      </div>
    </section>

    <section class="section">
      <header class="section-head"><h2>宠物档案</h2><a class="link" href="#/u/pets">管理 ${icon('arrow', 14)}</a></header>
      ${pets.length ? `<div class="pet-row">
        ${pets.map((p) => `<a class="pet-chip" href="#/u/pets">
          <span class="pet-avatar">${petEmoji(p)}</span>
          <span><b>${esc(p.name)}</b><small>${esc(SPECIES[p.species] || '')} · ${ageText(p.ageMonths)}</small></span>
        </a>`).join('')}
      </div>` : emptyState('还没有宠物档案', '先添加一只毛孩子，再预约挂号')}
    </section>

    <section class="section">
      <header class="section-head"><h2>健康公告</h2></header>
      <div class="notice-list">
        ${notices.slice(0, 3).map((n) => `<article class="notice-item">
          <span class="notice-dot"></span>
          <div><b>${esc(n.title)}</b><p>${esc(n.content)}</p>
          <small>${fmtDT(n.createdAt)}</small></div>
        </article>`).join('') || '<p class="muted">暂无公告</p>'}
      </div>
    </section>`;

  ctx.body.querySelectorAll('[data-cancel]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      if (!(await confirmDialog('取消后号源会释放，确定取消这次预约吗？', { danger: true, okText: '确定取消' }))) return;
      if (!ctx.alive()) return;
      const res = await withBusy(btn, () => api(`/api/appointments/${btn.dataset.cancel}/cancel`, {
        method: 'POST', body: { reason: '主人临时有事' }
      }));
      if (!res.ok || !ctx.alive()) return;
      toast('预约已取消', 'success');
      ctx.refresh();
    });
  });
}

/* ------------------------- 宠物档案 ------------------------- */

function petFields(p = {}) {
  return [
    { name: 'name', label: '宠物名字', required: true, value: p.name, placeholder: '例如：团子' },
    { name: 'species', label: '种类', type: 'select', required: true, value: p.species || 'CAT',
      options: Object.entries(SPECIES).map(([v, l]) => ({ value: v, label: l })) },
    { name: 'breed', label: '品种', value: p.breed, placeholder: '例如：英国短毛猫' },
    { name: 'gender', label: '性别', type: 'select', value: p.gender || 'U',
      options: Object.entries(GENDER).map(([v, l]) => ({ value: v, label: l })) },
    { name: 'birthday', label: '出生日期', type: 'date', value: p.birthday },
    { name: 'weightKg', label: '体重（kg）', type: 'number', step: '0.1', min: 0, value: p.weightKg },
    { name: 'allergy', label: '过敏史', value: p.allergy, placeholder: '没有可填“无”' },
    { name: 'sterilized', label: '已绝育', type: 'checkbox', value: !!p.sterilized },
    { name: 'note', label: '备注', type: 'textarea', value: p.note, colspan: 2, placeholder: '性格、注意事项等' }
  ];
}

export async function pets(ctx) {
  const pets = await api('/api/pets');
  if (!ctx.alive()) return;
  ctx.body.innerHTML = `
    <header class="page-head">
      <div><h1 class="page-title">我的宠物</h1><p class="page-sub">共 ${pets.length} 份健康档案</p></div>
      <button class="btn primary small" id="add-pet">${icon('plus', 16)} 添加宠物</button>
    </header>
    <div class="pet-list">
      ${pets.map((p) => `<article class="pet-card">
        <div class="pet-card-top">
          <span class="pet-avatar lg">${petEmoji(p)}</span>
          <div class="pet-card-info">
            <h3>${esc(p.name)}</h3>
            <p>${esc(SPECIES[p.species] || '')} ${p.breed ? '· ' + esc(p.breed) : ''} · ${esc(GENDER[p.gender] || '')}</p>
          </div>
          <div class="pet-card-actions">
            <button class="btn ghost tiny" data-edit="${p.id}">编辑</button>
            <button class="btn danger-ghost tiny" data-del="${p.id}">删除</button>
          </div>
        </div>
        <div class="pet-meta">
          <span><small>年龄</small><b>${ageText(p.ageMonths)}</b></span>
          <span><small>体重</small><b>${p.weightKg ? p.weightKg + ' kg' : '—'}</b></span>
          <span><small>绝育</small><b>${p.sterilized ? '是' : '否'}</b></span>
          <span><small>过敏</small><b>${esc(p.allergy || '无')}</b></span>
        </div>
        ${p.note ? `<p class="pet-note">${esc(p.note)}</p>` : ''}
      </article>`).join('') || emptyState('还没有宠物档案', '添加后即可预约挂号')}
    </div>`;

  const openPetForm = (pet) => openForm({
    title: pet ? '编辑宠物档案' : '添加宠物',
    fields: petFields(pet || {}),
    onSubmit: async (data) => {
      // 可选字段留空时统一传 null：后端 LocalDate 不接受空字符串。
      const body = {
        ...data,
        birthday: data.birthday || null,
        breed: data.breed || null,
        allergy: data.allergy || null,
        note: data.note || null,
        weightKg: data.weightKg === '' || data.weightKg === null || data.weightKg === undefined
          ? null : Number(data.weightKg)
      };
      if (pet) await api(`/api/pets/${pet.id}`, { method: 'PUT', body });
      else await api('/api/pets', { method: 'POST', body });
      if (!ctx.alive()) return;
      toast(pet ? '档案已更新' : '宠物已添加', 'success');
      ctx.refresh();
    }
  });

  ctx.body.querySelector('#add-pet').addEventListener('click', () => openPetForm(null));
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => {
    const pet = pets.find((p) => String(p.id) === b.dataset.edit);
    if (pet) openPetForm(pet);
  }));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('删除后档案不再展示，历史病历仍会保留。确定删除吗？', { danger: true, okText: '删除' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(b, () => api(`/api/pets/${b.dataset.del}`, { method: 'DELETE' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已删除', 'success');
    ctx.refresh();
  }));
}

/* ------------------------- 预约挂号 ------------------------- */

export async function book(ctx) {
  const [depts, pets] = await Promise.all([api('/api/departments'), api('/api/pets')]);
  if (!ctx.alive()) return;
  const requestedDept = Number(ctx.query.get('dept'));
  const state = {
    deptId: depts.some((d) => d.id === requestedDept) ? requestedDept : (depts[0]?.id ?? null),
    vetId: null,
    scheduleId: null,
    date: null,
    petId: pets[0]?.id ?? null,
    symptom: ''
  };
  let vets = [];
  let slots = [];
  let vetSeq = 0;
  let slotSeq = 0;

  ctx.body.innerHTML = `
    <header class="page-head">
      <div><h1 class="page-title">预约挂号</h1><p class="page-sub">选择科室、医生与就诊时间</p></div>
    </header>
    <div class="book-wrap">
      <div class="book-main">
        <section class="card step">
          <div class="step-head"><span class="step-no">1</span><h2>选择科室</h2></div>
          <div class="chip-row" id="dept-chips">
            ${depts.length ? depts.map((d) => `<button type="button" class="chip ${d.id === state.deptId ? 'active' : ''}"
              data-dept="${d.id}" aria-pressed="${d.id === state.deptId}">
              ${esc(d.icon || '🏥')} ${esc(d.name)}</button>`).join('')
              : '<p class="muted">暂无可预约科室，请稍后再试。</p>'}
          </div>
        </section>

        <section class="card step">
          <div class="step-head"><span class="step-no">2</span><h2>选择医生</h2></div>
          <div id="vet-list" class="vet-list">${depts.length
            ? '<div class="loading-line">加载医生…</div>'
            : '<p class="muted">暂无可预约科室</p>'}</div>
        </section>

        <section class="card step">
          <div class="step-head"><span class="step-no">3</span><h2>选择就诊时间</h2></div>
          <div id="slot-panel" class="slot-panel">${depts.length
            ? '<p class="muted">请先选择医生</p>'
            : '<p class="muted">请等待管理员开放科室与排班</p>'}</div>
        </section>

        <section class="card step">
          <div class="step-head"><span class="step-no">4</span><h2>就诊信息</h2></div>
          ${pets.length ? `
            <label class="field"><span>就诊宠物</span>
              <select id="pet-select">${pets.map((p) => `<option value="${p.id}">${esc(p.name)} · ${esc(SPECIES[p.species] || '')}</option>`).join('')}</select>
            </label>` : `<p class="muted">还没有宠物档案，<a class="link" href="#/u/pets">先去添加</a>。</p>`}
          <label class="field"><span>症状描述</span>
            <textarea id="symptom" rows="3" placeholder="例如：连续两天呕吐，精神一般，食欲下降">${esc(state.symptom)}</textarea>
          </label>
        </section>
      </div>

      <aside class="book-side">
        <div class="card summary" id="summary"></div>
        <p class="book-tip">预约成功后可在「预约」中查看取号与状态；如需取消，请提前操作，号源会释放给其他宠物。</p>
      </aside>
    </div>`;

  const vetList = ctx.body.querySelector('#vet-list');
  const slotPanel = ctx.body.querySelector('#slot-panel');
  const summary = ctx.body.querySelector('#summary');
  const symptom = ctx.body.querySelector('#symptom');
  const deptChips = ctx.body.querySelector('#dept-chips');

  symptom.addEventListener('input', () => { state.symptom = symptom.value; });
  ctx.body.querySelector('#pet-select')?.addEventListener('change', (e) => {
    state.petId = Number(e.target.value);
    paintSummary();
  });

  // P0：科室 chip 使用事件委托，点击后切换科室并重新加载医生/清空排班。
  deptChips?.addEventListener('click', async (e) => {
    const btn = e.target.closest('[data-dept]');
    if (!btn) return;
    const id = Number(btn.dataset.dept);
    if (!id || id === state.deptId) return;
    state.deptId = id;
    state.vetId = null;
    state.scheduleId = null;
    state.date = null;
    vets = [];
    slots = [];
    deptChips.querySelectorAll('[data-dept]').forEach((b) => {
      const on = b === btn;
      b.classList.toggle('active', on);
      b.setAttribute('aria-pressed', on ? 'true' : 'false');
    });
    paintSummary();
    await loadVets();
  });

  vetList.addEventListener('click', async (e) => {
    const retry = e.target.closest('[data-retry-vets]');
    if (retry) {
      await withBusy(retry, loadVets, { text: '重试中…' });
      return;
    }
    const btn = e.target.closest('[data-vet]');
    if (!btn) return;
    const id = Number(btn.dataset.vet);
    if (!id || id === state.vetId) return;
    state.vetId = id;
    state.scheduleId = null;
    state.date = null;
    paintVets();
    paintSummary();
    await loadSlots();
  });

  slotPanel.addEventListener('click', async (e) => {
    const retry = e.target.closest('[data-retry-slots]');
    if (retry) {
      await withBusy(retry, loadSlots, { text: '重试中…' });
      return;
    }
    const dateBtn = e.target.closest('[data-date]');
    if (dateBtn) {
      const d = dateBtn.dataset.date;
      state.date = d;
      const first = slots.find((s) => s.workDate === d && isUsable(s));
      state.scheduleId = first ? first.id : null;
      paintSlots();
      paintSummary();
      return;
    }
    const slotBtn = e.target.closest('[data-slot]');
    if (slotBtn && !slotBtn.disabled) {
      state.scheduleId = Number(slotBtn.dataset.slot);
      paintSlots();
      paintSummary();
    }
  });

  function expired(s) {
    const now = new Date();
    const minutes = now.getHours() * 60 + now.getMinutes();
    return s.workDate === ymd(now) &&
      ((s.period === 'AM' && minutes >= 690) || (s.period === 'PM' && minutes >= 990));
  }

  function isUsable(s) {
    return s.remaining > 0 && s.status === 1 && !expired(s);
  }

  async function loadVets() {
    const seq = ++vetSeq;
    state.vetId = null;
    state.scheduleId = null;
    state.date = null;
    vets = [];
    slots = [];
    vetList.innerHTML = '<div class="loading-line">加载医生…</div>';
    slotPanel.innerHTML = '<p class="muted">请选择医生查看排班</p>';
    paintSummary();
    try {
      const data = await api(`/api/vets?deptId=${encodeURIComponent(state.deptId)}`);
      if (seq !== vetSeq || !ctx.alive()) return;
      vets = Array.isArray(data) ? data : [];
      state.vetId = vets[0]?.id || null;
      paintVets();
      if (state.vetId) {
        await loadSlots();
      } else {
        slotPanel.innerHTML = '<p class="muted">该科室暂无可预约医生</p>';
        paintSummary();
      }
    } catch (err) {
      if (seq !== vetSeq || !ctx.alive()) return;
      vets = [];
      slots = [];
      state.vetId = null;
      vetList.innerHTML = `<div class="load-error"><p>医生列表加载失败</p>
        <small>${esc(err.message || '请稍后重试')}</small>
        <button type="button" class="btn ghost small" data-retry-vets>重试</button></div>`;
      slotPanel.innerHTML = '<p class="muted">医生加载失败，暂时无法选择排班</p>';
      paintSummary();
    }
  }

  function paintVets() {
    vetList.innerHTML = vets.length ? vets.map((v) => `
      <button type="button" class="vet-card ${v.id === state.vetId ? 'active' : ''}" data-vet="${v.id}" aria-pressed="${v.id === state.vetId}">
        <span class="avatar">${esc(initial(v.name, '医'))}</span>
        <span class="vet-info">
          <b>${esc(v.name)} <small>${esc(v.title || '医师')}</small></b>
          <em>${esc(v.specialty || '全科诊疗')}</em>
          <i>诊费 ${money(v.consultFee)} · 今日已约 ${v.todayAppointments} 人</i>
        </span>
      </button>`).join('') : '<p class="muted">该科室暂无可预约医生</p>';
  }

  async function loadSlots() {
    const seq = ++slotSeq;
    const vetId = state.vetId;
    if (!vetId) {
      slots = [];
      paintSlots();
      paintSummary();
      return;
    }
    slotPanel.innerHTML = '<div class="loading-line">加载排班…</div>';
    try {
      const data = await api(`/api/vets/${vetId}/schedules?days=7`);
      if (seq !== slotSeq || vetId !== state.vetId || !ctx.alive()) return;
      slots = Array.isArray(data) ? data : [];
      const dates = [...new Set(slots.map((s) => s.workDate))];
      if (!dates.includes(state.date)) state.date = dates[0] || null;
      paintSlots();
      paintSummary();
    } catch (err) {
      if (seq !== slotSeq || vetId !== state.vetId || !ctx.alive()) return;
      slots = [];
      state.scheduleId = null;
      slotPanel.innerHTML = `<div class="load-error"><p>排班加载失败</p>
        <small>${esc(err.message || '请稍后重试')}</small>
        <button type="button" class="btn ghost small" data-retry-slots>重试</button></div>`;
      paintSummary();
    }
  }

  function paintSlots() {
    if (!slots.length) {
      slotPanel.innerHTML = '<p class="muted">该医生近 7 天暂无排班</p>';
      return;
    }
    const dates = [...new Set(slots.map((s) => s.workDate))];
    if (!dates.includes(state.date)) state.date = dates[0];
    const current = state.date;
    if (!state.scheduleId || !slots.some((s) => s.id === state.scheduleId && isUsable(s))) {
      const firstFree = slots.find((s) => s.workDate === current && isUsable(s));
      state.scheduleId = firstFree ? firstFree.id : null;
    }
    slotPanel.innerHTML = `
      <div class="date-strip">
        ${dates.map((d) => `<button type="button" class="date-chip ${d === current ? 'active' : ''}"
          data-date="${esc(d)}" aria-pressed="${d === current}">
          <b>${dayLabel(d)}</b><small>${weekday(d)}</small></button>`).join('')}
      </div>
      <div class="period-row">
        ${slots.filter((s) => s.workDate === current).map((s) => {
          const disabled = !isUsable(s);
          const label = expired(s) ? '已截止' : (s.status !== 1 ? '停诊' : (s.remaining <= 0 ? '已约满' : '余 ' + s.remaining + ' 号'));
          return `<button type="button" class="period-card ${s.id === state.scheduleId ? 'active' : ''}"
            data-slot="${s.id}" ${disabled ? 'disabled' : ''}>
            <b>${esc(s.periodText)}</b>
            <span>${label}</span>
            <small>${esc(s.vetName)}</small>
          </button>`;
        }).join('')}
      </div>`;
  }

  function paintSummary() {
    const dept = depts.find((d) => d.id === state.deptId);
    const vet = vets.find((v) => v.id === state.vetId);
    const slot = slots.find((s) => s.id === state.scheduleId);
    const pet = pets.find((p) => p.id === state.petId);
    const canSubmit = !!slot && !!pet && !!state.deptId;
    const label = !depts.length ? '暂无可预约科室'
      : !pets.length ? '请先添加宠物'
        : slot ? '确认预约' : '请选择就诊时间';
    summary.innerHTML = `
      <h3>预约确认</h3>
      <dl class="summary-list">
        <div><dt>科室</dt><dd>${esc(dept?.name || '—')}</dd></div>
        <div><dt>医生</dt><dd>${esc(vet?.name || '—')} ${vet ? `<small>${esc(vet.title || '')}</small>` : ''}</dd></div>
        <div><dt>时间</dt><dd>${slot ? `${esc(fmtDate(slot.workDate))} ${esc(slot.periodText)}` : '—'}</dd></div>
        <div><dt>宠物</dt><dd>${esc(pet?.name || '—')}</dd></div>
        <div><dt>诊费</dt><dd class="amount">${money(vet?.consultFee || 0)}</dd></div>
      </dl>
      <button type="button" class="btn primary block" id="submit-book" ${canSubmit ? '' : 'disabled'}>${label}</button>
      <p class="fine">提交后号源立即锁定，请按预约时间提前 10 分钟到院签到。</p>
      ${!pets.length ? '<p class="fine">还没有宠物档案，<a class="link" href="#/u/pets">先去添加</a>。</p>' : ''}`;
    summary.querySelector('#submit-book').addEventListener('click', submit);
  }

  async function submit() {
    const btn = summary.querySelector('#submit-book');
    if (!state.scheduleId || !state.petId) return;
    const res = await withBusy(btn, () => api('/api/appointments', {
      method: 'POST',
      body: { petId: state.petId, scheduleId: state.scheduleId, symptom: state.symptom }
    }), { text: '提交中…' });
    if (!res.ok || !ctx.alive()) return;
    const appt = res.value;
    toast('预约成功，取号 ' + appt.queueNo + ' 号', 'success');
    location.hash = '#/u/appointments/' + appt.id;
  }

  paintSummary();
  if (depts.length) await loadVets();
}

/* ------------------------- 预约列表与详情 ------------------------- */

export async function appointments(ctx) {
  const raw = ctx.query.get('status') || '';
  const status = ['BOOKED', 'FINISHED', 'CANCELLED'].includes(raw) ? raw : '';
  const list = await api('/api/appointments' + (status ? `?status=${status}` : ''));
  if (!ctx.alive()) return;
  const tabs = [['', '全部'], ['BOOKED', '待就诊'], ['FINISHED', '已完成'], ['CANCELLED', '已取消']];

  ctx.body.innerHTML = `
    <header class="page-head">
      <div><h1 class="page-title">我的预约</h1><p class="page-sub">共 ${list.length} 条记录</p></div>
      <a class="btn primary small" href="#/u/book">${icon('plus', 16)} 新预约</a>
    </header>
    <div class="tabs">
      ${tabs.map(([v, l]) => `<a class="tab ${status === v ? 'active' : ''}" href="#/u/appointments${v ? '?status=' + v : ''}" ${status === v ? 'aria-current="page"' : ''}>${l}</a>`).join('')}
    </div>
    <div class="appt-list">
      ${list.map((a) => apptCard(a, { compact: false })).join('') || emptyState('暂无预约记录', '去预约一次门诊吧')}
    </div>`;
}

export async function appointmentDetail(ctx) {
  const id = ctx.params[0];
  const a = await api(`/api/appointments/${id}`);
  if (!ctx.alive()) return;
  const [text, tone] = APPT_STATUS[a.status] || [a.status, 'muted'];
  const canCancel = a.status === 'BOOKED';
  const bill = a.bill;

  ctx.body.innerHTML = `
    <header class="page-head detail-head">
      <a class="back" href="#/u/appointments">${icon('back', 18)} 返回</a>
      <span class="badge badge-${tone}">${esc(text)}</span>
    </header>

    <section class="card detail-hero">
      <div class="detail-pet">
        <span class="pet-avatar lg">${petEmoji({ species: a.petSpecies })}</span>
        <div><h1>${esc(a.petName)} <small>${esc(SPECIES[a.petSpecies] || '')}</small></h1>
        <p>${esc(a.apptNo)}</p></div>
      </div>
      <dl class="kv-grid">
        <div><dt>科室</dt><dd>${esc(a.deptName)}</dd></div>
        <div><dt>医生</dt><dd>${esc(a.vetName)} ${esc(a.vetTitle || '')}</dd></div>
        <div><dt>就诊时间</dt><dd>${esc(fmtDate(a.workDate))} ${esc(PERIOD[a.period] || '')}</dd></div>
        <div><dt>取号</dt><dd><b class="queue-number">${a.queueNo}</b> 号</dd></div>
        <div><dt>诊费</dt><dd>${money(a.fee)}</dd></div>
        <div><dt>提交时间</dt><dd>${fmtDT(a.createdAt)}</dd></div>
      </dl>
      <div class="symptom-box"><span>主诉</span><p>${esc(a.symptom || '未填写')}</p></div>
      ${canCancel ? `<button class="btn danger-ghost block" id="cancel-btn">取消预约</button>` : ''}
    </section>

    <section class="card">
      <h2 class="card-title">进度</h2>
      <ol class="timeline">
        ${(a.logs || []).map((l) => `<li>
          <span class="tl-dot"></span>
          <div><b>${esc(APPT_STATUS[l.toStatus]?.[0] || l.toStatus)}</b>
          <p>${esc(l.remark || '')}</p><small>${fmtDT(l.createdAt)}</small></div>
        </li>`).join('') || '<li class="muted">暂无进度记录</li>'}
      </ol>
    </section>

    ${a.record ? `
      <section class="card">
        <h2 class="card-title">电子病历</h2>
        <div class="record-top">
          <span>体温 <b>${a.record.temperature ?? '—'} ℃</b></span>
          <span>体重 <b>${a.record.weightKg ?? '—'} kg</b></span>
          <span>复诊 <b>${a.record.followUpDate || '—'}</b></span>
        </div>
        <div class="record-block"><dt>主诉</dt><p>${esc(a.record.chiefComplaint)}</p></div>
        <div class="record-block"><dt>诊断</dt><p class="strong">${esc(a.record.diagnosis)}</p></div>
        <div class="record-block"><dt>治疗方案</dt><p>${esc(a.record.treatment || '—')}</p></div>
        <div class="record-block"><dt>医嘱</dt><p>${esc(a.record.advice || '—')}</p></div>
        <p class="record-time">由 ${esc(a.vetName)} 于 ${fmtDT(a.record.createdAt)} 记录</p>
      </section>` : ''}

    ${a.prescription ? `
      <section class="card">
        <h2 class="card-title">处方 <span class="card-extra">${a.prescription.items.length} 种药品</span></h2>
        <div class="rx-list">
          ${a.prescription.items.map((i) => `<div class="rx-item">
            <div><b>${esc(i.medicineName)}</b><small>${esc(i.spec || '')} × ${i.qty}${esc(i.unit || '')}</small>
            <p>${esc(i.dosage || '')}${i.days ? ` · 共 ${i.days} 天` : ''}</p></div>
            <span class="amount">${money(i.amount)}</span>
          </div>`).join('')}
        </div>
        <div class="rx-total"><span>药费合计</span><b class="amount">${money(a.prescription.totalAmount)}</b></div>
      </section>` : ''}

    ${bill ? `
      <section class="card bill-card">
        <h2 class="card-title">费用账单 ${badge(BILL_STATUS, bill.status)}</h2>
        <dl class="bill-lines">
          <div><dt>诊费</dt><dd>${money(bill.consultFee)}</dd></div>
          <div><dt>药费</dt><dd>${money(bill.medicineFee)}</dd></div>
          <div class="bill-total"><dt>合计</dt><dd class="amount">${money(bill.totalAmount)}</dd></div>
        </dl>
        ${bill.status === 'UNPAID' ? `<button class="btn primary block" id="pay-btn">立即支付 ${money(bill.totalAmount)}</button>`
          : `<p class="paid-note">已于 ${fmtDT(bill.paidAt)} 通过 ${esc(PAY_METHOD[bill.payMethod] || bill.payMethod || '')} 支付</p>`}
      </section>` : ''}`;

  ctx.body.querySelector('#cancel-btn')?.addEventListener('click', async (e) => {
    const btn = e.currentTarget;
    if (!(await confirmDialog('取消后号源会释放，确定取消吗？', { danger: true, okText: '确定取消' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(btn, () => api(`/api/appointments/${id}/cancel`, {
      method: 'POST', body: { reason: '主人取消' }
    }));
    if (!res.ok || !ctx.alive()) return;
    toast('预约已取消', 'success');
    ctx.refresh();
  });

  ctx.body.querySelector('#pay-btn')?.addEventListener('click', () => openPay(bill, ctx));
}

export function openPay(bill, ctx) {
  let method = 'WECHAT';
  const modal = openModal({
    title: '支付账单',
    width: 440,
    body: `<div class="pay-box">
      <p class="pay-amount">${money(bill.totalAmount)}</p>
      <p class="pay-sub">${esc(bill.petName || '')} · ${esc(bill.billNo)}</p>
      <div class="pay-methods">
        ${Object.entries(PAY_METHOD).map(([v, l]) => `<button class="pay-method ${v === method ? 'active' : ''}" data-pay="${v}">
          ${l}</button>`).join('')}
      </div>
      <p class="fine">课程演示环境不接入真实支付，点击确认即视为支付成功。</p>
    </div>`,
    actions: [
      { label: '取消', class: 'ghost' },
      {
        label: '确认支付',
        class: 'primary',
        onClick: async ({ close }) => {
          const btn = modal.el.querySelector('.modal-foot .btn.primary');
          const res = await withBusy(btn, () => api(`/api/bills/${bill.id}/pay`, {
            method: 'POST', body: { payMethod: method }
          }), { text: '支付中…' });
          if (!res.ok) return;
          close();
          toast('支付成功', 'success');
          if (ctx.alive()) ctx.refresh();
        }
      }
    ]
  });
  modal.el.querySelectorAll('[data-pay]').forEach((b) => b.addEventListener('click', () => {
    method = b.dataset.pay;
    modal.el.querySelectorAll('[data-pay]').forEach((x) => x.classList.toggle('active', x === b));
  }));
}

/* ------------------------- 账单 ------------------------- */

export async function bills(ctx) {
  const raw = ctx.query.get('status') || '';
  const status = ['UNPAID', 'PAID'].includes(raw) ? raw : '';
  let list;
  let all;
  if (status) {
    [list, all] = await Promise.all([
      api(`/api/bills?status=${status}`),
      api('/api/bills')
    ]);
  } else {
    list = await api('/api/bills');
    all = list;
  }
  if (!ctx.alive()) return;
  // 汇总必须用全量账单，不能随筛选条件失真。
  const unpaid = (all || []).filter((b) => b.status === 'UNPAID');
  const total = unpaid.reduce((s, b) => s + Number(b.totalAmount), 0);
  const tabs = [['', '全部'], ['UNPAID', '待支付'], ['PAID', '已支付']];

  ctx.body.innerHTML = `
    <header class="page-head">
      <div><h1 class="page-title">我的账单</h1><p class="page-sub">待支付 ${unpaid.length} 笔 · 合计 ${money(total)}</p></div>
    </header>
    <div class="tabs">
      ${tabs.map(([v, l]) => `<a class="tab ${status === v ? 'active' : ''}" href="#/u/bills${v ? '?status=' + v : ''}" ${status === v ? 'aria-current="page"' : ''}>${l}</a>`).join('')}
    </div>
    <div class="bill-list">
      ${list.map((b) => `<article class="bill-row">
        <div class="bill-row-main">
          <div class="bill-row-top"><b>${esc(b.petName)}</b>${badge(BILL_STATUS, b.status)}</div>
          <p>${esc(b.billNo)} · ${fmtDT(b.createdAt)}</p>
          <p class="bill-breakdown">诊费 ${money(b.consultFee)} + 药费 ${money(b.medicineFee)}</p>
        </div>
        <div class="bill-row-side">
          <b class="amount">${money(b.totalAmount)}</b>
          ${b.status === 'UNPAID' ? `<button class="btn primary tiny" data-pay-bill="${b.id}">去支付</button>`
            : `<small class="muted">${esc(PAY_METHOD[b.payMethod] || '')}</small>`}
        </div>
      </article>`).join('') || emptyState('暂无账单', '就诊完成后会自动生成费用账单')}
    </div>`;

  ctx.body.querySelectorAll('[data-pay-bill]').forEach((btn) => btn.addEventListener('click', () => {
    openPay(list.find((b) => String(b.id) === btn.dataset.payBill), ctx);
  }));
}

/* ------------------------- 消息 ------------------------- */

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
    <div class="tabs">
      ${tabs.map(([v, l]) => `<a class="tab ${type === v ? 'active' : ''}" href="#/u/messages${v ? '?type=' + v : ''}" ${type === v ? 'aria-current="page"' : ''}>${l}</a>`).join('')}
    </div>
    <div class="msg-list">
      ${list.map((m) => `<article class="msg-item ${m.isRead ? '' : 'unread'}" data-msg="${m.id}"
        data-biz-type="${esc(m.bizType || '')}" data-biz-id="${m.bizId ?? ''}"
        tabindex="0" role="button" aria-label="${esc(m.title || '消息')}，${esc(MSG_TYPE[m.type] || m.type)}">
        <span class="msg-icon">${m.type === 'BILL' ? '💳' : m.type === 'APPOINTMENT' ? '🗓️' : '📢'}</span>
        <div class="msg-body">
          <div class="msg-top"><b>${esc(m.title)}</b><small>${fmtDT(m.createdAt)}</small></div>
          <p>${esc(m.content)}</p>
          <span class="msg-tag">${esc(MSG_TYPE[m.type] || m.type)}</span>
        </div>
      </article>`).join('') || emptyState('暂无消息', '预约状态变化会在这里通知你')}
    </div>`;

  const readAll = ctx.body.querySelector('#read-all');
  readAll.addEventListener('click', async () => {
    const res = await withBusy(readAll, () => api('/api/messages/read-all', { method: 'POST' }), { text: '处理中…' });
    if (!res.ok || !ctx.alive()) return;
    ctx.body.querySelectorAll('.msg-item.unread').forEach((el) => el.classList.remove('unread'));
    clearUnread();
    toast('已全部标记为已读', 'success');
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
    const bizType = el.dataset.bizType;
    const bizId = Number(el.dataset.bizId);
    if (bizType === 'BILL') ctx.go('/u/bills');
    else if (bizType === 'APPOINTMENT' && bizId) ctx.go('/u/appointments/' + bizId);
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

/* ------------------------- 我的 ------------------------- */

export async function profile(ctx) {
  const user = session.user;
  const [pets, appts, bills] = await Promise.all([
    api('/api/pets'), api('/api/appointments'), api('/api/bills')
  ]);
  if (!ctx.alive()) return;
  const unpaid = bills.filter((b) => b.status === 'UNPAID').length;

  ctx.body.innerHTML = `
    <section class="profile-hero">
      <span class="avatar xl">${esc(initial(user.nickname, '宠'))}</span>
      <h1>${esc(user.nickname)}</h1>
      <p>@${esc(user.username)} · ${esc(user.phone || '未填写手机号')}</p>
    </section>

    <section class="stat-row">
      <div><b>${pets.length}</b><span>宠物</span></div>
      <div><b>${appts.length}</b><span>预约</span></div>
      <div><b>${unpaid}</b><span>待支付</span></div>
    </section>

    <section class="menu-list">
      <button class="menu-row" id="edit-profile"><span>👤 个人资料</span>${icon('arrow', 16)}</button>
      <button class="menu-row" id="change-pwd"><span>🔒 修改密码</span>${icon('arrow', 16)}</button>
      <a class="menu-row" href="#/u/pets"><span>🐾 宠物档案</span>${icon('arrow', 16)}</a>
      <a class="menu-row" href="#/u/bills"><span>💳 账单记录</span>${icon('arrow', 16)}</a>
      <button class="menu-row" id="about"><span>ℹ️ 关于宠康</span>${icon('arrow', 16)}</button>
    </section>

    <button class="btn danger-ghost block" id="logout">退出登录</button>
    <p class="version">宠康 PawCare v1.0 · Spring Boot 3.5 / H2 / JWT</p>`;

  ctx.body.querySelector('#edit-profile').addEventListener('click', () => openForm({
    title: '个人资料',
    fields: [
      { name: 'nickname', label: '昵称', required: true, value: user.nickname },
      { name: 'phone', label: '手机号', value: user.phone, pattern: '^$|^1[3-9]\\d{9}$', placeholder: '选填，11 位手机号' }
    ],
    onSubmit: async (data) => {
      const updated = await api('/api/auth/profile', { method: 'PUT', body: data });
      session.update(updated);
      if (!ctx.alive()) return;
      toast('资料已更新', 'success');
      ctx.refresh();
    }
  }));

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
      setTimeout(() => doLogout(), 800);
    }
  }));

  ctx.body.querySelector('#about').addEventListener('click', () => openModal({
    title: '关于宠康',
    width: 440,
    body: `<div class="about-box">
      <div class="about-logo">🐾</div>
      <h3>宠康 PawCare 宠物医院管理系统</h3>
      <p>课程大作业 · 基于 Spring Boot 的三端一体宠物医院系统</p>
      <ul>
        <li>宠物主人：建档、预约、查看病历与账单</li>
        <li>医生：叫号接诊、电子病历、处方开立</li>
        <li>管理员：排班、药品、用户与数据看板</li>
      </ul>
      <p class="fine">技术栈：Spring Boot 3.5 · Spring Security · JPA · WebSocket · 零构建 ES Module 前端</p>
    </div>`
  }));

  ctx.body.querySelector('#logout').addEventListener('click', () => doLogout());
}

export function doLogout() {
  session.clear();
  window.dispatchEvent(new CustomEvent('pawcare:logout'));
  location.hash = '#/login';
}
