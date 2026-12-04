@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0backend"

echo ============================================
echo   PawCare 宠康 - 宠物医院管理系统
echo   访问地址: http://127.0.0.1:8081/
echo ============================================
echo.

where java >nul 2>nul
if errorlevel 1 (
  echo [ERROR] 没有找到 Java，请先安装 JDK 21 并配置 JAVA_HOME。
  pause
  exit /b 1
)

rem ---- 1) 服务已经在运行：直接打开页面，不重复启动 ----
powershell -NoProfile -Command "try { $r = Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:8081/api/departments' -TimeoutSec 2; if ($r.StatusCode -eq 200) { exit 0 } } catch { }; exit 1"
if not errorlevel 1 (
  echo [INFO] 服务已在运行，直接为你打开页面。
  start "" "http://127.0.0.1:8081/"
  ping -n 3 127.0.0.1 >nul
  exit /b 0
)

rem ---- 2) 端口被其他程序占用 ----
netstat -ano | findstr ":8081" | findstr "LISTENING" >nul 2>nul
if not errorlevel 1 (
  echo [ERROR] 端口 8081 已被其他程序占用，请先关闭它再双击启动。
  echo         查看占用进程: netstat -ano ^| findstr :8081
  pause
  exit /b 1
)

rem ---- 3) 首次运行：没有 jar 时先构建 ----
if not exist "target\pawcare.jar" (
  echo [1/2] 首次运行，正在构建后端...
  where mvn >nul 2>nul
  if not errorlevel 1 (
    call mvn -q -DskipTests package
  ) else (
    where python >nul 2>nul
    if errorlevel 1 (
      echo [ERROR] 既没有 Maven 也没有 Python，无法构建。请恢复 target\pawcare.jar 或安装 Maven。
      pause
      exit /b 1
    )
    python "%~dp0scripts\build.py"
  )
  if errorlevel 1 (
    echo [ERROR] 构建失败，请检查 JDK / Python 环境。
    pause
    exit /b 1
  )
)

echo [2/2] 正在启动服务（约 8 秒），就绪后会自动打开浏览器...
echo       关闭本窗口即停止服务。
echo.

rem 先等接口就绪再打开浏览器，避免浏览器抢先打开看到“无法访问此网站”
start "" /b powershell -NoProfile -Command "for ($i = 0; $i -lt 60; $i++) { try { $r = Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:8081/api/departments' -TimeoutSec 1; if ($r.StatusCode -eq 200) { Start-Process 'http://127.0.0.1:8081/'; break } } catch { }; Start-Sleep -Seconds 1 }"

java -jar target\pawcare.jar

echo.
echo 服务已停止。
pause
