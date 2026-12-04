/**
 * WebSocket 实时通知测试（Node 22+ 内置 WebSocket，无需 npm 依赖）。
 * 医生建立连接 → 主人下单 → 医生端应在 3 秒内收到新预约消息。
 */
const BASE = 'http://127.0.0.1:8081';
const WS = 'ws://127.0.0.1:8081/ws';

async function login(username, password) {
  const res = await fetch(BASE + '/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  });
  const json = await res.json();
  if (!json.data) throw new Error('登录失败: ' + JSON.stringify(json));
  return json.data;
}

async function api(token, method, path, body) {
  const res = await fetch(BASE + path, {
    method,
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  const json = await res.json();
  if (!res.ok || json.code !== 0) throw new Error(method + ' ' + path + ' -> ' + JSON.stringify(json));
  return json.data;
}

function isoDate(offset) {
  const d = new Date();
  d.setDate(d.getDate() + offset);
  return d.toISOString().slice(0, 10);
}

async function main() {
  const vet = await login('vet1', 'vet123');
  const owner = await login('user', 'user123');

  const received = [];
  const ws = new WebSocket(`${WS}?token=${encodeURIComponent(vet.token)}`);
  await new Promise((resolve, reject) => {
    ws.addEventListener('open', resolve, { once: true });
    ws.addEventListener('error', () => reject(new Error('WebSocket 连接失败')), { once: true });
  });
  ws.addEventListener('message', (ev) => {
    try {
      received.push(JSON.parse(ev.data));
    } catch { /* 忽略非 JSON 帧 */ }
  });

  const pets = await api(owner.token, 'GET', '/api/pets');
  const appts = await api(owner.token, 'GET', '/api/appointments');
  // 该宠物已占用的 (日期, 时段)，选号时避开，保证脚本可以反复执行。
  const busy = new Set(appts
    .filter((a) => ['BOOKED', 'CHECKED_IN', 'IN_CONSULT'].includes(a.status))
    .map((a) => a.workDate + '#' + a.period));
  const vets = await api(owner.token, 'GET', '/api/vets?deptId=1');
  const slots = await api(owner.token, 'GET', `/api/vets/${vets[0].id}/schedules?days=7`);
  const today = isoDate(0);
  const slot = slots
    .filter((s) => s.remaining > 0 && s.status === 1 && s.workDate > today
      && !busy.has(s.workDate + '#' + s.period))
    .sort((a, b) => (a.workDate + a.period).localeCompare(b.workDate + b.period))[0];
  if (!slot) throw new Error('没有可用于 WebSocket 测试的空闲号源');

  const appt = await api(owner.token, 'POST', '/api/appointments', {
    petId: pets[0].id, scheduleId: slot.id, symptom: 'WS 测试：预约后医生端应实时收到提醒'
  });
  console.log('created appointment', appt.apptNo, appt.workDate, appt.period);

  const deadline = Date.now() + 3000;
  while (Date.now() < deadline) {
    const hit = received.find((m) => m.type === 'MESSAGE' && m.message?.bizId === appt.id);
    if (hit) {
      console.log('WS OK: ' + hit.message.title + ' — ' + hit.message.content.slice(0, 60));
      // 清理测试预约并释放号源，避免下次运行命中“重复预约”。
      await api(owner.token, 'POST', `/api/appointments/${appt.id}/cancel`, { reason: 'WS 测试清理' });
      ws.close();
      console.log('ALL WS CHECKS PASSED');
      return;
    }
    await new Promise((r) => setTimeout(r, 100));
  }
  ws.close();
  throw new Error('3 秒内未收到 WebSocket 消息：' + JSON.stringify(received));
}

main().catch((e) => {
  console.error('WS TEST FAILED: ' + e.message);
  process.exit(1);
});
