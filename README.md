# 宠康 PawCare · 宠物医院管理系统

> **🌐 在线演示（已部署云服务器）**：<https://80-i992bk10p8wdzvt9jz5pn.e2b.app>
> 演示账号：`user/user123`（主人）· `vet1/vet123`（医生）· `admin/admin123`（管理员）
> 说明：部署于 E2B 云沙箱，1 小时无访问自动暂停，再次打开链接即自动唤醒。部署脚本与文档见 [deploy/e2b](deploy/e2b/README.md)。
>
> **📦 远程仓库**：[Gitee](https://gitee.com/shaw-wenjie/pet-hospital-system) · [GitHub](https://github.com/shaowenjie-25/pet-hospital-system)

基于 **Spring Boot 3.5 + H2/MySQL + 原生 ES Module 前端** 的宠物医院三端一体系统，课程设计（大作业）项目。
界面采用白底 + 青绿主色 + 暖橙点缀的设计系统，主人端为移动优先布局，医生端与管理端为桌面布局。

系统包含 **宠物主人端、医生工作台、管理后台** 三个终端，后端提供 REST API 与原生 WebSocket 实时通知。
默认使用 H2 文件数据库，**无需安装 MySQL、无需 Node.js、无需 npm 安装**即可运行；同时提供 MySQL、Docker Compose 与 Nginx 部署方案。

## 1. 功能

### 宠物主人端

- 注册 / 登录，维护个人资料与密码
- 宠物档案：种类、品种、生日、体重、绝育、过敏史、备注
- 预约挂号：按科室选医生，查看未来 7 天排班与余号，选择宠物、填写主诉
- 我的预约：按状态筛选，查看取号、状态时间线、电子病历、处方与费用
- 取消预约（释放号源）、重复预约拦截
- 我的账单：费用构成、在线支付（微信 / 支付宝 / 现金 / 银行卡）、退费后的状态展示
- 消息中心：预约状态、账单提醒、就诊 / 复诊提醒、系统公告，未读数角标 + WebSocket 实时推送

### 医生工作台

- 今日门诊：预约量、候诊、就诊中、完成、今日收入
- 候诊队列：按取号顺序叫号，签到 → 开始接诊 → 完成就诊
- 电子病历：主诉、体温、体重、诊断、治疗方案、医嘱、复诊日期
- 处方开立：按名称/编码检索药品，设置数量、天数、用法用量，实时计算药费
- 完成就诊：同一事务内写病历、开处方、扣库存、生成账单
- 患者档案：查看自己接诊过的宠物与历史病历（`GET /api/pets/{id}/history`）
- 我的排班、消息、个人执业信息

### 管理后台

- 数据看板：今日预约、今日收入、待支付、库存预警、7 日趋势、科室分布、最近预约
- **经营报表**：自选日期区间，按日 / 科室 / 医生三个维度统计预约、完成与实收，支持 **CSV 导出**
- 预约管理：全量查询、详情、取消、**前台代客签到**
- 科室管理：增删改查、启用/停用，科室下有医生时禁止删除
- 医生管理：新增医生（同时创建登录账号）、编辑、停诊/在诊、快捷跳转排班
- 排班管理：按医生批量生成、调整号源、停诊、删除（有预约时禁止删除）
- 药品库存：增删改查、入库（原子累加）、停用、低库存筛选与红色预警
- 用户管理：账号列表、禁用/启用（即时生效并吊销旧令牌）、重置密码
- 账单退费：对已支付账单办理退费，写入退款备注并通知主人
- 公告管理：发布、编辑、下架、删除
- 运维任务：一键执行每日任务（标记爽约、发送就诊与复诊提醒），便于演示

## 2. 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 21、Spring Boot 3.5、Spring Security、Spring Data JPA、Bean Validation、Spring Scheduling |
| 鉴权 | JWT（jjwt 0.12）、BCrypt、令牌版本吊销、角色 + 数据归属校验 |
| 实时 | 原生 WebSocket + JSON 消息，离线消息落库 |
| 数据库 | H2 2.3（默认，文件模式）/ MySQL 8 |
| 前端 | 原生 ES Module + CSS 设计系统，零构建、零依赖 |
| 运维 | 经营报表 CSV 导出、每日定时任务、离线构建脚本 |
| 部署 | Docker Compose、Nginx、MySQL 8 |

## 3. 目录结构

```text
宠物医院系统大作业/
├─ backend/                     Spring Boot 后端
│  ├─ src/main/java/com/pawcare/
│  │  ├─ common/                统一响应、业务异常、全局异常、TraceId
│  │  ├─ config/                安全、WebSocket、演示数据初始化
│  │  ├─ domain/                14 个 JPA 实体
│  │  ├─ repository/            14 个 Spring Data 仓库
│  │  ├─ security/              JWT 与登录用户
│  │  ├─ service/               认证、档案、目录、预约、账单、报表、消息、定时任务
│  │  ├─ web/                   控制器与 DTO
│  │  └─ ws/                    WebSocket 握手、会话注册表
│  ├─ src/main/resources/static/   三端 SPA（由 frontend/ 同步而来）
│  ├─ src/main/resources/application.yml
│  ├─ data/                     H2 数据文件与本地 JWT 密钥（首次运行生成）
│  └─ target/pawcare.jar        可直接运行的构建产物
├─ frontend/                    零构建前端源码（index.html + app.css + js/）
├─ sql/schema.sql               MySQL 建表脚本
├─ deploy/                      Dockerfile / Compose / Nginx
├─ docs/                        设计文档、方案速览、验收记录、图表与截图
├─ scripts/
│  ├─ build.py                  离线构建（javac + 重新打包，无需 Maven）
│  ├─ dev-server.py             前端开发服务器（静态文件 + /api 代理）
│  ├─ shoot.py                  Edge 无头截图 / 控制台检查
│  ├─ test_*.py                 自动化测试
│  └─ gen_docx.py、gen_diagrams.py  文档与图表生成
├─ 启动项目.bat                 Windows 一键启动
└─ README.md
```

## 4. 快速启动（Windows，默认 H2）

要求：**JDK 21** 即可。交付包内已带可运行的 `backend/target/pawcare.jar`，**不需要 Maven**。

```bat
双击 启动项目.bat
```

或手动：

```powershell
cd backend
java -jar target\pawcare.jar
```

修改源码后需要重新构建时，两种方式任选：

```powershell
# 方式 A：离线构建（只用 JDK，依赖从现有 jar 中解出）
python scripts\build.py

# 方式 B：有 Maven 的环境
cd backend
mvn -DskipTests package
```

打开：

- 宠物主人端：<http://127.0.0.1:8081/u/login>
- 医生工作台：<http://127.0.0.1:8081/v/console>
- 管理后台：<http://127.0.0.1:8081/admin/dashboard>
- H2 控制台：仅在 dev profile 下开启
  ```powershell
  java -jar target\pawcare.jar --spring.profiles.active=dev
  # http://127.0.0.1:8081/h2-console
  # JDBC URL: jdbc:h2:file:./data/pawcare  用户 sa  密码为空
  ```

> 端口使用 **8081**，避免与本机其他 8080 服务冲突；可在 `backend/src/main/resources/application.yml` 中修改 `server.port`。
> 出于安全考虑默认 **关闭** H2 控制台；答辩需要现场看表时再以 `dev` profile 启动。

### 演示账号

| 角色 | 用户名 | 密码 | 说明 |
|---|---|---|---|
| 管理员 | `admin` | `admin123` | 张院长，可见全部数据 |
| 宠物主人 | `user` | `user123` | 林小满，2 只宠物（团子、布丁） |
| 宠物主人 | `user2` | `user123` | 陈嘉树，1 只宠物（奶昔） |
| 医生 | `vet1` | `vet123` | 苏晓禾，内科，主任医师 |
| 医生 | `vet2` | `vet123` | 周砚清，外科 |
| 医生 | `vet3` | `vet123` | 何知夏，皮肤科 |
| 医生 | `vet4` | `vet123` | 顾南亭，影像科 |
| 医生 | `vet5` | `vet123` | 沈知遥，疫苗体检 |

首次启动会自动写入 5 个科室、5 位医生、2 位主人、3 只宠物、12 种药品，以及覆盖
“待就诊 / 已签到 / 就诊中 / 已完成 / 待支付 / 已支付”的演示预约与账单。
删除 `backend/data/` 后重启即可重新初始化；每次启动还会自动补齐未来 7 天排班，
隔一段时间再答辩也能正常预约。

### 安全说明（答辩可讲）

- 仓库内**不再保存** JWT 密钥：未设置 `APP_JWT_SECRET` 时，首次启动会在 `backend/data/.jwt-secret`
  生成随机密钥并持久化；生产环境请通过环境变量注入 32 位以上的随机值。
- 用户表新增 `token_version`：改密、重置密码、禁用账号后自增，**旧 JWT 立即失效**。
- 默认关闭 H2 控制台；登录/注册之外的 `/api/auth/**` 需要登录态。
- WebSocket 握手同时校验 JWT 与 Origin（同源或 `app.cors.allowed-origins` 白名单）。

## 5. 切换到 MySQL

```sql
CREATE DATABASE pawcare CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'pawcare'@'localhost' IDENTIFIED BY 'pawcare123';
GRANT ALL PRIVILEGES ON pawcare.* TO 'pawcare'@'localhost';
FLUSH PRIVILEGES;
```

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE="mysql"
$env:DB_USER="pawcare"
$env:DB_PASSWORD="pawcare123"
java -jar target\pawcare.jar
```

也可以先执行 `sql/schema.sql` 再启动；`ddl-auto=update` 也会自动建表。生产环境请修改 JWT 密钥与数据库密码。

## 6. 前端说明（零构建）

前端没有 npm 依赖，也没有打包步骤：`frontend/index.html` 直接加载 `./js/app.js`（ES Module），
样式集中在 `frontend/app.css`。

开发时推荐用内置的静态服务器（自动把 `/api/*` 代理到 8081），改完刷新即可：

```powershell
python scripts\dev-server.py      # http://127.0.0.1:8090/u/login
```

需要发布 / 重新打包时，把前端同步进后端静态资源目录：

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build-frontend.ps1
# 或直接执行完整离线构建
python scripts\build.py
```

`backend/src/main/resources/static/` 已包含构建后的页面，**不装 Node 也能直接运行**。
页面检查 / 截图可用 `python scripts\shoot.py --path "#/u/home" --login user:user123 --out shot.png`。

## 7. 接口与实时消息

- 统一响应：`{ code, message, data, traceId }`，`code=0` 成功。
- 鉴权：`Authorization: Bearer <token>`，登录 2 小时有效。
- WebSocket：`ws://127.0.0.1:8081/ws?token=<token>`，消息格式 `{type:"MESSAGE", message:{...}}`。
- 关键接口：
  - `POST /api/auth/login`、`PUT /api/auth/password`
  - `GET /api/departments`、`GET /api/vets?deptId=`、`GET /api/vets/{id}/schedules`
  - `POST /api/appointments`、`GET /api/appointments`、`POST /api/appointments/{id}/cancel`
  - `POST /api/appointments/{id}/check-in|start|finish`（签到同时支持医生与管理员前台）
  - `GET /api/pets/{id}/history`（宠物历史病历，主人本人 / 接诊医生 / 管理员）
  - `GET /api/bills`、`POST /api/bills/{id}/pay`、`POST /api/bills/{id}/refund`（管理员）
  - `GET /api/messages`、`GET /api/messages/unread-count`
  - `GET /api/admin/dashboard`、`GET /api/admin/appointments`、`GET /api/admin/medicines`
  - `GET /api/admin/reports?from=&to=`、`GET /api/admin/reports/export.csv`
  - `POST /api/admin/maintenance/daily-tasks`（手动执行爽约标记与提醒任务）

完整接口清单见设计文档第 5 章与 `docs/方案速览.md`。

### 自动测试

```powershell
python scripts\test_api.py        # 主链路：登录→预约→签到→接诊→开方→账单→支付
python scripts\test_edges.py      # 越权、满号、库存回滚、重复支付、账号禁用
python scripts\test_features.py   # 退费、前台签到、报表/CSV、提醒任务、参数校验、令牌吊销、并发取号
python scripts\test_ws.py         # 医生端 WebSocket 实时收到新预约（Python 版）
node   scripts\test_ws.mjs        # 同上，Node 22+ 环境可用
```

测试依赖 Python 3（`test_ws.py` 需要 `websockets`），Node 仅用于 `.mjs` 版本；运行系统本身不需要 Node。

## 8. Docker 部署

```powershell
cd deploy
Copy-Item .env.example .env
docker compose up -d --build
```

默认通过 `http://服务器IP/` 访问（Nginx 80 端口反代到 app:8081，并透传 WebSocket Upgrade）。
生产环境请在 `deploy/nginx.conf` 中配置域名与 HTTPS，并把 80 跳转到 443。
服务器建议：2 核 4G、Ubuntu 22.04/24.04，安全组只开放 22/80/443。

## 9. 设计文档与截图

- [设计与实现文档（Word）](docs/基于SpringBoot的宠物医院系统_设计与实现.docx)
- [方案速览](docs/方案速览.md)
- [验收记录](docs/验收记录.md)
- 图表目录：`docs/figures/`（架构图、ER 图、时序图、状态机、甘特图）
- 截图目录：`docs/screenshots/`

![登录](docs/screenshots/01-login.png)
![主人端首页](docs/screenshots/02-owner-home.png)
![管理看板](docs/screenshots/11-admin-dashboard.png)

## 10. 验收对照

| 验收点 | 本项目对应 |
|---|---|
| 前端增删改 → 后端 → 数据库 | 管理端科室/医生/药品/排班 CRUD；主人端预约与支付；H2/MySQL 数据实时变化 |
| 多端互动 | 主人下单后医生端 1 秒内收到 WebSocket 消息；签到、接诊、支付后主人收到站内信；离线消息可补拉 |
| 自动化测试 | `test_api.py`、`test_edges.py`、`test_features.py`、`test_ws.py` / `test_ws.mjs` 全部通过，输出见验收记录 |
| 不同网络访问 | Docker Compose + Nginx 公网部署；WebSocket 已配置 Upgrade |
| 文档完整 | Word 设计文档（40 页）、README、方案速览、验收记录、接口清单、截图与图表 |

## 11. 已知边界

- 未接入真实支付、短信、地图与微信登录；支付/退费为课程演示的模拟流程。
- 排班为上午/下午两个粗粒度时段，未细分到具体时间点。
- 医生评价、检验检查、住院管理、宠物头像上传为后续可扩展项（本版已补齐经营报表、退费、提醒任务与爽约处理）。
- 演示账号密码为课程统一口令；公网部署前必须修改所有默认密码，并通过 `APP_JWT_SECRET` 注入随机密钥。
- H2 适合本地演示；正式部署建议切换 MySQL 并配置 HTTPS；列表接口暂未做后端分页（客户端按需渲染）。
