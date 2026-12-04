#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""WebSocket 实时通知测试（Python 版，仅依赖标准库 + websockets）。

场景：医生端建立 WebSocket 连接 → 主人创建预约 → 医生端应在 3 秒内收到
`{type:"MESSAGE", message:{...}}` 帧。离线消息会落库，这里只验证在线推送。

用法：
    python scripts\\test_ws.py
"""
import asyncio
import json
import sys
import urllib.error
import urllib.request
from datetime import date

import websockets

BASE = "http://127.0.0.1:8081"
WS = "ws://127.0.0.1:8081/ws"


def call(method, path, body=None, token=None, expect=200):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        payload = json.loads(e.read().decode("utf-8"))
        raise AssertionError(f"{method} {path} -> HTTP {e.code}: {payload}") from None


def login(username, password):
    return call("POST", "/api/auth/login", {"username": username, "password": password})["data"]


async def wait_for_message(ws, appt_id, timeout=3.0):
    """在超时时间内等待 bizId 匹配的 MESSAGE 帧，返回匹配消息。"""
    loop = asyncio.get_running_loop()
    deadline = loop.time() + timeout
    while True:
        remaining = deadline - loop.time()
        if remaining <= 0:
            return None
        try:
            raw = await asyncio.wait_for(ws.recv(), timeout=remaining)
        except asyncio.TimeoutError:
            return None
        try:
            payload = json.loads(raw)
        except json.JSONDecodeError:
            continue
        if payload.get("type") == "MESSAGE" and (payload.get("message") or {}).get("bizId") == appt_id:
            return payload["message"]


async def main():
    vet = login("vet1", "vet123")
    owner = login("user", "user123")

    async with websockets.connect(f"{WS}?token={vet['token']}", open_timeout=5) as ws:
        # 连接建立后先消费历史心跳/欢迎帧，避免干扰匹配
        await asyncio.sleep(0.3)

        pets = call("GET", "/api/pets", token=owner["token"])["data"]
        appts = call("GET", "/api/appointments", token=owner["token"])["data"]
        # 该宠物已经占用的 (日期, 时段)，选号时避开，保证脚本可以反复执行。
        busy = {(a["workDate"], a["period"]) for a in appts
                if a["status"] in ("BOOKED", "CHECKED_IN", "IN_CONSULT")}
        vets = call("GET", "/api/vets?deptId=1", token=owner["token"])["data"]
        slots = call("GET", f"/api/vets/{vets[0]['id']}/schedules?days=7", token=owner["token"])["data"]
        today = date.today().isoformat()
        usable = [s for s in slots
                  if s["remaining"] > 0 and s["status"] == 1
                  and s["workDate"] > today and (s["workDate"], s["period"]) not in busy]
        usable.sort(key=lambda s: (s["workDate"], s["period"]))
        if not usable:
            raise AssertionError("没有可用于 WebSocket 测试的空闲号源，请补充未来几天的排班")
        slot = usable[0]

        appt = call("POST", "/api/appointments", {
            "petId": pets[0]["id"],
            "scheduleId": slot["id"],
            "symptom": "WS 测试：预约后医生端应实时收到提醒",
        }, token=owner["token"])["data"]
        print(f"  创建预约 {appt['apptNo']} · {appt['workDate']} {appt['period']}")

        message = await wait_for_message(ws, appt["id"], timeout=3.0)
        if message is None:
            raise AssertionError("3 秒内未收到 WebSocket 推送消息")

        print(f"  [PASS] 医生端实时收到推送 — {message['title']}：{message['content'][:60]}")
        # 清理测试预约并释放号源，避免下次运行命中“重复预约”。
        call("POST", f"/api/appointments/{appt['id']}/cancel", {"reason": "WS 测试清理"},
             token=owner["token"])
        print("\nALL WS CHECKS PASSED")


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except Exception as exc:  # noqa: BLE001 - 测试脚本直接输出失败原因
        print(f"\n[FAILED] {exc!r}")
        sys.exit(1)
