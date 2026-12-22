# E2B 一键部署入口：读取 e2b.env -> （可选）构建 jar -> 创建/复用沙箱 -> 上传 -> 部署 -> 验证
# 用法：在 deploy/e2b 目录下执行  .\deploy-e2b.ps1
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

# 1. 载入环境变量
if (-not (Test-Path "e2b.env")) {
  Write-Host "[错误] 缺少 e2b.env，请先： copy e2b.env.example e2b.env  并填入 E2B_API_KEY" -ForegroundColor Red
  exit 1
}
Get-Content "e2b.env" | ForEach-Object {
  if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
    $k = $matches[1]; $v = $matches[2].Trim()
    if ($v) { Set-Item -Path "env:$k" -Value $v }
  }
}
if (-not $env:E2B_API_KEY) { Write-Host "[错误] E2B_API_KEY 未填写" -ForegroundColor Red; exit 1 }

# 2. 定位 node / npm / e2b CLI
$nodeDir = Split-Path ((Get-Command node.exe -ErrorAction SilentlyContinue).Source)
if (-not $nodeDir) { Write-Host "[错误] 未找到 node，请安装 Node.js 或把便携版加入 PATH" -ForegroundColor Red; exit 1 }
$npm  = Join-Path $nodeDir "npm.cmd"
$e2b  = Join-Path $nodeDir "e2b.cmd"
Write-Host ("node: " + (& "$nodeDir\node.exe" --version))

# 3. 安装依赖（首次）
if (-not (Test-Path "node_modules\e2b")) {
  Write-Host "[依赖] npm install e2b ..."
  & $npm install e2b @e2b/cli --no-fund --no-audit
}

# 4. 确保有 jar
$jar = Resolve-Path "..\..\backend\target\pawcare.jar" -ErrorAction SilentlyContinue
if (-not $jar) {
  Write-Host "[构建] 未发现 pawcare.jar，尝试用 Maven 打包 ..."
  Push-Location "..\..\backend"
  try { & mvn -q -DskipTests package } finally { Pop-Location }
  $jar = Resolve-Path "..\..\backend\target\pawcare.jar"
}
Write-Host ("jar: " + $jar)

# 5. 没有沙箱 ID 就新建一个（超时暂停 + 自动唤醒）
if (-not $env:SANDBOX_ID) {
  Write-Host "[创建] 新沙箱 base 模板 ..."
  # create 会尝试连终端，无 TTY 时会报错但沙箱已建好；随后用 list 取最新 ID
  & $e2b sandbox create base --timeout 3600 --lifecycle.ontimeout pause --lifecycle.autoresume 2>&1 | Out-Null
  Start-Sleep -Seconds 3
  $line = (& $e2b sandbox list 2>$null | Select-String -Pattern '^[a-z0-9]{20}' | Select-Object -First 1)
  if (-not $line) { Write-Host "[错误] 无法获取新沙箱 ID" -ForegroundColor Red; exit 1 }
  $id = ($line.Line -split '\s+')[0]
  $env:SANDBOX_ID = $id
  # 回填到 e2b.env，下次复用
  (Get-Content "e2b.env") -replace '^SANDBOX_ID=.*', "SANDBOX_ID=$id" | Set-Content "e2b.env"
  Write-Host "[创建] 沙箱 ID = $id"
} else {
  Write-Host ("[复用] 沙箱 ID = " + $env:SANDBOX_ID)
}

# 6. 上传 -> 部署 -> 验证
Write-Host "`n===== 上传 jar ====="
& "$nodeDir\node.exe" upload.js $env:SANDBOX_ID
Write-Host "`n===== 部署服务 ====="
& "$nodeDir\node.exe" provision.js $env:SANDBOX_ID
Write-Host "`n===== 状态检查 ====="
& "$nodeDir\node.exe" verify.js $env:SANDBOX_ID

Write-Host ("`n公网地址： https://80-" + $env:SANDBOX_ID + ".e2b.app") -ForegroundColor Green
