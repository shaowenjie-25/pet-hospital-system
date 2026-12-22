// 检查 E2B 沙箱内 PawCare 的运行状态：进程、各接口返回码、Nginx。
// 用法：node verify.js [沙箱ID]   （环境变量 E2B_API_KEY 必须已设置）
const { Sandbox } = require("e2b");

const apiKey = process.env.E2B_API_KEY;
if (!apiKey) { console.error("请先设置环境变量 E2B_API_KEY"); process.exit(1); }

const SANDBOX_ID = process.argv[2] || process.env.SANDBOX_ID;
if (!SANDBOX_ID) { console.error("缺少沙箱 ID（第二个参数或 SANDBOX_ID 环境变量）"); process.exit(1); }

async function main() {
  const sbx = await Sandbox.connect(SANDBOX_ID, { apiKey });
  const r = await sbx.commands.run(
    "echo '== 进程 =='; pgrep -af 'app.jar|nginx: master' | head -4; " +
    "echo '== 直连 8081 =='; for u in / /api/departments; do echo \"$u -> $(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8081$u)\"; done; " +
    "echo '== 经 Nginx 80 =='; for u in / /api/departments; do echo \"$u -> $(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1$u)\"; done; " +
    "echo '== 资源 =='; free -m | head -2; df -h / | tail -1"
  );
  console.log(r.stdout);
}
main().catch(e => { console.error("FATAL:", e.message); process.exit(1); });
