#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""零构建前端的本地开发服务器（Python 标准库，无需 Node）。

作用：直接以 frontend/ 目录为站点根目录提供页面，并把 /api/* 反向代理到
后端 8081 端口。这样改前端 JS/CSS 后刷新浏览器即可，不用重新打包 jar。

用法：
    python scripts\\dev-server.py            # http://127.0.0.1:8090/u/login
    python scripts\\dev-server.py --port 8090 --backend http://127.0.0.1:8081

注意：不代理 WebSocket（/ws），本地联调实时消息时请直接访问 8081。
"""
from __future__ import annotations

import argparse
import http.client
import mimetypes
import posixpath
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parent.parent
FRONTEND = ROOT / "frontend"

BACKEND_HOST = "127.0.0.1"
BACKEND_PORT = 8081


class Handler(BaseHTTPRequestHandler):
    server_version = "PawCareDev/1.0"

    def do_GET(self):
        self.handle_any("GET")

    def do_POST(self):
        self.handle_any("POST")

    def do_PUT(self):
        self.handle_any("PUT")

    def do_DELETE(self):
        self.handle_any("DELETE")

    def do_OPTIONS(self):
        self.handle_any("OPTIONS")

    def handle_any(self, method: str):
        parsed = urlsplit(self.path)
        if parsed.path == "/ws":
            self.send_error(501, "dev-server 不支持 WebSocket，请直接访问后端 8081")
            return
        if parsed.path.startswith("/api/"):
            self.proxy(method)
            return
        if method != "GET":
            self.send_error(405)
            return
        self.serve_static(parsed.path)

    def serve_static(self, path: str):
        rel = posixpath.normpath(path.lstrip("/")) or "index.html"
        target = (FRONTEND / rel).resolve()
        if not str(target).startswith(str(FRONTEND.resolve())) or not target.is_file():
            target = FRONTEND / "index.html"  # SPA：其余路径都回落到 index.html
        data = target.read_bytes()
        ctype = mimetypes.guess_type(str(target))[0] or "application/octet-stream"
        if target.suffix == ".js":
            ctype = "text/javascript; charset=utf-8"
        elif target.suffix == ".css":
            ctype = "text/css; charset=utf-8"
        elif target.suffix == ".html":
            ctype = "text/html; charset=utf-8"
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(data)

    def proxy(self, method: str):
        body = None
        length = int(self.headers.get("Content-Length") or 0)
        if length:
            body = self.rfile.read(length)
        conn = http.client.HTTPConnection(BACKEND_HOST, BACKEND_PORT, timeout=30)
        headers = {k: v for k, v in self.headers.items() if k.lower() not in ("host", "connection")}
        try:
            conn.request(method, self.path, body=body, headers=headers)
            resp = conn.getresponse()
            payload = resp.read()
            self.send_response(resp.status)
            for key, value in resp.getheaders():
                if key.lower() in ("transfer-encoding", "connection", "content-length"):
                    continue
                self.send_header(key, value)
            self.send_header("Content-Length", str(len(payload)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(payload)
        except OSError as exc:
            message = f'{{"code":50000,"message":"无法连接后端 8081：{exc}"}}'.encode("utf-8")
            self.send_response(502)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(message)))
            self.end_headers()
            self.wfile.write(message)
        finally:
            conn.close()

    def log_message(self, fmt, *args):
        sys.stderr.write("[dev] %s - %s\n" % (self.address_string(), fmt % args))


def main() -> int:
    parser = argparse.ArgumentParser(description="PawCare 前端开发服务器")
    parser.add_argument("--port", type=int, default=8090)
    parser.add_argument("--backend", default="http://127.0.0.1:8081")
    args = parser.parse_args()

    global BACKEND_HOST, BACKEND_PORT
    backend = urlsplit(args.backend)
    BACKEND_HOST = backend.hostname or "127.0.0.1"
    BACKEND_PORT = backend.port or 8081

    if not FRONTEND.exists():
        print(f"找不到前端目录 {FRONTEND}", file=sys.stderr)
        return 1
    httpd = ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    print(f"PawCare 前端开发服务器：http://127.0.0.1:{args.port}/u/login")
    print(f"API 代理：{args.backend}")
    try:
        httpd.serve_forever()
    except KeyboardInterrupt:
        print("\n已停止")
    return 0


if __name__ == "__main__":
    sys.exit(main())
