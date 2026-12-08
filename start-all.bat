@echo off
chcp 65001 >nul
title 个人生活管理系统 - 一键启动
echo ============================================
echo   个人生活管理系统 三服务一键启动
echo   后端 8080 / AI服务 8100 / 前端 5173
echo   关闭本窗口不会停止服务，服务在各自窗口中
echo ============================================
echo.

start "后端服务 8080" cmd /k "cd /d D:\ljw-biyesheji\backend && java -jar target/life-backend-0.1.0.jar"
start "AI服务 8100" cmd /k "cd /d D:\ljw-biyesheji\ai-service && .venv\Scripts\python -m uvicorn app.main:app --port 8100"
start "前端 5173" cmd /k "cd /d D:\ljw-biyesheji\frontend && npm run dev"

echo 三个服务已在独立窗口启动，等待就绪...
timeout /t 20 /nobreak >nul
start http://localhost:5173
echo 完成！浏览器已打开系统（首次使用请在登录页登录）。
