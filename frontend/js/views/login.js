import { api, session, esc, homeOf, toast, withBusy } from '../core.js';

const DEMOS = {
  OWNER: { label: '宠物主人', username: 'user', password: 'user123', tip: 'user / user123（林小满，2 只宠物）' },
  VET: { label: '医生', username: 'vet1', password: 'vet123', tip: 'vet1 / vet123（苏晓禾，内科）' },
  ADMIN: { label: '管理员', username: 'admin', password: 'admin123', tip: 'admin / admin123（张院长）' }
};

export async function loginPage(ctx) {
  let role = 'OWNER';

  ctx.body.innerHTML = `
    <div class="login-page">
      <section class="login-brand">
        <div class="login-logo">🐾</div>
        <h1>宠康 <span>PawCare</span></h1>
        <p class="login-slogan">让每一次就诊都有迹可循</p>
        <ul class="brand-points">
          <li><b>01</b> 宠物档案与预约挂号</li>
          <li><b>02</b> 电子病历、处方与药品库存</li>
          <li><b>03</b> 账单结算与实时消息通知</li>
        </ul>
        <div class="brand-foot">Spring Boot 3 · REST API · WebSocket</div>
      </section>

      <section class="login-panel">
        <div class="role-tabs" id="role-tabs">
          ${Object.entries(DEMOS).map(([key, d]) => `
            <button type="button" class="${key === role ? 'active' : ''}" data-role="${key}">${d.label}</button>`).join('')}
        </div>

        <form id="login-form" class="login-form" autocomplete="on">
          <h2>欢迎回来</h2>
          <p class="login-sub">请使用你的账号登录宠康宠物医院</p>
          <label class="field"><span>账号</span>
            <input name="username" placeholder="请输入用户名" value="${DEMOS[role].username}" autocomplete="username" />
          </label>
          <label class="field"><span>密码</span>
            <input name="password" type="password" placeholder="请输入密码" value="${DEMOS[role].password}" autocomplete="current-password" />
          </label>
          <p class="login-error" id="login-error" role="alert" aria-live="polite" hidden></p>
          <button class="btn primary block" type="submit">登 录</button>
          <div class="demo-line">
            <span id="demo-tip">演示账号：${esc(DEMOS[role].tip)}</span>
            <button type="button" class="link-btn" id="fill-demo">一键填入</button>
          </div>
        </form>

        <form id="register-form" class="login-form" hidden>
          <h2>注册宠物主人</h2>
          <p class="login-sub">注册后即可建立宠物档案、预约挂号</p>
          <label class="field"><span>账号</span><input name="username" placeholder="3-20 位字母或数字" autocomplete="username" /></label>
          <label class="field"><span>昵称</span><input name="nickname" placeholder="怎么称呼你" autocomplete="nickname" /></label>
          <label class="field"><span>手机号</span><input name="phone" placeholder="选填，11 位手机号" autocomplete="tel" pattern="^$|^1[3-9]\d{9}$" /></label>
          <label class="field"><span>密码</span><input name="password" type="password" placeholder="至少 6 位，含字母和数字" autocomplete="new-password" pattern="^(?=.*[A-Za-z])(?=.*\d).+$" /></label>
          <p class="login-error" id="register-error" role="alert" aria-live="polite" hidden></p>
          <button class="btn primary block" type="submit">注册并登录</button>
          <div class="demo-line"><span>已经有账号？</span><button type="button" class="link-btn" id="to-login">返回登录</button></div>
        </form>

        <p class="login-switch" id="login-switch">还没有账号？
          <button type="button" class="link-btn" id="to-register">注册宠物主人账号</button>
        </p>
      </section>
    </div>`;

  const root = ctx.body;
  const loginForm = root.querySelector('#login-form');
  const registerForm = root.querySelector('#register-form');
  const switchLine = root.querySelector('#login-switch');
  const loginError = root.querySelector('#login-error');
  const registerError = root.querySelector('#register-error');

  const showError = (el, message) => {
    el.textContent = message || '';
    el.hidden = !message;
  };

  root.querySelector('#role-tabs').addEventListener('click', (e) => {
    const btn = e.target.closest('[data-role]');
    if (!btn) return;
    role = btn.dataset.role;
    root.querySelectorAll('[data-role]').forEach((b) => b.classList.toggle('active', b === btn));
    const demo = DEMOS[role];
    loginForm.username.value = demo.username;
    loginForm.password.value = demo.password;
    root.querySelector('#demo-tip').textContent = '演示账号：' + demo.tip;
    showError(loginError, '');
  });

  root.querySelector('#fill-demo').addEventListener('click', () => {
    const demo = DEMOS[role];
    loginForm.username.value = demo.username;
    loginForm.password.value = demo.password;
    loginForm.password.focus();
    showError(loginError, '');
  });

  const toggleRegister = (on) => {
    loginForm.hidden = on;
    registerForm.hidden = !on;
    switchLine.hidden = on;
    showError(loginError, '');
    showError(registerError, '');
  };
  root.querySelector('#to-register').addEventListener('click', () => toggleRegister(true));
  root.querySelector('#to-login').addEventListener('click', () => toggleRegister(false));

  loginForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    showError(loginError, '');
    const btn = loginForm.querySelector('button[type=submit]');
    const username = loginForm.username.value.trim();
    const password = loginForm.password.value;
    if (!username || !password) {
      showError(loginError, '请输入账号和密码');
      (username ? loginForm.password : loginForm.username).focus();
      return;
    }
    const res = await withBusy(btn, () => api('/api/auth/login', {
      method: 'POST',
      body: { username, password }
    }), { text: '登录中…' });
    if (!res.ok) {
      showError(loginError, res.error?.message || '登录失败，请稍后重试');
      return;
    }
    const data = res.value;
    session.save(data.token, data.user);
    window.dispatchEvent(new CustomEvent('pawcare:login'));
    toast('欢迎回来，' + data.user.nickname, 'success');
    location.hash = '#' + homeOf(data.user);
  });

  registerForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    showError(registerError, '');
    const btn = registerForm.querySelector('button[type=submit]');
    const username = registerForm.username.value.trim();
    const nickname = registerForm.nickname.value.trim();
    const password = registerForm.password.value;
    if (!username || !nickname || !password) {
      showError(registerError, '请填写账号、昵称和密码');
      return;
    }
    if (password.length < 6) {
      showError(registerError, '密码至少 6 位');
      registerForm.password.focus();
      return;
    }
    if (!/(?=.*[A-Za-z])(?=.*\d)/.test(password)) {
      showError(registerError, '密码需同时包含字母和数字');
      registerForm.password.focus();
      return;
    }
    const res = await withBusy(btn, () => api('/api/auth/register', {
      method: 'POST',
      body: {
        username,
        nickname,
        phone: registerForm.phone.value.trim(),
        password
      }
    }), { text: '注册中…' });
    if (!res.ok) {
      showError(registerError, res.error?.message || '注册失败，请稍后重试');
      return;
    }
    const data = res.value;
    session.save(data.token, data.user);
    window.dispatchEvent(new CustomEvent('pawcare:login'));
    toast('注册成功，欢迎加入宠康', 'success');
    location.hash = '#/u/home';
  });
}
