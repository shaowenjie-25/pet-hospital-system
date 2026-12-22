# E2B 云沙箱部署（免费服务器方案）

本目录是在 **E2B 免费云沙箱** 上运行 PawCare 的全套脚本与说明。适合课程演示、临时对外展示，无需自己买服务器。

- 官方控制台：<https://console.e2b.dev>（注册送 $100 额度，免绑卡）
- 原理：一行命令创建一台带 root 的 Linux 沙箱 → 上传打好的 `pawcare.jar` → 装 Nginx + Temurin JRE 21 → 反代到应用的 8081 端口 → 通过 `https://80-<沙箱ID>.e2b.app` 公网访问。

## 目录内容

| 文件 | 作用 |
|---|---|
| `e2b.env.example` | 环境变量模板（API Key、沙箱 ID），复制为 `e2b.env` 后填写 |
| `upload.js` | 把本地 `backend/target/pawcare.jar` 分块上传到沙箱并做 SHA256 校验 |
| `provision.js` | 沙箱内安装 Nginx + Temurin 21 JRE、写入反代配置、启动服务并自测 |
| `verify.js` | 检查应用进程、各接口返回码、Nginx 状态 |
| `deploy-e2b.ps1` | Windows 一键入口：串起「构建 jar → 上传 → 部署 → 验证」 |
| `nginx-pawcare.conf` | Nginx 反向代理配置（含 `/ws` WebSocket 升级头） |
| `start.sh` | 沙箱内的服务恢复脚本（Java + Nginx 任一没跑就拉起） |

## 前置条件（一次性）

1. **本机 Node.js**：本项目脚本用 Node 调用 E2B SDK。若未安装，可下载便携版解压后把目录加入 PATH，或 `winget install OpenJS.NodeJS.LTS`。
2. **安装依赖**（在本目录执行一次）：
   ```powershell
   npm install e2b @e2b/cli
   ```
3. **拿到 E2B API Key**：控制台 → 左侧 **API Keys** → Create → 复制以 `e2b_` 开头的字符串。
4. **开启公网访问**（关键，否则链接 403）：控制台 → **SETTINGS → General → Sandboxes** → 打开 **Allow public traffic by default**。此开关只对之后新建的沙箱生效。

## 快速开始

```powershell
cd deploy/e2b
copy e2b.env.example e2b.env      # 编辑 e2b.env，填入 E2B_API_KEY
.\deploy-e2b.ps1                  # 首次会自动创建沙箱、构建 jar、上传、部署、验证
```

成功后终端会打印公网地址，形如：

```
DEPLOY_DONE https://80-i992bk10p8wdzvt9jz5pn.e2b.app
```

浏览器打开即可进入登录页。演示账号见根目录 `README.md`（如 `user/user123`、`vet1/vet123`、`admin/admin123`）。

## 更新已部署的应用

改完代码后重新执行 `.\deploy-e2b.ps1`（沙箱 ID 会复用 `e2b.env` 里记录的那个），它会重新打包 jar、覆盖上传并重启服务。数据（H2 库）在沙箱磁盘上保留，不会因重启丢失。

## 生命周期与计费须知

- **自动暂停**：单次最长运行 1 小时，无访问即自动 pause；**pause 期间不计费、文件与进程状态保留**。
- **自动唤醒**：任何人再次访问链接会自动 resume（首次约十几秒，稍等刷新）。
- **额度参考**：默认 base 模板 2 核 / 512MB 常驻约 $0.11/小时；$100 足够长期演示。想要更高配可按教程第七节构建 4 核 8GB 自定义模板再重建沙箱。
- **公开访问**：开启公网流量后任何拿到链接的人都能访问，**不要存放密钥、隐私数据**。
- **无独立公网 IP**：仅支持 HTTPS 域名访问，裸 TCP/UDP 服务不适用。

## 销毁

```powershell
e2b sandbox kill <沙箱ID>
```

销毁后数据不可恢复。只想暂时停掉用 `e2b sandbox pause <沙箱ID>`。

## 安全提示

- `e2b.env` 内含 API Key，已在仓库根 `.gitignore` 中忽略，**切勿提交**。
- 生产环境请通过环境变量 `APP_JWT_SECRET` 注入固定 JWT 密钥；本方案留空时会在沙箱 `data/.jwt-secret` 自动生成并持久化。
- 演示用的 `--app.cors.allowed-origins='*'` 仅为方便公网访问，正式环境应收敛为具体域名。
