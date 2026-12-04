import {
  api, esc, fmtDT, fmtDate, money, weekday, dayLabel, ymd, addDays, withBusy,
  APPT_STATUS, BILL_STATUS, ROLE_TEXT, SPECIES, PERIOD, PAY_METHOD, NOTICE_TYPE,
  badge, icon, toast, openModal, openForm, confirmDialog, emptyState, session
} from '../core.js';

/** 带登录态下载 CSV：<a href> 无法携带 Authorization，改为 fetch + Blob。 */
async function downloadCsv(url, filename) {
  const res = await fetch(url, { headers: { Authorization: 'Bearer ' + session.token } });
  if (!res.ok) throw new Error('导出失败（HTTP ' + res.status + '）');
  const blob = await res.blob();
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(link.href), 3000);
}

const today = () => ymd();
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

function pageHead(title, sub, action = '') {
  return `<header class="page-head">
    <div><h1 class="page-title">${esc(title)}</h1><p class="page-sub">${esc(sub)}</p></div>
    ${action ? `<div class="head-actions">${action}</div>` : ''}
  </header>`;
}

function table(headers, rows, empty = '暂无数据') {
  if (!rows.length) return emptyState(empty);
  return `<div class="table-wrap"><table class="data-table">
    <thead><tr>${headers.map((h) => `<th>${h}</th>`).join('')}</tr></thead>
    <tbody>${rows.join('')}</tbody></table></div>`;
}

/* ------------------------- 数据看板 ------------------------- */

export async function dashboard(ctx) {
  const data = await api('/api/admin/dashboard');
  if (!ctx.alive()) return;
  const o = data.overview;
  const maxAppt = Math.max(1, ...data.trend.map((t) => t.appointments));
  const maxDept = Math.max(1, ...data.deptStats.map((d) => d.count));

  ctx.body.innerHTML = `
    ${pageHead('数据看板', '今日经营概览与近 7 天趋势',
      `<button class="btn ghost small" id="daily-tasks">执行每日任务</button>
       <button class="btn ghost small" id="refresh">刷新</button>`)}
    <section class="kpi-grid">
      <div class="kpi"><span>今日预约</span><b>${o.todayAppointments}</b><small>等待中 ${o.waitingCount}</small></div>
      <div class="kpi accent"><span>今日收入</span><b>${money(o.todayRevenue)}</b><small>本月 ${money(o.monthRevenue)}</small></div>
      <div class="kpi warn"><span>待支付账单</span><b>${o.unpaidBills}</b><small>需跟进</small></div>
      <div class="kpi danger"><span>库存预警</span><b>${o.lowStockCount}</b><small>低于预警线</small></div>
      <div class="kpi"><span>宠物档案</span><b>${o.petCount}</b><small>${o.ownerCount} 位主人</small></div>
      <div class="kpi"><span>累计预约</span><b>${o.totalAppointments}</b><small>${o.vetCount} 位医生</small></div>
    </section>

    <div class="admin-grid two">
      <section class="card">
        <header class="section-head"><h2>近 7 天预约趋势</h2><span class="muted">柱高代表预约量</span></header>
        <div class="bar-chart">
          ${data.trend.map((t) => `<div class="bar-col" title="${esc(`${t.date}：${t.appointments} 个预约，收入 ${money(t.revenue)}`)}">
            <div class="bar-wrap"><span class="bar" style="height:${Math.max(6, (t.appointments / maxAppt) * 100)}%">
              <i>${t.appointments}</i></span></div>
            <small>${esc(String(t.date).slice(5))}</small>
          </div>`).join('')}
        </div>
      </section>

      <section class="card">
        <header class="section-head"><h2>科室接诊分布</h2><span class="muted">近 7 天</span></header>
        <div class="dept-bars">
          ${data.deptStats.map((d) => `<div class="dept-bar">
            <span class="dept-bar-name">${esc(d.deptName)}</span>
            <div class="dept-bar-track"><i style="width:${Math.max(4, (d.count / maxDept) * 100)}%"></i></div>
            <b>${d.count}</b>
          </div>`).join('') || '<p class="muted">暂无数据</p>'}
        </div>
      </section>
    </div>

    <section class="card">
      <header class="section-head"><h2>最近预约</h2><a class="link" href="#/admin/appointments">查看全部 ${icon('arrow', 14)}</a></header>
      ${table(['编号', '宠物', '主人', '医生', '就诊时间', '状态'], data.recent.map((a) => `<tr>
        <td class="mono">${esc(a.apptNo)}</td>
        <td>${esc(a.petName)}</td>
        <td>${esc(a.ownerName)}</td>
        <td>${esc(a.vetName)}</td>
        <td>${esc(fmtDate(a.workDate))} ${esc(PERIOD[a.period] || '')}</td>
        <td>${badge(APPT_STATUS, a.status)}</td>
      </tr>`))}
    </section>

    <section class="card">
      <header class="section-head"><h2>药品库存预警</h2><a class="link" href="#/admin/medicines">去补货 ${icon('arrow', 14)}</a></header>
      ${table(['药品', '规格', '当前库存', '预警线'], data.lowStockList.map((m) => `<tr class="row-warn">
        <td><b>${esc(m.name)}</b><small class="muted"> ${esc(m.code)}</small></td>
        <td>${esc(m.spec || '—')}</td>
        <td class="danger-text"><b>${m.stock}</b> ${esc(m.unit || '')}</td>
        <td>${m.warnStock}</td>
      </tr>`))}
    </section>`;

  ctx.body.querySelector('#refresh').addEventListener('click', () => ctx.refresh());
  ctx.body.querySelector('#daily-tasks').addEventListener('click', async (e) => {
    const btn = e.currentTarget;
    if (!(await confirmDialog('将标记爽约预约，并发送就诊 / 复诊提醒，重复执行不会重复发送。继续？', { okText: '执行' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(btn, () => api('/api/admin/maintenance/daily-tasks', { method: 'POST' }), { text: '执行中…' });
    if (!res.ok || !ctx.alive()) return;
    const r = res.value;
    toast(`每日任务完成：爽约 ${r.noShow}，就诊提醒 ${r.visitReminders}，复诊提醒 ${r.followUpReminders}`, 'success', 4000);
    ctx.refresh();
  });
}

/* ------------------------- 预约管理 ------------------------- */

export async function appointments(ctx) {
  const raw = ctx.query.get('status') || '';
  const status = ['BOOKED', 'CHECKED_IN', 'IN_CONSULT', 'FINISHED', 'CANCELLED'].includes(raw) ? raw : '';
  const list = await api('/api/admin/appointments' + (status ? `?status=${status}` : ''));
  if (!ctx.alive()) return;
  const tabs = [['', '全部'], ['BOOKED', '待就诊'], ['CHECKED_IN', '已签到'], ['IN_CONSULT', '就诊中'], ['FINISHED', '已完成'], ['CANCELLED', '已取消']];

  ctx.body.innerHTML = `
    ${pageHead('预约管理', `共 ${list.length} 条预约记录`)}
    <div class="tabs">
      ${tabs.map(([v, l]) => `<a class="tab ${status === v ? 'active' : ''}" href="#/admin/appointments${v ? '?status=' + v : ''}" ${status === v ? 'aria-current="page"' : ''}>${l}</a>`).join('')}
    </div>
    <section class="card">
      ${table(['编号', '宠物 / 主人', '科室 / 医生', '就诊时间', '取号', '状态', '操作'], list.map((a) => `<tr>
        <td class="mono">${esc(a.apptNo)}</td>
        <td><b>${esc(a.petName)}</b><small class="muted"> / ${esc(a.ownerName)}</small></td>
        <td>${esc(a.deptName)}<small class="muted"> / ${esc(a.vetName)}</small></td>
        <td>${esc(fmtDate(a.workDate))} ${esc(PERIOD[a.period] || '')}</td>
        <td>${a.queueNo}</td>
        <td>${badge(APPT_STATUS, a.status)}</td>
        <td class="ops"><button class="btn ghost tiny" data-view="${a.id}">详情</button>
          ${a.status === 'BOOKED' ? `<button class="btn ghost tiny" data-checkin="${a.id}">签到</button>` : ''}
          ${['BOOKED', 'CHECKED_IN'].includes(a.status) ? `<button class="btn danger-ghost tiny" data-cancel="${a.id}">取消</button>` : ''}</td>
      </tr>`))}
    </section>`;

  const openDetail = async (id) => {
    const a = await api(`/api/appointments/${id}`);
    if (!ctx.alive()) return;
    openModal({
      title: '预约详情 · ' + a.apptNo,
      width: 680,
      body: `<div class="detail-modal">
        <div class="record-top">
          ${badge(APPT_STATUS, a.status)}
          <span>${esc(a.petName)}（${esc(SPECIES[a.petSpecies] || '')}）</span>
          <span>${esc(a.ownerName)} ${esc(a.ownerPhone || '')}</span>
        </div>
        <dl class="kv-grid">
          <div><dt>科室</dt><dd>${esc(a.deptName)}</dd></div>
          <div><dt>医生</dt><dd>${esc(a.vetName)} ${esc(a.vetTitle || '')}</dd></div>
          <div><dt>就诊时间</dt><dd>${esc(fmtDate(a.workDate))} ${esc(PERIOD[a.period] || '')}</dd></div>
          <div><dt>取号</dt><dd>${a.queueNo} 号</dd></div>
          <div><dt>诊费</dt><dd>${money(a.fee)}</dd></div>
          <div><dt>提交时间</dt><dd>${fmtDT(a.createdAt)}</dd></div>
        </dl>
        <div class="record-block"><dt>主诉</dt><p>${esc(a.symptom || '—')}</p></div>
        ${a.record ? `<div class="record-block"><dt>诊断</dt><p class="strong">${esc(a.record.diagnosis)}</p></div>
          <div class="record-block"><dt>治疗</dt><p>${esc(a.record.treatment || '—')}</p></div>` : ''}
        ${a.prescription ? `<div class="record-block"><dt>处方</dt>
          <div class="rx-list">${a.prescription.items.map((i) => `<div class="rx-item">
            <div><b>${esc(i.medicineName)}</b><small> × ${i.qty}</small></div><span>${money(i.amount)}</span></div>`).join('')}
          </div></div>` : ''}
        ${a.bill ? `<div class="record-block"><dt>账单</dt>
          <p>${money(a.bill.totalAmount)} ${badge(BILL_STATUS, a.bill.status)}
          ${a.bill.status === 'PAID' ? `<small class="muted">（${esc(PAY_METHOD[a.bill.payMethod] || '')} ${fmtDT(a.bill.paidAt)}）</small>` : ''}</p></div>` : ''}
        <div class="record-block"><dt>进度</dt>
          <ol class="timeline compact">${a.logs.map((l) => `<li><span class="tl-dot"></span>
            <div><b>${esc(APPT_STATUS[l.toStatus]?.[0] || l.toStatus)}</b>
            <p>${esc(l.remark || '')}</p><small>${fmtDT(l.createdAt)}</small></div></li>`).join('')}</ol>
        </div>
      </div>`,
      actions: ['BOOKED', 'CHECKED_IN'].includes(a.status) ? [
        ...(a.status === 'BOOKED' ? [{ label: '前台签到', class: 'primary', onClick: async ({ close, root }) => {
          if (!(await confirmDialog('确认为该预约办理签到？', { okText: '签到' }))) return;
          if (!ctx.alive()) return;
          const btn = root.querySelector('.modal-foot .btn.primary');
          const res = await withBusy(btn, () => api(`/api/appointments/${id}/check-in`, { method: 'POST' }));
          if (!res.ok) return;
          close();
          toast('已签到', 'success');
          if (ctx.alive()) ctx.refresh();
        } }] : []),
        { label: '取消预约', class: 'danger', onClick: async ({ close, root }) => {
          if (!(await confirmDialog('确认取消该预约？号源将释放。', { danger: true, okText: '确定取消' }))) return;
          if (!ctx.alive()) return;
          const btn = root.querySelector('.modal-foot .btn.danger');
          const res = await withBusy(btn, () => api(`/api/appointments/${id}/cancel`, {
            method: 'POST', body: { reason: '管理员取消' }
          }));
          if (!res.ok) return;
          close();
          toast('预约已取消', 'success');
          if (ctx.alive()) ctx.refresh();
        } }
      ] : []
    });
  };

  ctx.body.querySelectorAll('[data-view]').forEach((b) => b.addEventListener('click', () => openDetail(b.dataset.view)));
  ctx.body.querySelectorAll('[data-checkin]').forEach((b) => b.addEventListener('click', async () => {
    const res = await withBusy(b, () => api(`/api/appointments/${b.dataset.checkin}/check-in`, { method: 'POST' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已签到', 'success');
    ctx.refresh();
  }));
  ctx.body.querySelectorAll('[data-cancel]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('确认取消该预约？号源将释放。', { danger: true, okText: '确定取消' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(b, () => api(`/api/appointments/${b.dataset.cancel}/cancel`, {
      method: 'POST', body: { reason: '管理员取消' }
    }));
    if (!res.ok || !ctx.alive()) return;
    toast('预约已取消', 'success');
    ctx.refresh();
  }));
}

/* ------------------------- 科室管理 ------------------------- */

export async function departments(ctx) {
  const list = await api('/api/admin/departments');
  if (!ctx.alive()) return;
  ctx.body.innerHTML = `
    ${pageHead('科室管理', `共 ${list.length} 个科室`, `<button class="btn primary small" id="add">${icon('plus', 16)} 新增科室</button>`)}
    <section class="card">
      ${table(['科室', '编码', '简介', '医生数', '排序', '状态', '操作'], list.map((d) => `<tr>
        <td><b>${esc(d.icon || '🏥')} ${esc(d.name)}</b></td>
        <td class="mono">${esc(d.code)}</td>
        <td class="wrap">${esc(d.description || '—')}</td>
        <td>${d.vetCount}</td>
        <td>${d.sortNo}</td>
        <td>${d.status === 1 ? '<span class="badge badge-ok">启用</span>' : '<span class="badge badge-muted">停用</span>'}</td>
        <td class="ops"><button class="btn ghost tiny" data-edit="${d.id}">编辑</button>
          <button class="btn danger-ghost tiny" data-del="${d.id}">删除</button></td>
      </tr>`))}
    </section>`;

  const form = (d) => openForm({
    title: d ? '编辑科室' : '新增科室',
    fields: [
      { name: 'name', label: '科室名称', required: true, value: d?.name },
      { name: 'code', label: '科室编码', required: true, value: d?.code, hint: '英文大写，如 NEIKE' },
      { name: 'icon', label: '图标（emoji）', value: d?.icon || '🏥' },
      { name: 'sortNo', label: '排序', type: 'number', value: d?.sortNo ?? 0 },
      { name: 'description', label: '简介', type: 'textarea', colspan: 2, value: d?.description },
      { name: 'status', label: '状态', type: 'select', value: d?.status ?? 1,
        options: [{ value: 1, label: '启用' }, { value: 0, label: '停用' }] }
    ],
    onSubmit: async (data) => {
      const body = { ...data, sortNo: Number(data.sortNo || 0), status: Number(data.status) };
      if (d) await api(`/api/admin/departments/${d.id}`, { method: 'PUT', body });
      else await api('/api/admin/departments', { method: 'POST', body });
      if (!ctx.alive()) return;
      toast(d ? '科室已更新' : '科室已创建', 'success');
      ctx.refresh();
    }
  });

  ctx.body.querySelector('#add').addEventListener('click', () => form(null));
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => form(list.find((d) => String(d.id) === b.dataset.edit))));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('删除科室前请确认没有在职医生。确定删除？', { danger: true, okText: '删除' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(b, () => api(`/api/admin/departments/${b.dataset.del}`, { method: 'DELETE' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已删除', 'success');
    ctx.refresh();
  }));
}

/* ------------------------- 医生管理 ------------------------- */

export async function vets(ctx) {
  const [list, depts] = await Promise.all([api('/api/admin/vets'), api('/api/admin/departments')]);
  if (!ctx.alive()) return;
  const deptOptions = depts.map((d) => ({ value: d.id, label: d.name }));

  ctx.body.innerHTML = `
    ${pageHead('医生管理', `共 ${list.length} 位医生`, `<button class="btn primary small" id="add">${icon('plus', 16)} 新增医生</button>`)}
    <section class="card">
      ${table(['医生', '科室', '职称', '擅长', '诊费', '今日预约', '状态', '操作'], list.map((v) => `<tr>
        <td><b>${esc(v.name)}</b><small class="muted"> ${esc(v.phone || '')}</small></td>
        <td>${esc(v.deptName)}</td>
        <td>${esc(v.title || '—')}</td>
        <td class="wrap">${esc(v.specialty || '—')}</td>
        <td>${money(v.consultFee)}</td>
        <td>${v.todayAppointments}</td>
        <td>${v.status === 1 ? '<span class="badge badge-ok">在诊</span>' : '<span class="badge badge-muted">停诊</span>'}</td>
        <td class="ops"><button class="btn ghost tiny" data-edit="${v.id}">编辑</button>
          <button class="btn ${v.status === 1 ? 'danger-ghost' : 'ghost'} tiny" data-toggle="${v.id}">${v.status === 1 ? '停诊' : '在诊'}</button>
          <a class="btn ghost tiny" href="#/admin/schedules?vet=${v.id}">排班</a></td>
      </tr>`))}
    </section>`;

  const editForm = (v) => openForm({
    title: v ? '编辑医生' : '新增医生',
    intro: v ? '' : '新增医生会同时创建登录账号，医生可用该账号登录工作台。',
    fields: v ? [
      { name: 'name', label: '姓名', required: true, value: v.name },
      { name: 'phone', label: '手机号', value: v.phone, pattern: '^$|^1[3-9]\\d{9}$', placeholder: '选填，11 位手机号' },
      { name: 'deptId', label: '科室', type: 'select', required: true, value: v.deptId, options: deptOptions },
      { name: 'title', label: '职称', value: v.title },
      { name: 'consultFee', label: '诊费（元）', type: 'number', step: '0.01', value: v.consultFee },
      { name: 'dailyQuota', label: '每日号源', type: 'number', value: v.dailyQuota },
      { name: 'specialty', label: '擅长方向', value: v.specialty, colspan: 2 },
      { name: 'intro', label: '简介', type: 'textarea', colspan: 2, value: v.intro },
      { name: 'status', label: '状态', type: 'select', value: v.status,
        options: [{ value: 1, label: '在诊' }, { value: 0, label: '停诊' }] }
    ] : [
      { name: 'username', label: '登录账号', required: true },
      { name: 'password', label: '初始密码', type: 'password', required: true, hint: '至少 6 位，需含字母和数字', pattern: '^(?=.*[A-Za-z])(?=.*\\d).+$' },
      { name: 'name', label: '姓名', required: true },
      { name: 'phone', label: '手机号', pattern: '^$|^1[3-9]\\d{9}$', placeholder: '选填，11 位手机号' },
      { name: 'deptId', label: '科室', type: 'select', required: true, options: deptOptions },
      { name: 'title', label: '职称', value: '主治医师' },
      { name: 'consultFee', label: '诊费（元）', type: 'number', step: '0.01', value: 50 },
      { name: 'dailyQuota', label: '每日号源', type: 'number', value: 16 },
      { name: 'specialty', label: '擅长方向', colspan: 2 },
      { name: 'intro', label: '简介', type: 'textarea', colspan: 2 }
    ],
    onSubmit: async (data) => {
      const body = {
        ...data,
        deptId: Number(data.deptId),
        consultFee: data.consultFee === '' ? null : Number(data.consultFee),
        dailyQuota: data.dailyQuota === '' ? null : Number(data.dailyQuota),
        status: data.status === undefined ? undefined : Number(data.status)
      };
      if (v) await api(`/api/admin/vets/${v.id}`, { method: 'PUT', body });
      else await api('/api/admin/vets', { method: 'POST', body });
      if (!ctx.alive()) return;
      toast(v ? '医生信息已更新' : '医生已创建', 'success');
      ctx.refresh();
    }
  });

  ctx.body.querySelector('#add').addEventListener('click', () => editForm(null));
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => editForm(list.find((v) => String(v.id) === b.dataset.edit))));
  ctx.body.querySelectorAll('[data-toggle]').forEach((b) => b.addEventListener('click', async () => {
    const v = list.find((item) => String(item.id) === b.dataset.toggle);
    const next = v.status === 1 ? 0 : 1;
    if (!(await confirmDialog(`确定将「${v.name}」改为${next === 1 ? '在诊' : '停诊'}？`, { okText: '确定' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(b, () => api(`/api/admin/vets/${v.id}`, {
      method: 'PUT',
      body: {
        deptId: v.deptId, name: v.name, phone: v.phone, title: v.title,
        specialty: v.specialty, intro: v.intro, consultFee: v.consultFee,
        dailyQuota: v.dailyQuota, status: next
      }
    }));
    if (!res.ok || !ctx.alive()) return;
    toast(next === 1 ? '已恢复在诊' : '已停诊', 'success');
    ctx.refresh();
  }));
}

/* ------------------------- 排班管理 ------------------------- */

export async function schedules(ctx) {
  // 所有 hash query 先做白名单校验，再拼进 API 与 HTML，避免 DOM XSS。
  const rawVet = ctx.query.get('vet') || '';
  const vetId = /^\d+$/.test(rawVet) ? rawVet : '';
  const rawFrom = ctx.query.get('from') || '';
  const rawTo = ctx.query.get('to') || '';
  const from = DATE_RE.test(rawFrom) ? rawFrom : today();
  const to = DATE_RE.test(rawTo) ? rawTo : addDays(from, 6);
  const [vets, list] = await Promise.all([
    api('/api/admin/vets'),
    api(`/api/admin/schedules?from=${from}&to=${to}${vetId ? '&vetId=' + vetId : ''}`)
  ]);
  if (!ctx.alive()) return;

  ctx.body.innerHTML = `
    ${pageHead('排班管理', `${fmtDate(from)} 至 ${fmtDate(to)} 共 ${list.length} 个时段`,
      `<button class="btn primary small" id="generate">${icon('plus', 16)} 批量生成排班</button>`)}
    <section class="card filter-bar">
      <form id="filter-form" class="filter-row">
        <label class="field inline"><span>医生</span>
          <select name="vet"><option value="">全部医生</option>
            ${vets.map((v) => `<option value="${v.id}" ${String(v.id) === vetId ? 'selected' : ''}>${esc(v.name)}（${esc(v.deptName)}）</option>`).join('')}
          </select></label>
        <label class="field inline"><span>开始</span><input type="date" name="from" value="${esc(from)}" /></label>
        <label class="field inline"><span>结束</span><input type="date" name="to" value="${esc(to)}" /></label>
        <button class="btn ghost small" type="submit">查询</button>
      </form>
    </section>
    <section class="card">
      ${table(['医生', '日期', '时段', '号源', '已约', '剩余', '状态', '操作'], list.map((s) => `<tr>
        <td><b>${esc(s.vetName)}</b><small class="muted"> ${esc(s.deptName)}</small></td>
        <td>${fmtDate(s.workDate)} <small class="muted">${weekday(s.workDate)}</small></td>
        <td>${esc(s.periodText)}</td>
        <td>${s.capacity}</td>
        <td>${s.booked}</td>
        <td>${s.remaining}</td>
        <td>${s.status === 1 ? '<span class="badge badge-ok">开放</span>' : '<span class="badge badge-muted">停诊</span>'}</td>
        <td class="ops"><button class="btn ghost tiny" data-toggle="${s.id}" data-status="${s.status}">${s.status === 1 ? '停诊' : '开放'}</button>
          <button class="btn danger-ghost tiny" data-del="${s.id}">删除</button></td>
      </tr>`))}
    </section>`;

  ctx.body.querySelector('#filter-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const f = new FormData(e.target);
    const params = new URLSearchParams();
    const vet = String(f.get('vet') || '');
    const fromVal = String(f.get('from') || '');
    const toVal = String(f.get('to') || '');
    if (/^\d+$/.test(vet)) params.set('vet', vet);
    if (DATE_RE.test(fromVal)) params.set('from', fromVal);
    if (DATE_RE.test(toVal)) params.set('to', toVal);
    location.hash = '#/admin/schedules' + (params.toString() ? '?' + params.toString() : '');
  });

  ctx.body.querySelector('#generate').addEventListener('click', () => openForm({
    title: '批量生成排班',
    intro: '按医生每日上午 / 下午各生成一个时段，已存在的时段会自动跳过。',
    fields: [
      { name: 'vetId', label: '医生', type: 'select', required: true,
        options: vets.map((v) => ({ value: v.id, label: `${v.name}（${v.deptName}）` })) },
      { name: 'startDate', label: '起始日期', type: 'date', required: true, value: today() },
      { name: 'days', label: '生成天数', type: 'number', value: 7, min: 1, max: 14 },
      { name: 'capacity', label: '每时段号源', type: 'number', value: 8, min: 1, max: 60 }
    ],
    onSubmit: async (data) => {
      const res = await api('/api/admin/schedules/generate', {
        method: 'POST',
        body: {
          vetId: Number(data.vetId), startDate: data.startDate,
          days: Number(data.days || 7), capacity: Number(data.capacity || 8)
        }
      });
      if (!ctx.alive()) return;
      toast('已生成 ' + res.created + ' 个时段', 'success');
      ctx.refresh();
    }
  }));

  ctx.body.querySelectorAll('[data-toggle]').forEach((b) => b.addEventListener('click', async () => {
    if (!ctx.alive()) return;
    const status = Number(b.dataset.status) === 1 ? 0 : 1;
    const res = await withBusy(b, () => api(`/api/admin/schedules/${b.dataset.toggle}`, { method: 'PUT', body: { status } }));
    if (!res.ok || !ctx.alive()) return;
    toast(status ? '已开放' : '已停诊', 'success');
    ctx.refresh();
  }));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('删除排班后不可恢复，已有预约的时段不能删除。确定？', { danger: true, okText: '删除' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(b, () => api(`/api/admin/schedules/${b.dataset.del}`, { method: 'DELETE' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已删除', 'success');
    ctx.refresh();
  }));
}

/* ------------------------- 药品库存 ------------------------- */

export async function medicines(ctx) {
  const list = await api('/api/admin/medicines');
  if (!ctx.alive()) return;
  const form = (m) => openForm({
    title: m ? '编辑药品' : '新增药品',
    fields: [
      { name: 'name', label: '药品名称', required: true, value: m?.name },
      { name: 'code', label: '编码', value: m?.code, placeholder: '留空自动生成' },
      { name: 'category', label: '类别', value: m?.category, placeholder: '抗生素 / 消化系统…' },
      { name: 'spec', label: '规格', value: m?.spec, placeholder: '0.25g×10片' },
      { name: 'unit', label: '单位', value: m?.unit || '盒' },
      { name: 'price', label: '单价（元）', type: 'number', step: '0.01', required: true, value: m?.price },
      { name: 'stock', label: '库存', type: 'number', required: true, value: m?.stock ?? 0 },
      { name: 'warnStock', label: '预警线', type: 'number', value: m?.warnStock ?? 10 },
      { name: 'manufacturer', label: '生产厂家', value: m?.manufacturer, colspan: 2 },
      { name: 'status', label: '状态', type: 'select', value: m?.status ?? 1,
        options: [{ value: 1, label: '在用' }, { value: 0, label: '停用' }] }
    ],
    onSubmit: async (data) => {
      const body = {
        ...data,
        price: Number(data.price), stock: Number(data.stock),
        warnStock: Number(data.warnStock || 10), status: Number(data.status)
      };
      if (m) await api(`/api/admin/medicines/${m.id}`, { method: 'PUT', body });
      else await api('/api/admin/medicines', { method: 'POST', body });
      if (!ctx.alive()) return;
      toast(m ? '药品已更新' : '药品已新增', 'success');
      ctx.refresh();
    }
  });

  ctx.body.innerHTML = `
    ${pageHead('药品库存', `共 ${list.length} 种药品，${list.filter((m) => m.lowStock).length} 种低于预警线`,
      `<button class="btn primary small" id="add">${icon('plus', 16)} 新增药品</button>`)}
    <section class="card filter-bar">
      <div class="search-box">${icon('search', 16)}<input id="med-kw" placeholder="搜索名称 / 编码" /></div>
      <label class="check-line"><input type="checkbox" id="only-low" /> 只看库存预警</label>
    </section>
    <section class="card" id="med-table"></section>`;

  function paint() {
    const kw = ctx.body.querySelector('#med-kw').value.trim().toLowerCase();
    const onlyLow = ctx.body.querySelector('#only-low').checked;
    const rows = list
      .filter((m) => !kw || m.name.toLowerCase().includes(kw) || (m.code || '').toLowerCase().includes(kw))
      .filter((m) => !onlyLow || m.lowStock)
      .map((m) => `<tr class="${m.lowStock ? 'row-warn' : ''}">
        <td><b>${esc(m.name)}</b><small class="muted mono"> ${esc(m.code)}</small></td>
        <td>${esc(m.category || '—')}</td>
        <td>${esc(m.spec || '—')}</td>
        <td>${money(m.price)}</td>
        <td>${m.stock} ${esc(m.unit || '')} ${m.lowStock ? '<span class="badge badge-danger">偏低</span>' : ''}</td>
        <td>${m.warnStock}</td>
        <td>${m.status === 1 ? '<span class="badge badge-ok">在用</span>' : '<span class="badge badge-muted">停用</span>'}</td>
        <td class="ops"><button class="btn ghost tiny" data-edit="${m.id}">编辑</button>
          <button class="btn ghost tiny" data-restock="${m.id}">入库</button>
          <button class="btn danger-ghost tiny" data-del="${m.id}">停用</button></td>
      </tr>`);
    ctx.body.querySelector('#med-table').innerHTML = table(
      ['药品', '类别', '规格', '单价', '库存', '预警线', '状态', '操作'], rows);
    bind();
  }

  function bind() {
    ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => form(list.find((m) => String(m.id) === b.dataset.edit))));
    ctx.body.querySelectorAll('[data-restock]').forEach((b) => b.addEventListener('click', () => {
      const m = list.find((x) => String(x.id) === b.dataset.restock);
      openForm({
        title: '药品入库 · ' + m.name,
        fields: [{ name: 'qty', label: '入库数量', type: 'number', required: true, value: 20, min: 1 }],
        submitText: '确认入库',
        onSubmit: async (data) => {
          await api(`/api/admin/medicines/${m.id}/restock`, { method: 'POST', body: { qty: Number(data.qty) } });
          if (!ctx.alive()) return;
          toast('入库成功', 'success');
          ctx.refresh();
        }
      });
    }));
    ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
      if (!(await confirmDialog('停用后医生开方时将不能选择该药品。确定停用？', { danger: true, okText: '停用' }))) return;
      if (!ctx.alive()) return;
      const res = await withBusy(b, () => api(`/api/admin/medicines/${b.dataset.del}`, { method: 'DELETE' }));
      if (!res.ok || !ctx.alive()) return;
      toast('已停用', 'success');
      ctx.refresh();
    }));
  }

  ctx.body.querySelector('#add').addEventListener('click', () => form(null));
  ctx.body.querySelector('#med-kw').addEventListener('input', paint);
  ctx.body.querySelector('#only-low').addEventListener('change', paint);
  paint();
}

/* ------------------------- 用户管理 ------------------------- */

export async function users(ctx) {
  const list = await api('/api/admin/users');
  if (!ctx.alive()) return;
  ctx.body.innerHTML = `
    ${pageHead('用户管理', `共 ${list.length} 个账号`)}
    <section class="card">
      ${table(['账号', '昵称', '角色', '手机号', '宠物 / 科室', '状态', '注册时间', '操作'], list.map((u) => `<tr>
        <td class="mono">${esc(u.username)}</td>
        <td><b>${esc(u.nickname)}</b></td>
        <td><span class="role-pill role-${u.role}">${esc(ROLE_TEXT[u.role] || u.role)}</span></td>
        <td>${esc(u.phone || '—')}</td>
        <td>${u.role === 'OWNER' ? u.petCount + ' 只宠物' : (u.deptName || '—')}</td>
        <td>${u.status === 1 ? '<span class="badge badge-ok">正常</span>' : '<span class="badge badge-danger">已禁用</span>'}</td>
        <td>${esc(u.createdAt || '—')}</td>
        <td class="ops">
          <button class="btn ghost tiny" data-pwd="${u.id}" data-name="${esc(u.username)}">重置密码</button>
          ${u.role === 'ADMIN' ? '' : `<button class="btn ${u.status === 1 ? 'danger-ghost' : 'ghost'} tiny" data-toggle="${u.id}">
            ${u.status === 1 ? '禁用' : '启用'}</button>`}
        </td>
      </tr>`))}
    </section>`;

  ctx.body.querySelectorAll('[data-toggle]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('切换账号状态后立即生效，确定继续？', { okText: '确定' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(b, () => api(`/api/admin/users/${b.dataset.toggle}/status`, { method: 'PUT' }));
    if (!res.ok || !ctx.alive()) return;
    toast('状态已更新', 'success');
    ctx.refresh();
  }));
  ctx.body.querySelectorAll('[data-pwd]').forEach((b) => b.addEventListener('click', () => openForm({
    title: '重置密码 · ' + b.dataset.name,
    fields: [{ name: 'password', label: '新密码', type: 'password', required: true, hint: '至少 6 位，需含字母和数字', pattern: '^(?=.*[A-Za-z])(?=.*\\d).+$' }],
    onSubmit: async (data) => {
      await api(`/api/admin/users/${b.dataset.pwd}/password`, { method: 'PUT', body: { password: data.password } });
      if (!ctx.alive()) return;
      toast('密码已重置', 'success');
    }
  })));
}

/* ------------------------- 公告管理 ------------------------- */

export async function notices(ctx) {
  const list = await api('/api/admin/notices');
  if (!ctx.alive()) return;
  const form = (n) => openForm({
    title: n ? '编辑公告' : '发布公告',
    fields: [
      { name: 'title', label: '标题', required: true, value: n?.title },
      { name: 'type', label: '类型', type: 'select', value: n?.type || 'SYSTEM',
        options: Object.entries(NOTICE_TYPE).map(([v, l]) => ({ value: v, label: l })) },
      { name: 'content', label: '内容', type: 'textarea', rows: 5, required: true, colspan: 2, value: n?.content },
      { name: 'status', label: '状态', type: 'select', value: n?.status ?? 1,
        options: [{ value: 1, label: '发布' }, { value: 0, label: '下架' }] }
    ],
    onSubmit: async (data) => {
      const body = { ...data, status: Number(data.status) };
      if (n) await api(`/api/admin/notices/${n.id}`, { method: 'PUT', body });
      else await api('/api/admin/notices', { method: 'POST', body });
      if (!ctx.alive()) return;
      toast(n ? '公告已更新' : '公告已发布', 'success');
      ctx.refresh();
    }
  });

  ctx.body.innerHTML = `
    ${pageHead('公告管理', `共 ${list.length} 条公告`,
      `<button class="btn primary small" id="add">${icon('plus', 16)} 发布公告</button>`)}
    <section class="notice-admin">
      ${list.map((n) => `<article class="notice-admin-item">
        <div class="notice-admin-top">
          <span class="badge badge-info">${esc(NOTICE_TYPE[n.type] || n.type)}</span>
          <b>${esc(n.title)}</b>
          ${n.status === 1 ? '' : '<span class="badge badge-muted">已下架</span>'}
          <small>${fmtDT(n.createdAt)}</small>
        </div>
        <p>${esc(n.content)}</p>
        <div class="ops"><button class="btn ghost tiny" data-edit="${n.id}">编辑</button>
          <button class="btn danger-ghost tiny" data-del="${n.id}">删除</button></div>
      </article>`).join('') || emptyState('还没有公告')}
    </section>`;

  ctx.body.querySelector('#add').addEventListener('click', () => form(null));
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => form(list.find((n) => String(n.id) === b.dataset.edit))));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('确定删除这条公告？', { danger: true, okText: '删除' }))) return;
    if (!ctx.alive()) return;
    const res = await withBusy(b, () => api(`/api/admin/notices/${b.dataset.del}`, { method: 'DELETE' }));
    if (!res.ok || !ctx.alive()) return;
    toast('已删除', 'success');
    ctx.refresh();
  }));
}

/* ------------------------- 账单管理（退费） ------------------------- */

export async function bills(ctx) {
  const raw = ctx.query.get('status') || '';
  const status = ['UNPAID', 'PAID', 'REFUNDED'].includes(raw) ? raw : '';
  const list = await api('/api/bills' + (status ? `?status=${status}` : ''));
  if (!ctx.alive()) return;
  const tabs = [['', '全部'], ['UNPAID', '待支付'], ['PAID', '已支付'], ['REFUNDED', '已退款']];

  ctx.body.innerHTML = `
    ${pageHead('账单管理', `共 ${list.length} 条账单`)}
    <div class="tabs">
      ${tabs.map(([v, l]) => `<a class="tab ${status === v ? 'active' : ''}" href="#/admin/bills${v ? '?status=' + v : ''}" ${status === v ? 'aria-current="page"' : ''}>${l}</a>`).join('')}
    </div>
    <section class="card">
      ${table(['账单号', '宠物 / 主人', '诊费', '药费', '合计', '支付方式', '状态', '创建时间', '操作'], list.map((b) => `<tr>
        <td class="mono">${esc(b.billNo)}</td>
        <td><b>${esc(b.petName)}</b><small class="muted"> / ${esc(b.ownerName)}</small></td>
        <td>${money(b.consultFee)}</td>
        <td>${money(b.medicineFee)}</td>
        <td><b>${money(b.totalAmount)}</b></td>
        <td>${esc(PAY_METHOD[b.payMethod] || '—')}</td>
        <td>${badge(BILL_STATUS, b.status)}</td>
        <td>${fmtDT(b.createdAt)}</td>
        <td class="ops">${b.status === 'PAID' ? `<button class="btn danger-ghost tiny" data-refund="${b.id}">退费</button>` : '—'}</td>
      </tr>`), '暂无账单')}
    </section>`;

  ctx.body.querySelectorAll('[data-refund]').forEach((btn) => btn.addEventListener('click', () => {
    const bill = list.find((b) => String(b.id) === btn.dataset.refund);
    openForm({
      title: '办理退费 · ' + bill.billNo,
      intro: `账单金额 ${money(bill.totalAmount)}，退费后将通知宠物主人。`,
      fields: [
        { name: 'reason', label: '退费原因', type: 'textarea', rows: 3, colspan: 2, required: true, value: '管理员办理退费' }
      ],
      submitText: '确认退费',
      onSubmit: async (data) => {
        await api(`/api/bills/${bill.id}/refund`, { method: 'POST', body: { reason: data.reason } });
        if (!ctx.alive()) return;
        toast('已办理退费', 'success');
        ctx.refresh();
      }
    });
  }));
}

/* ------------------------- 经营报表 ------------------------- */

export async function reports(ctx) {
  const rawFrom = ctx.query.get('from') || '';
  const rawTo = ctx.query.get('to') || '';
  const to = DATE_RE.test(rawTo) ? rawTo : today();
  const from = DATE_RE.test(rawFrom) ? rawFrom : addDays(to, -6);
  const data = await api(`/api/admin/reports?from=${from}&to=${to}`);
  if (!ctx.alive()) return;
  const s = data.summary;

  ctx.body.innerHTML = `
    ${pageHead('经营报表', `${fmtDate(s.from)} 至 ${fmtDate(s.to)} 的经营数据`,
      `<button class="btn ghost small" id="export">导出 CSV</button>`)}
    <section class="card filter-bar">
      <form id="report-form" class="filter-row">
        <label class="field inline"><span>开始</span><input type="date" name="from" value="${esc(from)}" /></label>
        <label class="field inline"><span>结束</span><input type="date" name="to" value="${esc(to)}" /></label>
        <button class="btn ghost small" type="submit">查询</button>
      </form>
    </section>

    <section class="kpi-grid">
      <div class="kpi"><span>预约总量</span><b>${s.appointments}</b><small>完成 ${s.finished}</small></div>
      <div class="kpi accent"><span>实收金额</span><b>${money(s.revenue)}</b><small>待收 ${money(s.unpaid)}</small></div>
      <div class="kpi warn"><span>取消 / 爽约</span><b>${s.cancelled} / ${s.noShow}</b><small>取消与爽约</small></div>
      <div class="kpi"><span>新增主人</span><b>${s.newOwners}</b><small>新增宠物 ${s.newPets}</small></div>
    </section>

    <section class="card">
      <header class="section-head"><h2>按日统计</h2><span class="muted">预约 / 完成 / 实收</span></header>
      ${table(['日期', '预约', '完成', '实收'], data.daily.map((d) => `<tr>
        <td>${esc(fmtDate(d.date))}</td>
        <td>${d.appointments}</td>
        <td>${d.finished}</td>
        <td><b>${money(d.revenue)}</b></td>
      </tr>`), '所选区间暂无数据')}
    </section>

    <div class="admin-grid two">
      <section class="card">
        <header class="section-head"><h2>按科室</h2></header>
        ${table(['科室', '预约量'], data.byDept.map((d) => `<tr>
          <td>${esc(d.deptName)}</td><td>${d.count}</td>
        </tr>`), '暂无数据')}
      </section>
      <section class="card">
        <header class="section-head"><h2>按医生</h2></header>
        ${table(['医生', '科室', '预约', '完成', '实收'], data.byVet.map((v) => `<tr>
          <td>${esc(v.vetName)}</td>
          <td>${esc(v.deptName)}</td>
          <td>${v.appointments}</td>
          <td>${v.finished}</td>
          <td><b>${money(v.revenue)}</b></td>
        </tr>`), '暂无数据')}
      </section>
    </div>`;

  ctx.body.querySelector('#report-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const f = new FormData(e.target);
    const fromVal = String(f.get('from') || '');
    const toVal = String(f.get('to') || '');
    const params = new URLSearchParams();
    if (DATE_RE.test(fromVal)) params.set('from', fromVal);
    if (DATE_RE.test(toVal)) params.set('to', toVal);
    location.hash = '#/admin/reports' + (params.toString() ? '?' + params.toString() : '');
  });

  ctx.body.querySelector('#export').addEventListener('click', async (e) => {
    const btn = e.currentTarget;
    const res = await withBusy(btn, () => downloadCsv(
      `/api/admin/reports/export.csv?from=${from}&to=${to}`,
      `pawcare-report-${from}_${to}.csv`
    ), { text: '导出中…' });
    if (!res.ok) {
      toast(res.error?.message || '导出失败，请稍后重试', 'error');
      return;
    }
    toast('报表已导出', 'success');
  });
}
