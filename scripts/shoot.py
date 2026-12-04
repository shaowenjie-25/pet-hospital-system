#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""用 Edge 无头浏览器 + CDP 截图，并输出页面控制台错误（Python 版，替代 shoot.mjs）。

依赖：Python 3.10+、websockets；本机已安装 Edge 即可，无需 Node / Playwright。

用法：
    python scripts\\shoot.py --path "#/u/home" --out docs/screenshots/02-owner-home.png --w 480 --h 1040 --login user:user123

参数：
    --path         路由 hash（如 "#/admin/dashboard"）
    --out          输出 png 路径
    --w / --h      视口宽高（默认 1440x980；主人端建议 480x1040）
    --login        先用「用户名:密码」登录，把 JWT 写入 localStorage 再截图
    --url          直接访问完整 URL（优先于 --path）
    --wait         页面加载后额外等待毫秒数（默认 1600）
    --scale        设备像素比（默认 1）
    --eval         截图前执行的 JS 表达式
    --script-file  截图前执行的 JS 文件
    --port         CDP 调试端口（默认 9333）
    --edge         Edge 可执行文件路径
"""
from __future__ import annotations

import argparse
import asyncio
import base64
import json
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request
from pathlib import Path

import websockets

EDGE_CANDIDATES = [
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
]

EXIT_OK = 0
EXIT_FAIL = 1


def http_json(url: str, method: str = "GET"):
    req = urllib.request.Request(url, method=method)
    with urllib.request.urlopen(req, timeout=10) as resp:
        return json.loads(resp.read().decode("utf-8"))


def find_edge(explicit: str | None) -> str:
    if explicit:
        return explicit
    for candidate in EDGE_CANDIDATES:
        if Path(candidate).exists():
            return candidate
    found = shutil.which("msedge") or shutil.which("chrome")
    if found:
        return found
    raise SystemExit("找不到 Edge，请用 --edge 指定 msedge.exe 路径")


class Cdp:
    def __init__(self, ws):
        self.ws = ws
        self.seq = 0
        self.pending: dict[int, asyncio.Future] = {}
        self.events: list[dict] = []
        self._reader = asyncio.create_task(self._read())

    async def _read(self):
        async for raw in self.ws:
            msg = json.loads(raw)
            if "id" in msg and msg["id"] in self.pending:
                fut = self.pending.pop(msg["id"])
                if not fut.done():
                    if msg.get("error"):
                        fut.set_exception(RuntimeError(msg["error"].get("message", "CDP error")))
                    else:
                        fut.set_result(msg.get("result", {}))
            elif "method" in msg:
                self.events.append(msg)

    async def send(self, method: str, params: dict | None = None):
        self.seq += 1
        msg_id = self.seq
        fut = asyncio.get_running_loop().create_future()
        self.pending[msg_id] = fut
        await self.ws.send(json.dumps({"id": msg_id, "method": method, "params": params or {}}))
        return await asyncio.wait_for(fut, timeout=30)

    async def wait_for(self, method: str, timeout: float = 12.0):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            for idx, event in enumerate(self.events):
                if event.get("method") == method:
                    return self.events.pop(idx)
            await asyncio.sleep(0.06)
        return None


def login_token(base: str, login: str) -> dict:
    username, _, password = login.partition(":")
    body = json.dumps({"username": username, "password": password}).encode("utf-8")
    req = urllib.request.Request(base + "/api/auth/login", data=body, method="POST")
    req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, timeout=15) as resp:
        payload = json.loads(resp.read().decode("utf-8"))
    if not payload.get("data"):
        raise SystemExit("登录失败：" + json.dumps(payload, ensure_ascii=False))
    return payload["data"]


async def screenshot(args) -> int:
    out = Path(args.out).resolve()
    out.parent.mkdir(parents=True, exist_ok=True)
    profile = Path(tempfile.gettempdir()) / f"pawcare-edge-{args.port}"
    shutil.rmtree(profile, ignore_errors=True)
    edge = find_edge(args.edge)

    child = subprocess.Popen(
        [
            edge, "--headless=new", "--disable-gpu", "--no-first-run", "--no-default-browser-check",
            "--disable-extensions", "--disable-background-networking", "--hide-scrollbars",
            f"--remote-debugging-port={args.port}", f"--user-data-dir={profile}", "about:blank",
        ],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
    )

    try:
        version = None
        for _ in range(60):
            await asyncio.sleep(0.25)
            try:
                version = http_json(f"http://127.0.0.1:{args.port}/json/version")
                break
            except (urllib.error.URLError, ConnectionError, OSError):
                continue
        if not version:
            raise RuntimeError(f"Edge 未启动（端口 {args.port}）")

        target = http_json(f"http://127.0.0.1:{args.port}/json/new?about:blank", "PUT")
        async with websockets.connect(target["webSocketDebuggerUrl"], max_size=80 * 1024 * 1024) as ws:
            cdp = Cdp(ws)
            await cdp.send("Page.enable")
            await cdp.send("Runtime.enable")
            await cdp.send("Log.enable")
            await cdp.send("Emulation.setDeviceMetricsOverride", {
                "width": args.w, "height": args.h, "deviceScaleFactor": args.scale, "mobile": args.w <= 520,
            })

            token = login_token(args.base, args.login) if args.login else None
            await cdp.send("Page.navigate", {"url": args.base + "/u/login"})
            await cdp.wait_for("Page.loadEventFired")
            await asyncio.sleep(0.7)

            if token:
                expr = (
                    "localStorage.setItem('pawcare.token', %s);"
                    "localStorage.setItem('pawcare.user', %s);"
                    % (json.dumps(token["token"]), json.dumps(json.dumps(token["user"], ensure_ascii=False)))
                )
                await cdp.send("Runtime.evaluate", {"expression": expr})
                url = args.url or (args.base + "/" + (args.path or "#/login"))
                await cdp.send("Page.navigate", {"url": url})
                await cdp.wait_for("Page.loadEventFired")
            elif args.url:
                await cdp.send("Page.navigate", {"url": args.url})
                await cdp.wait_for("Page.loadEventFired")

            await asyncio.sleep(args.wait / 1000)

            if args.script_file:
                expr = Path(args.script_file).read_text(encoding="utf-8")
                await cdp.send("Runtime.evaluate", {"expression": expr, "awaitPromise": True})
                await asyncio.sleep(0.6)

            if args.eval:
                res = await cdp.send("Runtime.evaluate", {"expression": args.eval, "returnByValue": True})
                print("EVAL " + json.dumps(res.get("result", {}).get("value"), ensure_ascii=False))

            state = await cdp.send("Runtime.evaluate", {
                "expression": """JSON.stringify({
                    title: document.title,
                    hash: location.hash,
                    appLength: document.getElementById('app')?.innerHTML.length || 0,
                    text: (document.body.innerText || '').slice(0, 160)
                })""",
                "returnByValue": True,
            })
            shot = await cdp.send("Page.captureScreenshot", {"format": "png", "captureBeyondViewport": False})
            out.write_bytes(base64.b64decode(shot["data"]))

            errors = []
            for event in cdp.events:
                method = event.get("method")
                params = event.get("params", {})
                if method == "Runtime.exceptionThrown":
                    detail = params.get("exceptionDetails", {})
                    errors.append("EXCEPTION: " + (detail.get("exception", {}).get("description") or detail.get("text", "")))
                elif method == "Log.entryAdded":
                    entry = params.get("entry", {})
                    errors.append(f"LOG {entry.get('level')}: {entry.get('text')} @ {entry.get('url', '')}")
                elif method == "Runtime.consoleAPICalled" and params.get("type") == "error":
                    errors.append("CONSOLE: " + " ".join(str(a.get("value") or a.get("description")) for a in params.get("args", [])))

            print("STATE " + json.dumps(state.get("result", {}).get("value"), ensure_ascii=False))
            print("ERRORS " + ("none" if not errors else "\n" + "\n".join(errors)))
            print(f"WROTE {out} ({out.stat().st_size} bytes)")
            return EXIT_OK
    finally:
        child.terminate()
        try:
            child.wait(timeout=5)
        except subprocess.TimeoutExpired:
            child.kill()
        shutil.rmtree(profile, ignore_errors=True)


def main() -> int:
    parser = argparse.ArgumentParser(description="Edge CDP 截图")
    parser.add_argument("--base", default="http://127.0.0.1:8081")
    parser.add_argument("--path", default="#/login")
    parser.add_argument("--out", default="shot.png")
    parser.add_argument("--w", type=int, default=1440)
    parser.add_argument("--h", type=int, default=980)
    parser.add_argument("--scale", type=float, default=1)
    parser.add_argument("--login", default="")
    parser.add_argument("--url", default="")
    parser.add_argument("--wait", type=int, default=1600)
    parser.add_argument("--eval", default="")
    parser.add_argument("--script-file", default="")
    parser.add_argument("--port", type=int, default=9333)
    parser.add_argument("--edge", default="")
    args = parser.parse_args()

    try:
        return asyncio.run(screenshot(args))
    except Exception as exc:  # noqa: BLE001
        print("SHOOT FAILED: " + repr(exc), file=sys.stderr)
        return EXIT_FAIL


if __name__ == "__main__":
    sys.exit(main())
