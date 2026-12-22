// 把本地 backend/target/pawcare.jar 分块上传到 E2B 沙箱 /home/user/pawcare/app.jar，并做 SHA256 校验。
// 用法：node upload.js [沙箱ID]   （环境变量 E2B_API_KEY 必须已设置）
const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const { Sandbox } = require("e2b");

const apiKey = process.env.E2B_API_KEY;
if (!apiKey) { console.error("请先设置环境变量 E2B_API_KEY"); process.exit(1); }

const SANDBOX_ID = process.argv[2] || process.env.SANDBOX_ID;
if (!SANDBOX_ID) { console.error("缺少沙箱 ID（第二个参数或 SANDBOX_ID 环境变量）"); process.exit(1); }

// jar 路径：相对本脚本定位到 backend/target/pawcare.jar
const JAR = path.resolve(__dirname, "..", "..", "backend", "target", "pawcare.jar");
const CHUNK = 8 * 1024 * 1024; // 8MB，规避单次直传超时

async function withRetry(fn, label, tries = 4) {
  for (let i = 1; i <= tries; i++) {
    try { return await fn(); }
    catch (e) {
      console.log(`  ${label} 第 ${i}/${tries} 次失败：${String(e.message).slice(0, 120)}`);
      if (i === tries) throw e;
      await new Promise(r => setTimeout(r, 2000));
    }
  }
}

async function main() {
  if (!fs.existsSync(JAR)) { console.error("找不到 jar，请先构建：" + JAR); process.exit(1); }
  const sbx = await Sandbox.connect(SANDBOX_ID, { apiKey });
  const data = fs.readFileSync(JAR);
  const n = Math.ceil(data.length / CHUNK);
  console.log(`jar 大小 ${data.length} 字节 -> 分 ${n} 块（每块 ${CHUNK} 字节）`);

  await sbx.commands.run("mkdir -p /home/user/pawcare/chunks && rm -f /home/user/pawcare/chunks/*", { timeoutMs: 30000 });
  for (let i = 0; i < n; i++) {
    const part = data.subarray(i * CHUNK, (i + 1) * CHUNK);
    await withRetry(() => sbx.files.write(`/home/user/pawcare/chunks/part_${String(i).padStart(3, "0")}`, part), `第 ${i + 1} 块`, 4);
    console.log(`已上传 ${i + 1}/${n} 块`);
  }

  const r = await sbx.commands.run(
    "cd /home/user/pawcare && cat chunks/part_* > app.jar && rm -rf chunks && ls -l app.jar && sha256sum app.jar | cut -c1-16",
    { timeoutMs: 60000 }
  );
  console.log("合并结果：", r.stdout.trim());

  const local = crypto.createHash("sha256").update(data).digest("hex").slice(0, 16);
  const remote = r.stdout.trim().split(/\s+/).pop();
  console.log(`本地 sha256[:16]=${local}  远端=${remote}  一致=${local === remote}`);
  if (local !== remote) process.exit(1);
  console.log("UPLOAD_DONE");
}
main().catch(e => { console.error("FATAL:", e.message); process.exit(1); });
