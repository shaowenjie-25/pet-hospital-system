#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""宠康 PawCare 端到端接口测试：登录 → 预约 → 签到 → 接诊 → 开方 → 账单 → 支付。"""
import json
import sys
import urllib.error
import urllib.request
from datetime import date, timedelta

BASE = "http://127.0.0.1:8081"
FAILED = []


def call(method, path, body=None, token=None, expect=200):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            status, payload = resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        status, payload = e.code, json.loads(e.read().decode("utf-8"))
    if expect is not None and status != expect:
        raise AssertionError(f"{method} {path} 期望 {expect} 实际 {status}: {payload}")
    return payload


def ok(name, detail=""):
    print(f"  [PASS] {name}" + (f" — {detail}" if detail else ""))


def login(username, password):
    data = call("POST", "/api/auth/login", {"username": username, "password": password})["data"]
    return data["token"], data["user"]


def main():
    print("== 1. 三种角色登录 ==")
    owner, owner_user = login("user", "user123")
    vet, vet_user = login("vet1", "vet123")
    admin, admin_user = login("admin", "admin123")
    ok("宠物主人 / 医生 / 管理员登录", f"{owner_user['nickname']} · {vet_user['nickname']} · {admin_user['nickname']}")

    print("== 2. 基础数据 ==")
    pets = call("GET", "/api/pets", token=owner)["data"]
    depts = call("GET", "/api/departments")["data"]
    vets = call("GET", "/api/vets?deptId=" + str(depts[0]["id"]))["data"]
    assert pets and depts and vets
    ok("宠物档案 / 科室 / 医生", f"{len(pets)} 只宠物，{len(depts)} 个科室，{len(vets)} 位内科医生")

    print("== 3. 预约挂号 ==")
    target = (date.today() + timedelta(days=3)).isoformat()
    slots = call("GET", f"/api/vets/{vets[0]['id']}/schedules?days=7", token=owner)["data"]
    slot = next(s for s in slots if s["workDate"] == target and s["remaining"] > 0 and s["status"] == 1)
    before = slot["remaining"]
    appt = call("POST", "/api/appointments",
                {"petId": pets[0]["id"], "scheduleId": slot["id"], "symptom": "TEST：连续两天呕吐，精神一般"},
                token=owner)["data"]
    ok("创建预约", f"{appt['apptNo']} · {appt['workDate']} {appt['period']} · 取号 {appt['queueNo']}")

    conflict = call("POST", "/api/appointments",
                    {"petId": pets[0]["id"], "scheduleId": slot["id"], "symptom": "重复提交"},
                    token=owner, expect=409)
    ok("同一宠物同一时段重复预约被拦截", f"HTTP 409 · {conflict['message']}")

    slots2 = call("GET", f"/api/vets/{vets[0]['id']}/schedules?days=7", token=owner)["data"]
    after = next(s for s in slots2 if s["id"] == slot["id"])["remaining"]
    assert after == before - 1
    ok("号源原子递减", f"{before} → {after}")

    print("== 4. 医生接诊 ==")
    call("POST", f"/api/appointments/{appt['id']}/check-in", None, vet)
    started = call("POST", f"/api/appointments/{appt['id']}/start", None, vet)["data"]
    assert started["status"] == "IN_CONSULT"
    ok("签到 → 开始接诊", started["status"])

    medicines = call("GET", "/api/medicines", token=vet)["data"]
    m1 = next(m for m in medicines if m["code"] == "M001")
    m4 = next(m for m in medicines if m["code"] == "M004")
    stock_before = (m1["stock"], m4["stock"])

    finished = call("POST", f"/api/appointments/{appt['id']}/finish", {
        "chiefComplaint": "TEST 呕吐三天，食欲废绝",
        "temperature": 38.6,
        "weightKg": 4.6,
        "diagnosis": "TEST 急性胃肠炎",
        "treatment": "止吐、补液，口服益生菌",
        "advice": "少量多餐，48 小时后复诊",
        "followUpDate": (date.today() + timedelta(days=2)).isoformat(),
        "items": [
            {"medicineId": m1["id"], "qty": 2, "dosage": "每次半片，每日 2 次", "days": 5},
            {"medicineId": m4["id"], "qty": 1, "dosage": "每次 1 袋，每日 2 次", "days": 3},
        ],
    }, vet)["data"]
    assert finished["status"] == "FINISHED" and finished["record"] and finished["prescription"]
    bill = finished["bill"]
    expected = 60 + 2 * 38 + 45
    assert float(bill["totalAmount"]) == expected, (bill["totalAmount"], expected)
    ok("完成就诊并生成病历 / 处方 / 账单",
       f"诊断={finished['record']['diagnosis']}，账单 {bill['billNo']} = ¥{bill['totalAmount']}")

    medicines2 = call("GET", "/api/medicines", token=vet)["data"]
    m1b = next(m for m in medicines2 if m["code"] == "M001")
    m4b = next(m for m in medicines2 if m["code"] == "M004")
    assert (m1b["stock"], m4b["stock"]) == (stock_before[0] - 2, stock_before[1] - 1)
    ok("处方扣减库存", f"M001 {stock_before[0]}→{m1b['stock']}，M004 {stock_before[1]}→{m4b['stock']}")

    print("== 5. 账单支付 ==")
    paid = call("POST", f"/api/bills/{bill['id']}/pay", {"payMethod": "WECHAT"}, owner)["data"]
    assert paid["status"] == "PAID"
    ok("账单支付", f"{paid['billNo']} ¥{paid['totalAmount']} · {paid['payMethod']}")

    again = call("POST", f"/api/bills/{bill['id']}/pay", {"payMethod": "WECHAT"}, owner, expect=409)
    ok("重复支付被拦截", f"HTTP 409 · {again['message']}")

    print("== 6. 消息与看板 ==")
    unread = call("GET", "/api/messages/unread-count", token=owner)["data"]["count"]
    assert unread >= 1
    ok("站内信未读数", f"{unread} 条")

    dash = call("GET", "/api/admin/dashboard", token=admin)["data"]
    overview = dash["overview"]
    assert overview["todayRevenue"] >= 0 and overview["lowStockCount"] >= 1
    ok("管理端看板", f"今日预约 {overview['todayAppointments']}，本月收入 ¥{overview['monthRevenue']}，"
                     f"库存预警 {overview['lowStockCount']}")

    today = date.today().isoformat()
    trend_today = next(t for t in dash["trend"] if t["date"] == today)
    ok("近 7 天趋势含今日数据", f"{trend_today['appointments']} 个预约 / ¥{trend_today['revenue']}")

    print("\nALL API CHECKS PASSED")


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        print("\n[FAILED] " + repr(e))
        sys.exit(1)
