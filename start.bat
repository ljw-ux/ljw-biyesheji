@echo off
chcp 65001 >nul
title 个人生活管理系统 - 一键启动
cd /d %~dp0

echo ============================================
echo   个人生活管理系统 · 答辩演示一键启动
echo   主后端(含前端页面): http://localhost:8080
echo   AI 智能服务:        http://localhost:8100
echo ============================================
echo.

echo [1/2] 启动 AI 智能服务 (端口 8100)...
start "ai-service" cmd /k "cd /d %~dp0ai-service && .venv\Scripts\python -m uvicorn app.main:app --port 8100"

echo [2/2] 启动主后端 (端口 8080, 含前端页面)...
start "life-backend" cmd /k "cd /d %~dp0backend && java -jar target/life-backend-0.1.0.jar"

echo.
echo 等待服务就绪 (约 10 秒)...
timeout /t 10 /nobreak >nul

echo 打开浏览器...
start http://localhost:8080

echo.
echo 启动完成！两个服务窗口可以最小化，关闭窗口即停止服务。
pause
