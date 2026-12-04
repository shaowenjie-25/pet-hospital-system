#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""权限、边界与并发测试：越权、满号、库存不足回滚、取消释放号源、账号禁用。"""
import json
import sys
import urllib.error
import urllib.request
from datetime import date, timedelta

BASE = "http://127.0.0.1:8081"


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
    return status, payload


def login(username, password):
    _, data = call("POST", "/api/auth/login", {"username": username, "password": password})
    return data["data"]["token"]


def ok(name, detail=""):
    print(f"  [PASS] {name}" + (f" — {detail}" if detail else ""))


def main():
    owner = login("user", "user123")
    owner2 = login("user2", "user123")
    vet = login("vet1", "vet123")
    admin = login("admin", "admin123")

    print("== 1. 越权访问 ==")
    status, body = call("GET", "/api/admin/users", token=owner, expect=403)
    ok("主人访问管理端接口", f"HTTP {status} · {body['message']}")

    status, body = call("GET", "/api/admin/dashboard", token=vet, expect=403)
    ok("医生访问管理端看板", f"HTTP {status} · {body['message']}")

    pets = call("GET", "/api/pets", token=owner2)[1]["data"]
    status, body = call("GET", f"/api/pets/{pets[0]['id']}", token=owner, expect=403)
    ok("主人读取他人宠物档案", f"HTTP {status} · {body['message']}")

    print("== 2. 号源并发 ==")
    depts = call("GET", "/api/departments")[1]["data"]
    vets = call("GET", f"/api/vets?deptId={depts[-1]['id']}")[1]["data"]
    start = (date.today() + timedelta(days=7)).isoformat()
    call("POST", "/api/admin/schedules/generate",
         {"vetId": vets[0]["id"], "startDate": start, "days": 1, "capacity": 1}, token=admin)
    slots = call("GET", f"/api/vets/{vets[0]['id']}/schedules?days=8", token=owner)[1]["data"]
    slot = next(s for s in slots if s["workDate"] == start and s["period"] == "AM")
    assert slot["capacity"] == 1

    mine = call("GET", "/api/pets", token=owner)[1]["data"]
    other = call("GET", "/api/pets", token=owner2)[1]["data"]
    first = call("POST", "/api/appointments",
                 {"petId": mine[0]["id"], "scheduleId": slot["id"], "symptom": "占满唯一号源"}, owner)[1]
    assert first["code"] == 0
    status, body = call("POST", "/api/appointments",
                        {"petId": other[0]["id"], "scheduleId": slot["id"], "symptom": "抢最后一个号"},
                        token=owner2, expect=409)
    ok("容量为 1 的时段第二次预约", f"HTTP {status} · {body['message']}")

    print("== 3. 取消释放号源 ==")
    appt_id = first["data"]["id"]
    call("POST", f"/api/appointments/{appt_id}/cancel", {"reason": "TEST 行程冲突"}, token=owner)
    slots2 = call("GET", f"/api/vets/{vets[0]['id']}/schedules?days=8", token=owner)[1]["data"]
    slot2 = next(s for s in slots2 if s["id"] == slot["id"])
    assert slot2["remaining"] == 1
    ok("取消后号源恢复", f"剩余 {slot2['remaining']}，已约 {slot2['booked']}")

    print("== 4. 库存不足回滚 ==")
    target = call("GET", "/api/appointments/1", token=vet)[1]["data"]
    if target["status"] != "IN_CONSULT":
        if target["status"] == "BOOKED":
            call("POST", "/api/appointments/1/check-in", None, vet)
        if target["status"] in ("BOOKED", "CHECKED_IN"):
            call("POST", "/api/appointments/1/start", None, vet)
    medicines = call("GET", "/api/medicines", token=vet)[1]["data"]
    m = next(x for x in medicines if x["code"] == "M005")
    stock = m["stock"]
    status, body = call("POST", "/api/appointments/1/finish", {
        "chiefComplaint": "TEST", "diagnosis": "TEST", "items": [
            {"medicineId": m["id"], "qty": stock + 100, "dosage": "TEST", "days": 1}]
    }, vet, expect=409)
    ok("处方超库存被拒绝", f"HTTP {status} · {body['message']}")

    detail = call("GET", "/api/appointments/1", token=vet)[1]["data"]
    assert detail["record"] is None and detail["status"] == "IN_CONSULT"
    ok("事务回滚：未生成病历、状态不变", f"status={detail['status']}, record={detail['record']}")

    print("== 5. 状态机与重复提交 ==")
    status, body = call("POST", "/api/appointments/1/check-in", None, vet, expect=409)
    ok("就诊中重复签到", f"HTTP {status} · {body['message']}")

    print("== 6. 账号禁用即时生效 ==")
    users = call("GET", "/api/admin/users", token=admin)[1]["data"]
    victim = next(u for u in users if u["username"] == "user2")
    call("PUT", f"/api/admin/users/{victim['id']}/status", None, admin)
    status, body = call("POST", "/api/auth/login", {"username": "user2", "password": "user123"},
                        expect=401)
    ok("禁用后登录被拒绝", f"HTTP {status} · {body['message']}")
    call("PUT", f"/api/admin/users/{victim['id']}/status", None, admin)
    login("user2", "user123")
    ok("恢复启用后可正常登录")

    print("\nALL EDGE CHECKS PASSED")


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        print("\n[FAILED] " + repr(e))
        sys.exit(1)
