@echo off
chcp 65001 >nul
setlocal

set "ZIP_NAME=caption-source.zip"

echo ==================================================
echo   正在打包源码项目
echo   排除: target、node_modules、dist、bin、本地敏感配置
echo ==================================================

if exist "%ZIP_NAME%" del "%ZIP_NAME%"

tar -acvf "%ZIP_NAME%" ^
    --exclude="*/target" ^
    --exclude="*/node_modules" ^
    --exclude="*/dist" ^
    --exclude="*/bin" ^
    --exclude="*/.env" ^
    --exclude="*/.env.*" ^
    --exclude="*/application-dev.yml" ^
    --exclude="*/application-local.yml" ^
    java-caption-server web-caption-vue

if %errorlevel% equ 0 (
    echo 打包成功: %ZIP_NAME%
) else (
    echo 打包失败，请检查 tar 命令或文件占用。
)
pause
