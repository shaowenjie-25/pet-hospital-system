#!/bin/bash
# 沙箱内服务恢复脚本：Java 或 Nginx 任一没在跑就拉起。
cd /home/user/pawcare
pgrep -f app.jar >/dev/null || (setsid nohup ./jre21/bin/java -Xms128m -Xmx320m -jar app.jar --app.cors.allowed-origins='*' > app.log 2>&1 &)
pgrep -x nginx >/dev/null || sudo nginx
