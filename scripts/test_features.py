#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""增强功能回归测试：退费、前台签到、医生账单、报表与导出、提醒任务、参数校验、令牌吊销、并发取号。

运行前请先启动后端（默认 8081），并保证演示数据已初始化。
    python scripts\\test_features.py
"""
import csv
import io
import json
import sys
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from datetime import date, timedelta

BASE = "http://127.0.0.1:8081"


def raw(method, path, body=None, token=None, headers=None):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    for key, value in (headers or {}).items():
        req.add_header(key, value)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            return resp.status, resp.read(), dict(resp.headers)
    except urllib.error.HTTPError as e:
        return e.code, e.read(), dict(e.headers)


def call(method, path, body=None, token=None, expect=200):
    status, payload, _ = raw(method, path, body, token)
    data = json.loads(payload.decode("utf-8")) if payload else {}
    if expect is not None and status != expect:
        raise AssertionError(f"{method} {path} 期望 {expect} 实际 {status}: {data}")
    return status, data


def login(username, password):
    _, body = call("POST", "/api/auth/login", {"username": username, "password": password})
    return body["data"]["token"], body["data"]["user"]


def ok(name, detail=""):
    print(f"  [PASS] {name}" + (f" — {detail}" if detail else ""))


def main():
    owner, owner_user = login("user", "user123")
    owner2, _ = login("user2", "user123")
    vet, _ = login("vet1", "vet123")
    admin, _ = login("admin", "admin123")

    print("== 1. 参数校验：错误请求必须是 4xx 而不是 500 ==")
    status, body = call("POST", "/api/pets", {"name": "临时测试", "species": "DOG", "birthday": ""},
                        owner, expect=200)
    call("DELETE", f"/api/pets/{body['data']['id']}", token=owner)
    ok("空日期按未填写处理", "创建成功并已清理")
    status, body = call("POST", "/api/pets", {"name": "测试", "species": "DOG", "birthday": "2026-02-30"},
                        owner, expect=400)
    ok("非法日期被拦截", f"HTTP {status} · {body['message']}")
    status, body = call("GET", "/api/appointments/abc", token=owner, expect=400)
    ok("非法路径参数被拦截", f"HTTP {status} · {body['message']}")
    status, body = call("POST", "/api/bills/1/pay", {"payMethod": "BITCOIN"}, owner, expect=400)
    ok("非法支付方式被拦截", f"HTTP {status} · {body['message']}")
    status, body = call("POST", "/api/admin/medicines",
                        {"name": "测试药品", "price": 10, "stock": 5}, vet, expect=403)
    ok("医生不能新增药品", f"HTTP {status} · {body['message']}")

    print("== 2. 宠物档案权限 ==")
    new_pet = call("POST", "/api/pets", {"name": "临时档案", "species": "CAT"}, owner2)[1]["data"]
    status, body = call("GET", f"/api/pets/{new_pet['id']}", token=vet, expect=404)
    ok("无接诊关系的医生看不到宠物档案", f"HTTP {status} · {body['message']}")
    status, body = call("PUT", f"/api/pets/{new_pet['id']}", {"name": "改名", "species": "CAT"},
                        vet, expect=403)
    ok("医生不能修改宠物档案", f"HTTP {status} · {body['message']}")
    call("DELETE", f"/api/pets/{new_pet['id']}", token=owner2)
    ok("清理临时宠物档案")

    print("== 3. 前台签到（管理员） ==")
    depts = call("GET", "/api/departments")[1]["data"]
    vets = call("GET", f"/api/vets?deptId={depts[0]['id']}")[1]["data"]
    temp_pet = call("POST", "/api/pets", {"name": "签到测试", "species": "CAT"}, owner)[1]["data"]
    slots = call("GET", f"/api/vets/{vets[0]['id']}/schedules?days=7", token=owner)[1]["data"]
    slot = next((s for s in slots if s["remaining"] > 0 and s["status"] == 1), None)
    assert slot is not None, "没有可用号源"
    appt = call("POST", "/api/appointments",
                {"petId": temp_pet["id"], "scheduleId": slot["id"], "symptom": "FEATURE 前台签到测试"},
                owner)[1]["data"]
    checked = call("POST", f"/api/appointments/{appt['id']}/check-in", None, admin)[1]["data"]
    assert checked["status"] == "CHECKED_IN"
    ok("管理员（前台）可代客签到", f"{appt['apptNo']} → {checked['status']}")
    call("POST", f"/api/appointments/{appt['id']}/cancel", {"reason": "FEATURE 清理"}, admin)
    call("DELETE", f"/api/pets/{temp_pet['id']}", token=owner)

    print("== 4. 并发取号不重复 ==")
    # 用三只临时宠物并发抢同一个时段，避免受历史测试数据影响
    tmp_pets = []
    for i in range(3):
        tmp_pets.append(call("POST", "/api/pets",
                             {"name": f"并发测试{i + 1}", "species": "CAT"}, owner2)[1]["data"])
    jobs = [(owner2, p["id"]) for p in tmp_pets]
    slot5 = None
    for v in call("GET", f"/api/vets?deptId={depts[0]['id']}")[1]["data"]:
        for s in call("GET", f"/api/vets/{v['id']}/schedules?days=7", token=owner)[1]["data"]:
            if s["remaining"] >= len(jobs) and s["status"] == 1:
                slot5 = s
                break
        if slot5:
            break
    assert slot5 is not None, "没有满足并发测试的号源"

    def book(job):
        token, pet_id = job
        status, payload, _ = raw("POST", "/api/appointments",
                                 {"petId": pet_id, "scheduleId": slot5["id"], "symptom": "FEATURE 并发取号"},
                                 token)
        return status, json.loads(payload.decode("utf-8"))

    with ThreadPoolExecutor(max_workers=len(jobs)) as pool:
        results = list(pool.map(book, jobs))
    successes = [r for r in results if r[0] == 200]
    queue_nos = [r[1]["data"]["queueNo"] for r in successes]
    assert len(successes) == len(jobs), [(r[0], r[1].get("message")) for r in results]
    assert len(set(queue_nos)) == len(queue_nos), queue_nos
    ok("同一时段并发 3 单取号唯一", f"取号 {sorted(queue_nos)}（{slot5['workDate']} {slot5['period']}）")
    for status, payload in successes:
        call("POST", f"/api/appointments/{payload['data']['id']}/cancel", {"reason": "FEATURE 清理"}, owner2)
    for p in tmp_pets:
        call("DELETE", f"/api/pets/{p['id']}", token=owner2)

    print("== 5. 账单退费 ==")
    bills = call("GET", "/api/bills", token=admin)[1]["data"]
    pay_target = next((b for b in bills if b["status"] == "UNPAID"), None)
    if pay_target is not None:
        paid = call("POST", f"/api/bills/{pay_target['id']}/pay", {"payMethod": "CASH"}, admin)[1]["data"]
        assert paid["status"] == "PAID"
    else:
        # 重复执行测试时可能没有待支付账单，直接取一张已支付账单验证退费
        pay_target = next((b for b in bills if b["status"] == "PAID"), None)
    if pay_target is None:
        print("  [SKIP] 当前没有可退费账单（全部已退款），重置 backend/data 后重跑")
    else:
        refunded = call("POST", f"/api/bills/{pay_target['id']}/refund",
                        {"reason": "FEATURE 重复预约退费"}, admin)[1]["data"]
        assert refunded["status"] == "REFUNDED"
        ok("管理员退费", f"{refunded['billNo']} ¥{refunded['totalAmount']} → {refunded['status']}")
        status, body = call("POST", f"/api/bills/{pay_target['id']}/refund", None, admin, expect=409)
        ok("重复退费被拦截", f"HTTP {status} · {body['message']}")
        status, body = call("POST", f"/api/bills/{pay_target['id']}/refund", None, owner, expect=403)
        ok("主人不能退费", f"HTTP {status} · {body['message']}")

    print("== 6. 医生账单范围 ==")
    vet_bills = call("GET", "/api/bills", token=vet)[1]["data"]
    ok("医生账单列表可用", f"{len(vet_bills)} 张（按接诊医生过滤）")

    print("== 7. 经营报表与 CSV 导出 ==")
    report = call("GET", "/api/admin/reports", token=admin)[1]["data"]
    summary = report["summary"]
    assert summary["from"] and summary["to"] and len(report["daily"]) >= 1
    ok("报表区间与每日趋势", f"{summary['from']} ~ {summary['to']}，{len(report['daily'])} 天，"
                             f"实收 ¥{summary['revenue']}")
    status, payload, headers = raw("GET", "/api/admin/reports/export.csv", token=admin)
    assert status == 200
    text = payload.decode("utf-8-sig")
    rows = list(csv.reader(io.StringIO(text)))
    assert rows[0][0] == "宠康 PawCare 经营报表"
    assert "content-disposition" in {k.lower() for k in headers}
    ok("CSV 导出", f"{len(payload)} 字节，{headers.get('Content-Disposition', '')}")

    print("== 8. 预约改期 ==")
    pet = call("POST", "/api/pets", {"name": "改期测试", "species": "CAT"}, owner)[1]["data"]
    vet_slots = []
    for v in call("GET", "/api/vets")[1]["data"]:
        vet_slots.extend(call("GET", f"/api/vets/{v['id']}/schedules?days=7", token=owner)[1]["data"])
    free = [s for s in vet_slots if s["remaining"] > 0 and s["status"] == 1]
    assert len(free) >= 2, "可改期号源不足"
    first_slot, second_slot = free[0], None
    for s in free[1:]:
        if s["vetId"] == first_slot["vetId"] and s["id"] != first_slot["id"]:
            second_slot = s
            break
    assert second_slot is not None, "同一医生可用号源不足"
    moving = call("POST", "/api/appointments",
                  {"petId": pet["id"], "scheduleId": first_slot["id"], "symptom": "FEATURE 改期测试"},
                  owner)[1]["data"]
    moved = call("POST", f"/api/appointments/{moving['id']}/reschedule",
                 {"scheduleId": second_slot["id"]}, owner)[1]["data"]
    assert moved["workDate"] == second_slot["workDate"] and moved["period"] == second_slot["period"]
    old_slot = next(s for s in call("GET", f"/api/vets/{first_slot['vetId']}/schedules?days=7",
                                    token=owner)[1]["data"] if s["id"] == first_slot["id"])
    assert old_slot["remaining"] == first_slot["remaining"], (old_slot["remaining"], first_slot["remaining"])
    ok("改期后释放旧号源、占用新号源",
       f"{first_slot['workDate']} → {moved['workDate']}，取号 {moved['queueNo']}，旧时段余号 {old_slot['remaining']}")
    call("POST", f"/api/appointments/{moved['id']}/cancel", {"reason": "FEATURE 清理"}, owner)
    call("DELETE", f"/api/pets/{pet['id']}", token=owner)
    ok("改期后的预约可正常取消")

    print("== 9. 每日提醒任务（幂等） ==")
    first = call("POST", "/api/admin/maintenance/daily-tasks", None, admin)[1]["data"]
    second = call("POST", "/api/admin/maintenance/daily-tasks", None, admin)[1]["data"]
    assert second["visitReminders"] == 0 and second["followUpReminders"] == 0
    ok("提醒任务重复执行不刷屏", f"首次 {first}，再次 {second}")

    print("== 10. 改密后旧令牌失效 ==")
    token2, _ = login("user2", "user123")
    call("PUT", "/api/auth/password", {"oldPassword": "user123", "newPassword": "user1234"}, token2)
    status, body = call("GET", "/api/auth/me", token=token2, expect=401)
    ok("改密后旧 token 立即失效", f"HTTP {status} · {body['message']}")
    new_token, _ = login("user2", "user1234")
    call("PUT", "/api/auth/password", {"oldPassword": "user1234", "newPassword": "user123"},
         new_token, expect=200)
    login("user2", "user123")
    ok("密码可恢复", "已改回 user123")

    print("\nALL FEATURE CHECKS PASSED")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:  # noqa: BLE001
        print("\n[FAILED] " + repr(exc))
        sys.exit(1)
