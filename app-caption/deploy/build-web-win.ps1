# Windows 前端构建：类型检查 + Vite 产物输出至 bin/web/win/
# 用法：powershell -File deploy/build-web-win.ps1
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Web = Join-Path $Root "web-caption-vue"
$OutDir = Join-Path $Root "bin/web/win"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Push-Location $Web
try {
    pnpm install --frozen-lockfile
    # 直连 node 入口：规避 pnpm verify-deps 对 IGNORED_BUILDS 警告的误阻断
    node node_modules/vue-tsc/bin/vue-tsc.js --noEmit
    if ($LASTEXITCODE -ne 0) { throw "类型检查失败" }
    node node_modules/vite/bin/vite.js build
    if ($LASTEXITCODE -ne 0) { throw "Vite 构建失败" }
    Copy-Item -Recurse -Force (Join-Path $Web "dist/*") $OutDir
} finally {
    Pop-Location
}
Write-Output "前端产物: $OutDir"
