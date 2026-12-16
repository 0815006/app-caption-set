# 同步 app-agent-core PyInstaller --onedir 产物到 resources/agent-core/（产物不入库）
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Source = Join-Path (Split-Path -Parent $Root) "app-agent-core/bin/core/win/app-agent-core"
$Target = Join-Path $Root "resources/agent-core"
if (-not (Test-Path (Join-Path $Source "app-agent-core.exe"))) {
    throw "未找到 core 产物，请先运行 app-agent-core/deploy/build-core-win.ps1"
}
New-Item -ItemType Directory -Force -Path $Target | Out-Null
Copy-Item -Recurse -Force (Join-Path $Source "/*") $Target
Write-Output "agent-core 产物已同步: $Target"
