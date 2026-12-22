// 在 E2B 沙箱内：安装 Nginx + Temurin 21 JRE -> 写入反代配置 -> 启动 PawCare -> 本地自测。
// 用法：node provision.js [沙箱ID]   （环境变量 E2B_API_KEY 必须已设置，jar 需已由 upload.js 传好）
const fs = require("fs");
const path = require("path");
const { Sandbox } = require("e2b");

const apiKey = process.env.E2B_API_KEY;
if (!apiKey) { console.error("请先设置环境变量 E2B_API_KEY"); process.exit(1); }

const SANDBOX_ID = process.argv[2] || process.env.SANDBOX_ID;
if (!SANDBOX_ID) { console.error("缺少沙箱 ID（第二个参数或 SANDBOX_ID 环境变量）"); process.exit(1); }

async function main() {
  const sbx = await Sandbox.connect(SANDBOX_ID, { apiKey });

  console.log("[1/4] apt 安装 nginx + ca-certificates + curl ...");
  let r = await sbx.commands.run(
    "sudo apt-get update -y > /tmp/apt.log 2>&1 && sudo DEBIAN_FRONTEND=noninteractive apt-get install -y nginx ca-certificates curl >> /tmp/apt.log 2>&1; echo apt_exit=$?; tail -3 /tmp/apt.log",
    { timeoutMs: 600000 }
  );
  console.log(r.stdout.trim());
  if (!r.stdout.includes("apt_exit=0")) throw new Error("apt 安装失败");

  console.log("[2/4] 下载 Temurin 21 JRE（Debian 12 的 apt 只有 JDK17，项目要求 Java 21）...");
  r = await sbx.commands.run(
    "cd /home/user/pawcare && curl -fL --retry 3 -o jre.tar.gz 'https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jre/hotspot/normal/eclipse' && tar xzf jre.tar.gz && rm jre.tar.gz && rm -rf jre21 && mv jdk-21* jre21 && ./jre21/bin/java -version 2>&1 | head -1",
    { timeoutMs: 600000 }
  );
  console.log("java:", r.stdout.trim(), r.exitCode === 0 ? "" : ("ERR " + String(r.stderr).slice(-500)));
  if (r.exitCode !== 0) throw new Error("JRE 下载失败");

  console.log("[3/4] 配置 Nginx 反向代理 80 -> 8081（含 WebSocket 升级头）...");
  const nginxConf = fs.readFileSync(path.join(__dirname, "nginx-pawcare.conf"), "utf8");
  await sbx.files.write("/home/user/pawcare/nginx-pawcare.conf", nginxConf);
  r = await sbx.commands.run(
    "sudo rm -f /etc/nginx/sites-enabled/default && sudo cp /home/user/pawcare/nginx-pawcare.conf /etc/nginx/sites-available/pawcare && sudo ln -sf /etc/nginx/sites-available/pawcare /etc/nginx/sites-enabled/pawcare && sudo nginx -t 2>&1"
  );
  console.log(r.stdout.trim(), r.stderr.trim());
  if (r.exitCode !== 0) throw new Error("Nginx 配置校验未通过");

  console.log("[4/4] 启动 Spring Boot + Nginx ...");
  // 复制 start.sh 到沙箱，便于后续恢复
  const startSh = fs.readFileSync(path.join(__dirname, "start.sh"), "utf8");
  await sbx.files.write("/home/user/pawcare/start.sh", startSh, { mode: 0o755 });
  await sbx.commands.run(
    "cd /home/user/pawcare && (setsid nohup ./jre21/bin/java -Xms128m -Xmx320m -jar app.jar --app.cors.allowed-origins='*' > app.log 2>&1 & echo started)"
  );
  await sbx.commands.run("sudo pkill -x nginx 2>/dev/null; sleep 1; sudo nginx; sleep 1; curl -s -o /dev/null -w 'local80=%{http_code}' http://127.0.0.1/ || true");

  for (let i = 0; i < 40; i++) {
    await new Promise(res => setTimeout(res, 5000));
    const c = await sbx.commands.run("curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8081/ || echo 000");
    const code = c.stdout.trim().replace(/[^0-9]/g, "");
    console.log(`等待 ${5 * (i + 1)}s -> 应用首页 HTTP ${code}`);
    if (code === "200") break;
    if (i === 39) {
      const log = await sbx.commands.run("tail -n 40 /home/user/pawcare/app.log");
      throw new Error("应用未在预期时间内就绪：\n" + log.stdout);
    }
  }
  const fin = await sbx.commands.run("curl -s -o /dev/null -w 'via-nginx=%{http_code}' http://127.0.0.1/");
  console.log(fin.stdout.trim());
  console.log("DEPLOY_DONE https://80-" + SANDBOX_ID + ".e2b.app");
}
main().catch(e => { console.error("FATAL:", e.message); process.exit(1); });
