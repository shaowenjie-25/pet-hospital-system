# 把零构建前端（frontend/）同步到 Spring Boot 静态资源目录。
# 前端没有 npm 依赖和打包步骤：index.html + app.css + js/*.js 直接由后端提供。
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$src = Join-Path $root "frontend"
$dst = Join-Path $root "backend\src\main\resources\static"

if (-not (Test-Path $src)) { throw "找不到前端目录：$src" }

if (Test-Path $dst) { Remove-Item "$dst\*" -Recurse -Force }
Copy-Item (Join-Path $src "index.html") $dst
Copy-Item (Join-Path $src "app.css") $dst
Copy-Item (Join-Path $src "js") $dst -Recurse

$count = (Get-ChildItem $dst -Recurse -File | Measure-Object).Count
Write-Host "前端已同步到 static/，共 $count 个文件" -ForegroundColor Green
