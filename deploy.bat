@echo off
chcp 65001 >nul
title 个人生活管理系统 - 一键构建部署
cd /d %~dp0

echo ============================================
echo   个人生活管理系统 · 一键构建部署
echo   前端构建 → 拷贝进后端 → 打包 jar
echo ============================================
echo.

echo [1/3] 构建前端 (npm run build)...
cd /d %~dp0frontend
call npm run build
if errorlevel 1 (echo 前端构建失败！ & pause & exit /b 1)

echo.
echo [2/3] 拷贝前端产物到后端静态资源...
if exist "%~dp0backend\src\main\resources\static" rmdir /s /q "%~dp0backend\src\main\resources\static"
mkdir "%~dp0backend\src\main\resources\static"
xcopy "%~dp0frontend\dist\*" "%~dp0backend\src\main\resources\static\" /E /Y >nul

echo.
echo [3/3] 打包后端 jar (mvn package)...
cd /d %~dp0backend
call mvn package -DskipTests -q
if errorlevel 1 (echo 打包失败！请确认后端服务已停止。 & pause & exit /b 1)

echo.
echo ============================================
echo   构建完成！运行 start.bat 启动系统
echo ============================================
pause
