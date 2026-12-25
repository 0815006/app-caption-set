@echo off
chcp 65001 >nul 2>&1
title 构建 Caption Server - 内网 Windows 部署
setlocal

echo ==================================================
echo   构建 Caption 后端 Server 内网版本
echo ==================================================
echo.
echo 请先在当前终端设置 CAPTION_DB_URL、数据库账号密码、AUTH_TOKEN_SECRET、
echo AGENT_CORE_INTERNAL_TOKEN、CAPTION_SECRET_KEY 等环境变量。
echo 产物目录: bin\caption-server\
echo.

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-server-win.ps1"
if %errorlevel% neq 0 (
    echo 构建失败。
    pause
    exit /b 1
)

echo 构建完成: %~dp0..\bin\caption-server\
pause
exit /b 0
