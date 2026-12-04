# PawCare 启动脚本（PowerShell）
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location (Join-Path $root "backend")

if (-not (Test-Path "target\pawcare.jar")) {
    Write-Host "首次运行，正在构建后端..." -ForegroundColor Cyan
    if (Get-Command mvn -ErrorAction SilentlyContinue) {
        mvn -q -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw "Maven 构建失败" }
    } elseif (Get-Command python -ErrorAction SilentlyContinue) {
        python (Join-Path $root "scripts\build.py")
        if ($LASTEXITCODE -ne 0) { throw "离线构建失败" }
    } else {
        throw "找不到 pawcare.jar，也没有 Maven 或 Python。请安装 JDK 21 + Python 3，或从交付包恢复 target\pawcare.jar"
    }
}

Write-Host "PawCare 已启动：http://127.0.0.1:8081/u/login" -ForegroundColor Green
Write-Host "如需查看 H2 数据库控制台，请改用：java -jar target\pawcare.jar --spring.profiles.active=dev" -ForegroundColor DarkGray
Start-Process "http://127.0.0.1:8081/u/login"
java -jar target\pawcare.jar
