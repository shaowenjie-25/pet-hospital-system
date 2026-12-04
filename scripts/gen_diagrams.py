"""生成设计文档所需的架构图 / ER 图 / 时序图 / 状态机 / 甘特图（HTML，再用无头浏览器截图）。"""
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "build", "diagrams")
os.makedirs(OUT, exist_ok=True)

CSS = """
* { box-sizing: border-box; margin: 0; padding: 0; }
body {
  font-family: "Microsoft YaHei", "Segoe UI", sans-serif;
  background: #f4f7f8;
  color: #0f172a;
  width: %(w)spx; height: %(h)spx;
  overflow: hidden;
}
.canvas { position: relative; width: %(w)spx; height: %(h)spx; background:
  radial-gradient(700px 380px at 8%% -6%%, rgba(13,148,136,.10), transparent 60%%),
  radial-gradient(600px 320px at 102%% 0%%, rgba(245,158,11,.08), transparent 55%%), #f7fafb; }
.title { position: absolute; left: 40px; top: 26px; font-size: 22px; font-weight: 800; letter-spacing: .5px; }
.title small { display: block; font-size: 12px; color: #7b8794; font-weight: 500; margin-top: 4px; letter-spacing: 0; }
.node { position: absolute; border-radius: 12px; background: #fff; border: 1px solid #dbe4e8;
  box-shadow: 0 6px 18px rgba(15,23,42,.05); padding: 10px 12px; }
.node b { display: block; font-size: 14px; font-weight: 700; }
.node span { display: block; font-size: 11px; color: #7b8794; margin-top: 2px; line-height: 1.4; }
.node.teal { background: linear-gradient(150deg,#0b5b53,#0d9488); border-color: transparent; color: #eafaf7; }
.node.teal span { color: rgba(255,255,255,.75); }
.node.soft { background: #f0fdfa; border-color: #99f6e4; }
.node.warm { background: #fffbeb; border-color: #fde68a; }
.node.dark { background: #0c1a1f; border-color: #0c1a1f; color: #d7ecee; }
.node.dark span { color: #8fb0b4; }
.node.center { border: 1.6px solid #0d9488; box-shadow: 0 0 0 4px rgba(13,148,136,.08), 0 10px 24px rgba(13,148,136,.12); }
.band { position: absolute; border: 1px dashed #c8d6dc; border-radius: 18px; background: rgba(255,255,255,.45); }
.band-label { position: absolute; font-size: 12px; font-weight: 700; color: #0b7c72; letter-spacing: 1px; }
.lifeline { position: absolute; width: 1px; background: #cbd8dd; top: 150px; bottom: 60px; }
.lifehead { position: absolute; text-align: center; }
.lifehead b { display: block; font-size: 13px; }
.lifehead span { font-size: 11px; color: #7b8794; }
.note { position: absolute; font-size: 11px; color: #6b7a86; line-height: 1.6; }
.legend { position: absolute; right: 40px; bottom: 24px; font-size: 11px; color: #7b8794; }
.legend i { display: inline-block; width: 18px; height: 8px; border-radius: 3px; margin-right: 6px; vertical-align: 1px; }
.step { position: absolute; background: #fff; border: 1px solid #dbe4e8; border-radius: 8px;
  font-size: 11px; color: #334155; padding: 5px 8px; box-shadow: 0 2px 6px rgba(15,23,42,.04); }
.step em { font-style: normal; color: #0b7c72; font-weight: 700; }
.axis { position: absolute; font-size: 11px; color: #7b8794; }
.task { position: absolute; height: 24px; border-radius: 7px; background: linear-gradient(90deg,#2dd4bf,#0d9488);
  color: #fff; font-size: 11px; font-weight: 600; display: flex; align-items: center; padding: 0 9px; }
.task.amber { background: linear-gradient(90deg,#fbbf24,#f59e0b); color: #4a2c00; }
.task.navy { background: linear-gradient(90deg,#334155,#0f172a); }
"""


def esc(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


class Diagram:
    def __init__(self, name, w, h, title, sub=""):
        self.name, self.w, self.h = name, w, h
        self.parts = []
        self.lines = []
        self.title = title
        self.sub = sub

    def node(self, x, y, w, h, title, sub="", cls=""):
        self.parts.append(
            f'<div class="node {cls}" style="left:{x}px;top:{y}px;width:{w}px;height:{h}px">'
            f"<b>{esc(title)}</b>" + (f"<span>{esc(sub)}</span>" if sub else "") + "</div>")
        return (x, y, w, h)

    def band(self, x, y, w, h, label):
        self.parts.append(f'<div class="band" style="left:{x}px;top:{y}px;width:{w}px;height:{h}px"></div>')
        self.parts.append(f'<div class="band-label" style="left:{x+12}px;top:{y-20}px">{esc(label)}</div>')

    def step(self, x, y, w, text):
        self.parts.append(f'<div class="step" style="left:{x}px;top:{y}px;width:{w}px">{text}</div>')

    def note(self, x, y, text, w=260):
        self.parts.append(f'<div class="note" style="left:{x}px;top:{y}px;width:{w}px">{text}</div>')

    def legend(self, text):
        self.parts.append(f'<div class="legend">{text}</div>')

    def arrow(self, a, b, side_a="r", side_b="l", label="", dashed=False, color="#94a3b8", bend=0):
        ax, ay = self.anchor(a, side_a)
        bx, by = self.anchor(b, side_b)
        if side_a in ("r", "l") and bend:
            path = f"M{ax},{ay} C{(ax+bx)/2},{ay+bend} {(ax+bx)/2},{by+bend} {bx},{by}"
        elif side_a in ("b", "t") and bend:
            path = f"M{ax},{ay} C{ax+bend},{(ay+by)/2} {bx+bend},{(ay+by)/2} {bx},{by}"
        else:
            path = f"M{ax},{ay} L{bx},{by}"
        dash = ' stroke-dasharray="6 4"' if dashed else ""
        self.lines.append(
            f'<path d="{path}" fill="none" stroke="{color}" stroke-width="1.6"{dash} marker-end="url(#arrow)"/>')
        if label:
            mx, my = (ax + bx) / 2, (ay + by) / 2
            self.lines.append(
                f'<text x="{mx}" y="{my-6}" font-size="11" fill="#64748b" text-anchor="middle" '
                f'stroke="#f7fafb" stroke-width="4" paint-order="stroke">{esc(label)}</text>')

    @staticmethod
    def anchor(box, side):
        x, y, w, h = box
        return {"l": (x, y + h / 2), "r": (x + w, y + h / 2),
                "t": (x + w / 2, y), "b": (x + w / 2, y + h)}[side]

    def save(self):
        svg = (f'<svg class="lines" width="{self.w}" height="{self.h}" '
               f'style="position:absolute;left:0;top:0" xmlns="http://www.w3.org/2000/svg">'
               f'<defs><marker id="arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" '
               f'orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="#94a3b8"/></marker></defs>'
               + "".join(self.lines) + "</svg>")
        html = (f'<!doctype html><html><head><meta charset="utf-8"><style>'
                + (CSS % {"w": self.w, "h": self.h})
                + '</style></head><body><div class="canvas">'
                + f'<div class="title">{esc(self.title)}<small>{esc(self.sub)}</small></div>'
                + svg + "".join(self.parts) + "</div></body></html>")
        with open(os.path.join(OUT, self.name + ".html"), "w", encoding="utf-8") as f:
            f.write(html)
        print("wrote", self.name)


# ---------------------------------------------------------------- 架构图
d = Diagram("architecture", 1320, 720, "宠康 PawCare 系统总体架构",
            "三端一体 · 分层设计 · REST + WebSocket 双通道")
d.band(30, 96, 240, 560, "① 用户层")
d.band(300, 96, 230, 560, "② 接入层")
d.band(560, 96, 480, 560, "③ 业务层")
d.band(1070, 96, 220, 560, "④ 数据层")

owner = d.node(50, 140, 200, 86, "宠物主人端 H5", "档案 · 预约 · 病历 · 账单", "soft")
vet = d.node(50, 260, 200, 86, "医生工作台", "候诊队列 · 接诊 · 处方", "soft")
admin = d.node(50, 380, 200, 86, "管理后台", "排班 · 药品 · 用户 · 看板", "soft")
d.note(50, 500, "同一套静态资源，按登录角色进入不同工作区；<br>页面由原生 ES Module 路由驱动，零构建。", 205)

sec = d.node(315, 150, 200, 78, "Spring Security", "BCrypt · JWT · 角色鉴权", "dark")
api = d.node(315, 256, 200, 78, "REST API 层", "统一响应 · 参数校验 · 异常处理", "dark")
ws = d.node(315, 362, 200, 78, "WebSocket", "握手鉴权 · 站内信推送", "dark")
d.note(315, 480, "所有请求携带 Bearer Token；<br>写操作按数据归属二次校验。", 200)

biz = [("认证与账号", "登录 / 注册 / 改密"), ("宠物档案", "宠物 CRUD / 归属校验"),
       ("预约挂号", "排班 / 占号 / 取消"), ("接诊病历", "叫号 / 病历 / 完成"),
       ("处方库存", "开方 / 条件扣减"), ("账单支付", "生成 / 支付 / 防重"),
       ("消息通知", "站内信 / WS 推送"), ("统计看板", "KPI / 趋势 / 预警")]
boxes = []
for i, (t, s) in enumerate(biz):
    col, row = i % 2, i // 2
    boxes.append(d.node(580 + col * 230, 140 + row * 104, 210, 84, t, s, "teal" if i == 2 else ""))

jpa = d.node(1085, 150, 190, 78, "JPA / Hibernate", "实体映射 · 事务", "")
d.node(1085, 256, 190, 78, "H2 / MySQL 8", "演示 / 生产", "warm")
d.node(1085, 362, 190, 78, "JWT 无状态会话", "2 小时有效期", "")
d.note(1080, 480, "首次启动自动建表并写入演示数据；<br>切换 MySQL 只需启用 mysql profile。", 195)

d.arrow(owner, sec, "r", "l", "")
d.arrow(vet, api, "r", "l", "")
d.arrow(admin, ws, "r", "l", "")
d.arrow(sec, boxes[0], "r", "l", "HTTP")
d.arrow(api, boxes[0], "r", "l", "调用")
d.arrow(ws, boxes[6], "r", "l", "推送")
d.arrow(boxes[2], jpa, "r", "l", "读写")
d.save()

# ---------------------------------------------------------------- ER 图
e = Diagram("er", 1480, 780, "核心数据模型（ER 图）",
            "14 张表覆盖档案、排班、就诊、处方、账单与消息")
user = e.node(60, 90, 180, 84, "sys_user 用户", "主人 / 医生 / 管理员", "soft")
pet = e.node(290, 90, 180, 84, "pet 宠物档案", "species · weight · allergy")
appt = e.node(520, 90, 200, 84, "appointment 预约", "status · queue_no · fee", "center")
record = e.node(770, 90, 190, 84, "medical_record 病历", "诊断 / 治疗 / 医嘱")
rx = e.node(1010, 90, 190, 84, "prescription 处方", "total_amount · status")
bill = e.node(1250, 90, 180, 84, "bill 账单", "consult + medicine", "warm")

dept = e.node(60, 300, 180, 84, "department 科室", "name · code · sort_no")
v = e.node(290, 300, 180, 84, "vet 医生", "title · consult_fee")
sch = e.node(520, 300, 200, 84, "vet_schedule 排班", "work_date · period · booked")
log = e.node(770, 300, 190, 84, "appointment_log", "状态流转轨迹")
item = e.node(1010, 300, 190, 84, "prescription_item", "qty · dosage · days")
med = e.node(1250, 300, 180, 84, "medicine 药品", "stock · warn_stock")

msg = e.node(60, 520, 180, 84, "message 站内信", "type · is_read")
notice = e.node(290, 520, 180, 84, "notice 公告", "health / activity")
e.note(520, 520, "关系说明：<br>"
       "· 一位主人对应多只宠物、多条预约与账单<br>"
       "· 一次预约对应一份病历、一张处方、一张账单<br>"
       "· 一张处方包含多条明细，明细引用药品并扣减库存<br>"
       "· 医生与排班、排班与预约均为 1:N；状态流转写入日志表<br>· message 通过 user_id 关联用户；notice 为独立表，未画连线", 470)

e.arrow(user, pet, "r", "l", "1:N")
e.arrow(pet, appt, "r", "l", "1:N")
e.arrow(appt, record, "r", "l", "1:1")
e.arrow(record, rx, "r", "l", "1:1")
e.arrow(rx, bill, "r", "l", "1:1", dashed=True)
e.arrow(dept, v, "r", "l", "1:N")
e.arrow(v, sch, "r", "l", "1:N")
e.arrow(sch, appt, "t", "b", "1:N", bend=60)
e.arrow(appt, log, "b", "t", "1:N", bend=-40)
e.arrow(rx, item, "b", "t", "1:N", bend=-30)
e.arrow(item, med, "r", "l", "N:1")
e.legend("<i style='background:#0d9488'></i>核心表 &nbsp; <i style='background:#fbbf24'></i>资金相关 &nbsp; <i style='background:#cbd5e1'></i>弱关联")
e.save()

# ---------------------------------------------------------------- 时序图
s = Diagram("sequence", 1380, 880, "预约挂号时序（含并发占号）",
            "条件更新保证号源不超卖，事务提交后再推送消息")
lanes = [("宠物主人", "H5"), ("前端 SPA", "校验与渲染"), ("AppointmentController", "REST"),
         ("AppointmentService", "业务事务"), ("数据库", "H2 / MySQL"), ("医生工作台", "WebSocket")]
xs = [120, 340, 560, 800, 1040, 1270]
for i, (a, b) in enumerate(lanes):
    s.parts.append(f'<div class="lifehead" style="left:{xs[i]-70}px;top:100px;width:140px">'
                   f"<b>{a}</b><span>{b}</span></div>")
    s.parts.append(f'<div class="lifeline" style="left:{xs[i]}px"></div>')
y = 170
steps = [
    (0, 1, "① 选择科室 / 医生 / 时段，提交预约"),
    (1, 2, "② POST /api/appointments"),
    (2, 3, "③ 参数校验 + 归属校验"),
    (3, 4, "④ UPDATE schedule SET booked=booked+1<br>WHERE id=? AND booked &lt; capacity"),
    (4, 3, "⑤ 影响行数 = 1 → 占号成功"),
    (3, 4, "⑥ INSERT appointment / appointment_log"),
    (3, 0, "⑦ 返回预约号与取号（事务提交）"),
    (3, 5, "⑧ 站内信落库 + WebSocket 推送新预约"),
]
for a, b, text in steps:
    x1, x2 = xs[a], xs[b]
    mid = (x1 + x2) / 2
    width = abs(x2 - x1)
    left = min(x1, x2)
    s.lines.append(f'<line x1="{x1}" y1="{y}" x2="{x2}" y2="{y}" stroke="#94a3b8" stroke-width="1.6" marker-end="url(#arrow)"/>')
    s.parts.append(f'<div class="step" style="left:{mid-120}px;top:{y-32}px;width:240px;text-align:center">{text}</div>')
    y += 74
s.note(60, y + 10, "并发场景：两名主人同时抢最后一个号，数据库条件更新只有一条能成功，"
       "另一条返回 409 并提示“号源已满”，从根上避免超卖。", 620)
s.legend("提示：⑦ 的提交发生在事务提交之后，避免推送出尚未落库的消息")
s.save()

# ---------------------------------------------------------------- 状态机
st = Diagram("state", 1240, 560, "预约状态机",
             "六种状态、五类流转，所有变更写入 appointment_log")
b1 = st.node(80, 200, 170, 80, "BOOKED 已预约", "占用号源", "soft")
b2 = st.node(360, 200, 170, 80, "CHECKED_IN 已签到", "到院候诊", "soft")
b3 = st.node(640, 200, 170, 80, "IN_CONSULT 就诊中", "医生接诊", "soft")
b4 = st.node(920, 200, 170, 80, "FINISHED 已完成", "病历 + 处方 + 账单", "teal")
b5 = st.node(360, 400, 170, 80, "CANCELLED 已取消", "释放号源", "warm")
st.arrow(b1, b2, "r", "l", "医生签到 / 到院")
st.arrow(b2, b3, "r", "l", "开始接诊")
st.arrow(b3, b4, "r", "l", "提交病历与处方")
st.arrow(b1, b5, "b", "t", "主人取消", bend=-40)
st.arrow(b2, b5, "b", "t", "管理员取消", bend=0)
st.note(700, 430, "规则：<br>· 只有 BOOKED 可由主人取消，取消后号源 -1<br>"
       "· 鉴权：主人仅本人预约；医生仅分配到自己的预约；管理员全量<br>"
       "· 完成就诊要求状态为 IN_CONSULT 且未生成病历，重复提交返回 409", 260)
st.legend("<i style='background:#0d9488'></i>终态 &nbsp; <i style='background:#fbbf24'></i>取消分支")
st.save()

# ---------------------------------------------------------------- 甘特图
g = Diagram("gantt", 1240, 560, "四周实施计划",
            "两人协作，每周一个可演示里程碑")
weeks = ["第 1 周", "第 2 周", "第 3 周", "第 4 周"]
for i, w in enumerate(weeks):
    g.parts.append(f'<div class="axis" style="left:{260+i*230}px;top:110px;font-weight:700">{w}</div>')
tasks = [
    ("需求分析与用例", 0, 1, "navy"), ("数据库与接口设计", 0, 1, "navy"),
    ("后端骨架 / 登录 / 档案", 0, 2, ""), ("预约排班与抢占号源", 1, 1, ""),
    ("接诊病历与处方库存", 1, 1, ""), ("账单支付与消息推送", 2, 1, ""),
    ("管理端与数据看板", 2, 1, ""), ("联调、测试与缺陷修复", 2, 1, "amber"),
    ("设计文档与截图", 3, 1, "amber"), ("部署与答辩准备", 3, 1, "navy"),
]
for i, (name, start, span, cls) in enumerate(tasks):
    top = 150 + i * 38
    g.parts.append(f'<div class="axis" style="left:40px;top:{top+4}px;width:210px">{name}</div>')
    g.parts.append(f'<div class="task {cls}" style="left:{260+start*230}px;top:{top}px;width:{span*220}px"></div>')
g.note(620, 96, "里程碑：M1 能登录 · M2 预约闭环 · M3 就诊与账单闭环 · M4 可演示", 560)
g.save()
