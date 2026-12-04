/**
 * 用 Edge 无头浏览器 + CDP 截图，并输出页面控制台错误。
 *
 * 用法：
 *   node scripts/shoot.mjs --path "#/u/home" --out shots/owner-home.png --w 480 --h 1040 --login user:user123
 *
 * --login 会先调用登录接口拿到 JWT，再写入 localStorage，从而截取登录后的页面。
 */
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const args = Object.fromEntries(
  process.argv.slice(2).reduce((acc, cur, i, arr) => {
    if (cur.startsWith('--')) acc.push([cur.slice(2), arr[i + 1]?.startsWith('--') ? true : arr[i + 1]]);
    return acc;
  }, [])
);

const BASE = args.base || 'http://127.0.0.1:8081';
const OUT = path.resolve(args.out || 'shot.png');
const WIDTH = Number(args.w || 1440);
const HEIGHT = Number(args.h || 980);
const HASH = args.path || '#/login';
const LOGIN = args.login || '';
const FIXED_URL = args.url || '';
const PORT = Number(args.port || 9333);
const EDGE = args.edge || 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe';

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function getJson(url, options) {
  const res = await fetch(url, options);
  if (!res.ok) throw new Error(url + ' -> ' + res.status);
  return res.json();
}

async function loginToken(login) {
  const [username, password] = login.split(':');
  const res = await fetch(BASE + '/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  });
  const json = await res.json();
  if (!json.data) throw new Error('登录失败：' + JSON.stringify(json));
  return json.data;
}

class Cdp {
  constructor(ws) {
    this.ws = ws;
    this.id = 0;
    this.pending = new Map();
    this.events = [];
    ws.addEventListener('message', (ev) => {
      const msg = JSON.parse(ev.data);
      if (msg.id && this.pending.has(msg.id)) {
        const { resolve, reject } = this.pending.get(msg.id);
        this.pending.delete(msg.id);
        msg.error ? reject(new Error(msg.error.message)) : resolve(msg.result);
      } else if (msg.method) {
        this.events.push(msg);
      }
    });
  }
  send(method, params = {}) {
    const id = ++this.id;
    return new Promise((resolve, reject) => {
      this.pending.set(id, { resolve, reject });
      this.ws.send(JSON.stringify({ id, method, params }));
    });
  }
  async waitFor(method, timeout = 12000) {
    const start = Date.now();
    while (Date.now() - start < timeout) {
      const idx = this.events.findIndex((e) => e.method === method);
      if (idx >= 0) return this.events.splice(idx, 1)[0];
      await sleep(60);
    }
    return null;
  }
}

async function main() {
  const profile = path.resolve(path.dirname(OUT), '.edge-profile-' + PORT);
  fs.mkdirSync(path.dirname(OUT), { recursive: true });
  fs.rmSync(profile, { recursive: true, force: true });

  const child = spawn(EDGE, [
    '--headless=new',
    '--disable-gpu',
    '--no-first-run',
    '--no-default-browser-check',
    '--disable-extensions',
    '--disable-background-networking',
    '--hide-scrollbars',
    `--remote-debugging-port=${PORT}`,
    `--user-data-dir=${profile}`,
    'about:blank'
  ], { stdio: 'ignore', windowsHide: true });

  let version = null;
  for (let i = 0; i < 60 && !version; i++) {
    await sleep(250);
    try {
      version = await getJson(`http://127.0.0.1:${PORT}/json/version`);
    } catch { /* 等待浏览器就绪 */ }
  }
  if (!version) throw new Error('Edge 未启动（端口 ' + PORT + '）');

  const target = await getJson(`http://127.0.0.1:${PORT}/json/new?about:blank`, { method: 'PUT' });
  const ws = new WebSocket(target.webSocketDebuggerUrl);
  await new Promise((resolve, reject) => {
    ws.addEventListener('open', resolve, { once: true });
    ws.addEventListener('error', reject, { once: true });
  });
  const cdp = new Cdp(ws);

  await cdp.send('Page.enable');
  await cdp.send('Runtime.enable');
  await cdp.send('Log.enable');
  await cdp.send('Emulation.setDeviceMetricsOverride', {
    width: WIDTH, height: HEIGHT, deviceScaleFactor: Number(args.scale || 1), mobile: WIDTH <= 520
  });

  let tokenData = null;
  if (LOGIN) tokenData = await loginToken(LOGIN);

  // 先打开同源页面，写入会话，再进入目标 hash 路由
  await cdp.send('Page.navigate', { url: BASE + '/u/login' });
  await cdp.waitFor('Page.loadEventFired');
  await sleep(700);

  if (tokenData) {
    const expr = `localStorage.setItem('pawcare.token', ${JSON.stringify(tokenData.token)});
      localStorage.setItem('pawcare.user', ${JSON.stringify(JSON.stringify(tokenData.user))});`;
    await cdp.send('Runtime.evaluate', { expression: expr });
    await cdp.send('Page.navigate', { url: FIXED_URL || (BASE + HASH.replace('#', '') + HASH) });
    await cdp.waitFor('Page.loadEventFired');
  } else if (FIXED_URL) {
    await cdp.send('Page.navigate', { url: FIXED_URL });
    await cdp.waitFor('Page.loadEventFired');
  }

  await sleep(Number(args.wait || 1600));

  if (args.scriptFile) {
    const scriptSrc = fs.readFileSync(path.resolve(args.scriptFile), 'utf8');
    await cdp.send('Runtime.evaluate', { expression: scriptSrc, awaitPromise: true });
    await sleep(600);
  }

  const evalSrc = args.evalFile ? fs.readFileSync(path.resolve(args.evalFile), 'utf8') : args.eval;
  if (evalSrc) {
    const res = await cdp.send('Runtime.evaluate', { expression: evalSrc, returnByValue: true });
    console.log('EVAL ' + JSON.stringify(res.result.value) + (res.exceptionDetails ? ' EXC ' + (res.exceptionDetails.exception?.description || res.exceptionDetails.text) : ''));
  }

  const state = await cdp.send('Runtime.evaluate', {
    expression: `JSON.stringify({
      title: document.title,
      hash: location.hash,
      appLength: document.getElementById('app')?.innerHTML.length || 0,
      text: (document.body.innerText || '').slice(0, 160)
    })`,
    returnByValue: true
  });

  const shot = await cdp.send('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false });
  fs.writeFileSync(OUT, Buffer.from(shot.data, 'base64'));

  const errors = cdp.events
    .filter((e) => e.method === 'Runtime.exceptionThrown' || e.method === 'Log.entryAdded' ||
      (e.method === 'Runtime.consoleAPICalled' && e.params.type === 'error'))
    .map((e) => {
      if (e.method === 'Runtime.exceptionThrown') {
        return 'EXCEPTION: ' + (e.params.exceptionDetails.exception?.description || e.params.exceptionDetails.text);
      }
      if (e.method === 'Log.entryAdded') return 'LOG ' + e.params.entry.level + ': ' + e.params.entry.text + ' @ ' + (e.params.entry.url || '');
      return 'CONSOLE: ' + e.params.args.map((a) => a.value ?? a.description).join(' ');
    });

  console.log('STATE ' + state.result.value);
  if (errors.length) console.log('ERRORS\n' + errors.join('\n'));
  else console.log('ERRORS none');
  console.log('WROTE ' + OUT + ' (' + fs.statSync(OUT).size + ' bytes)');

  ws.close();
  child.kill();
  await sleep(300);
}

main().catch((e) => {
  console.error('SHOOT FAILED: ' + e.message);
  process.exit(1);
});
