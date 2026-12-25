@echo off
chcp 65001 >nul 2>&1
title 构建 Caption Web - 内网 Windows 部署
setlocal

echo ==================================================
echo   构建 Caption 前端 Web 内网版本
echo ==================================================
echo.

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-web-win.ps1"
if %errorlevel% neq 0 (
    echo 构建失败。
    pause
    exit /b 1
)

echo 构建完成: %~dp0..\bin\caption-web\
pause
exit /b 0
