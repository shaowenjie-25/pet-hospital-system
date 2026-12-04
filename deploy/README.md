# 部署说明（Docker Compose + Nginx + MySQL）

## 1. 前置条件

- 一台可访问外网的 Linux 服务器（建议 2 核 4G，Ubuntu 22.04/24.04）
- 已安装 Docker 24+ 与 Docker Compose v2
- 安全组开放 22 / 80 / 443

## 2. 启动

```bash
cd deploy
cp .env.example .env
vim .env            # 修改数据库密码与 JWT_SECRET
docker compose up -d --build
```

构建过程会拉取 Maven 与 JDK 镜像，首次约 3~5 分钟。完成后：

```bash
docker compose ps
docker compose logs -f app
```

浏览器访问 `http://服务器IP/` 即可进入登录页。

## 3. 架构

```
浏览器 ──80──> Nginx ──> app:8081 (Spring Boot)
                 │            │
                 └──/ws───────┘
                              └──> mysql:3306
```

- Nginx 只暴露 80/443，应用与数据库仅在容器网络内可见。
- `sql/schema.sql` 挂载到 MySQL 初始化目录，首次启动自动建库建表。
- 应用以 `mysql` profile 启动，连接串由环境变量注入。

## 4. 常见问题

| 问题 | 处理 |
|---|---|
| 容器启动后 502 | `docker compose logs app` 查看应用是否已连上 MySQL，等待健康检查通过 |
| WebSocket 连接失败 | 确认 Nginx 的 `/ws` 配置包含 `Upgrade` 与 `Connection` 头 |
| 中文乱码 | 确认 MySQL 使用 `utf8mb4`，`.env` 中数据库名与用户一致 |
| 需要 HTTPS | 在 `nginx.conf` 中增加 443 server 块与证书路径，并把 80 跳转 |

## 5. 备份与升级

```bash
docker compose exec mysql mysqldump -u root -p pawcare > backup_$(date +%F).sql
docker compose build app && docker compose up -d app
```
