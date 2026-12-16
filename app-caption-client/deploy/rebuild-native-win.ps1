# 对齐 better-sqlite3 与当前 Electron ABI
# 用法：powershell -File deploy/rebuild-native-win.ps1
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root
node node_modules/@electron/rebuild/lib/cli.js -f -w better-sqlite3
if ($LASTEXITCODE -ne 0) { throw "electron-rebuild 失败" }
Write-Output "better-sqlite3 ABI 对齐完成"
