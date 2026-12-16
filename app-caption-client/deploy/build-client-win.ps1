# 完整本地构建：同步 core 产物 → ABI 重建 → 类型检查 → 单测 → electron-vite 构建 → 打包
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root

& (Join-Path $PSScriptRoot "sync-agent-core-win.ps1")
& (Join-Path $PSScriptRoot "rebuild-native-win.ps1")

pnpm install --frozen-lockfile
node node_modules/typescript/bin/tsc --noEmit -p tsconfig.node.json
if ($LASTEXITCODE -ne 0) { throw "主进程类型检查失败" }
node node_modules/vue-tsc/bin/vue-tsc.js --noEmit -p tsconfig.json
if ($LASTEXITCODE -ne 0) { throw "渲染层类型检查失败" }
node scripts/run-vitest.mjs
if ($LASTEXITCODE -ne 0) { throw "单测失败" }
node node_modules/electron-vite/bin/electron-vite.js build
if ($LASTEXITCODE -ne 0) { throw "electron-vite 构建失败" }
node node_modules/electron-builder/cli.js --win --dir
if ($LASTEXITCODE -ne 0) { throw "electron-builder 打包失败" }
Write-Output "客户端产物: $Root/bin/client/win"
