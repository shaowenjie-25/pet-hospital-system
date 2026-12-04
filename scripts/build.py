#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""PawCare 离线构建脚本（不依赖 Maven / 网络）。

本项目交付包里已经带了一个可运行的 `backend/target/pawcare.jar`。
本脚本从该 jar 中解出 Spring Boot 依赖，再用 JDK 自带的 javac 编译源码，
最后把新的 class 文件与前端资源写回一个可执行的 fat jar。

用法（在项目根目录执行）：

    python scripts\\build.py             # 同步前端 + 编译 + 重新打包 jar
    python scripts\\build.py --classes   # 只编译到 backend/target/classes（开发用，配合 run-dev）
    python scripts\\build.py --no-front  # 跳过前端同步（只改后端时更快）
    python scripts\\build.py --clean     # 先清掉编译缓存

产物：
    backend/target/classes/          编译后的类与资源（可直接用 java -cp 启动）
    backend/target/pawcare.jar       可执行 fat jar（java -jar 启动）
"""

from __future__ import annotations

import argparse
import os
import shutil
import subprocess
import sys
import time
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BACKEND = ROOT / "backend"
SRC = BACKEND / "src" / "main" / "java"
RES = BACKEND / "src" / "main" / "resources"
STATIC = RES / "static"
FRONTEND = ROOT / "frontend"
TARGET = BACKEND / "target"
JAR = TARGET / "pawcare.jar"
CLASSES = TARGET / "classes"
LIB = TARGET / "build" / "lib"
LIB_STAMP = LIB / ".extracted"

JAVA_HOME_HINT = "请安装 JDK 21，并确保 java / javac 在 PATH 中。"


def log(msg: str) -> None:
    print(f"[build] {msg}", flush=True)


def fail(msg: str) -> "NoReturn":  # type: ignore[name-defined]
    print(f"[build] 失败：{msg}", file=sys.stderr)
    sys.exit(1)


def find_tool(name: str) -> str:
    """优先用 PATH 上的工具，其次用 JAVA_HOME/bin。"""
    found = shutil.which(name)
    if found:
        return found
    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        candidate = Path(java_home) / "bin" / (name + (".exe" if os.name == "nt" else ""))
        if candidate.exists():
            return str(candidate)
    fail(f"找不到 {name}。{JAVA_HOME_HINT}")
    return ""  # pragma: no cover


def sync_frontend() -> None:
    if not FRONTEND.exists():
        fail(f"找不到前端目录 {FRONTEND}")
    if STATIC.exists():
        shutil.rmtree(STATIC)
    STATIC.mkdir(parents=True)
    shutil.copy2(FRONTEND / "index.html", STATIC / "index.html")
    shutil.copy2(FRONTEND / "app.css", STATIC / "app.css")
    shutil.copytree(FRONTEND / "js", STATIC / "js")
    count = sum(1 for _ in STATIC.rglob("*") if _.is_file())
    log(f"前端已同步到 static/（{count} 个文件）")


def ensure_libs() -> None:
    """从已存在的 fat jar 中解出依赖 jar，作为 javac 的 classpath。"""
    if LIB_STAMP.exists() and any(LIB.glob("*.jar")):
        return
    if not JAR.exists():
        fail(f"找不到依赖来源 {JAR}；请先放回原始 pawcare.jar，或在有 Maven 的环境执行 mvn package")
    log("首次构建：从 pawcare.jar 解出依赖库 ...")
    LIB.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(JAR) as zf:
        libs = [n for n in zf.namelist() if n.startswith("BOOT-INF/lib/") and n.endswith(".jar")]
        if not libs:
            fail("pawcare.jar 中没有 BOOT-INF/lib，无法离线构建")
        for name in libs:
            target = LIB / Path(name).name
            with zf.open(name) as src, open(target, "wb") as dst:
                shutil.copyfileobj(src, dst, 1024 * 1024)
    LIB_STAMP.write_text(f"{len(libs)} jars @ {time.strftime('%F %T')}\n", encoding="utf-8")
    log(f"依赖库已就绪（{len(libs)} 个 jar）")


def java_sources() -> list[Path]:
    files = sorted(SRC.rglob("*.java"))
    if not files:
        fail(f"{SRC} 下没有 Java 源码")
    return files


def compile_classes() -> None:
    javac = find_tool("javac")
    sources = java_sources()
    if CLASSES.exists():
        shutil.rmtree(CLASSES)
    CLASSES.mkdir(parents=True)
    cp = os.pathsep.join(str(p) for p in LIB.glob("*.jar"))
    argfile = TARGET / "build" / "sources.txt"
    argfile.parent.mkdir(parents=True, exist_ok=True)
    # javac 的 @argfile 避免 Windows 命令行过长（路径含中文，统一 UTF-8）
    argfile.write_text("\n".join(str(p) for p in sources), encoding="utf-8")
    cmd = [
        javac,
        "-encoding", "UTF-8",
        "-parameters",          # Spring MVC 需要保留参数名
        "-proc:none",
        "-nowarn",
        "-d", str(CLASSES),
        "-cp", cp,
        f"@{argfile}",
    ]
    log(f"编译 {len(sources)} 个 Java 文件 ...")
    started = time.time()
    proc = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if proc.returncode != 0:
        print(proc.stdout)
        print(proc.stderr, file=sys.stderr)
        fail("javac 编译失败")
    if proc.stderr.strip():
        print(proc.stderr)
    log(f"编译完成，用时 {time.time() - started:.1f}s")


def copy_resources() -> None:
    """把 application*.yml 与 static/ 复制进 classes，保证 java -cp 启动也能工作。"""
    for item in RES.iterdir():
        dest = CLASSES / item.name
        if item.is_dir():
            if dest.exists():
                shutil.rmtree(dest)
            shutil.copytree(item, dest)
        else:
            shutil.copy2(item, dest)
    log("资源文件已复制到 classes/")


def write_entry(zf: zipfile.ZipFile, info: zipfile.ZipInfo, data: bytes) -> None:
    zf.writestr(info, data)


def package_jar() -> None:
    if not CLASSES.exists():
        fail("还没有编译产物，请先执行 python scripts\\build.py")
    if not JAR.exists():
        fail("找不到原始 pawcare.jar，无法打包")
    log("重新打包可执行 jar ...")
    started = time.time()
    tmp = TARGET / "pawcare.jar.new"
    new_class_entries: list[tuple[str, bytes]] = []

    # Spring Boot 的 LaunchedClassLoader 依赖 "BOOT-INF/classes/" 这个目录条目定位类根目录，
    # 因此目录条目必须一并写入，且目录条目用 STORED。
    dirs = {""}
    for path in CLASSES.rglob("*"):
        if path.is_dir():
            dirs.add(path.relative_to(CLASSES).as_posix())
    for rel in sorted(dirs):
        arc = "BOOT-INF/classes/" + (rel + "/" if rel else "")
        zi = zipfile.ZipInfo(arc, date_time=time.localtime()[:6])
        zi.compress_type = zipfile.ZIP_STORED
        zi.external_attr = (0o40755 << 16) | 0x10
        new_class_entries.append((arc, b""))

    for path in sorted(CLASSES.rglob("*")):
        if path.is_file():
            arc = "BOOT-INF/classes/" + path.relative_to(CLASSES).as_posix()
            new_class_entries.append((arc, path.read_bytes()))

    with zipfile.ZipFile(JAR) as src, zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as dst:
        classes_started = False
        for info in src.infolist():
            name = info.filename
            if name.startswith("BOOT-INF/classes/"):
                if not classes_started:
                    classes_started = True
                    for arc, data in new_class_entries:
                        zi = zipfile.ZipInfo(arc, date_time=time.localtime()[:6])
                        zi.compress_type = zipfile.ZIP_DEFLATED if data else zipfile.ZIP_STORED
                        if not data:
                            zi.external_attr = (0o40755 << 16) | 0x10
                        write_entry(dst, zi, data)
                continue
            data = src.read(name)
            # 保留原压缩方式：依赖 jar 在 Spring Boot fat jar 中通常是不压缩存储的
            write_entry(dst, info, data)
        if not classes_started:
            for arc, data in new_class_entries:
                zi = zipfile.ZipInfo(arc, date_time=time.localtime()[:6])
                zi.compress_type = zipfile.ZIP_DEFLATED if data else zipfile.ZIP_STORED
                write_entry(dst, zi, data)

    backup = TARGET / "pawcare.jar.bak"
    if JAR.exists() and not backup.exists():
        shutil.copy2(JAR, backup)
    tmp.replace(JAR)
    size = JAR.stat().st_size / 1024 / 1024
    log(f"打包完成：{JAR}（{size:.1f} MB，用时 {time.time() - started:.1f}s，原始包备份 pawcare.jar.bak）")


def main() -> None:
    parser = argparse.ArgumentParser(description="PawCare 离线构建")
    parser.add_argument("--classes", action="store_true", help="只编译到 target/classes，不打包 jar")
    parser.add_argument("--no-front", action="store_true", help="跳过前端同步")
    parser.add_argument("--clean", action="store_true", help="清理编译缓存后重建")
    args = parser.parse_args()

    if args.clean:
        if CLASSES.exists():
            shutil.rmtree(CLASSES)
        log("已清理 target/classes")

    if not args.no_front:
        sync_frontend()
    ensure_libs()
    compile_classes()
    copy_resources()
    if args.classes:
        log(f"仅编译完成：{CLASSES}")
        return
    package_jar()


if __name__ == "__main__":
    main()
