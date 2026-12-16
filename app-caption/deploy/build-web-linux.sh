#!/usr/bin/env bash
# Linux 前端构建：类型检查 + Vite 产物输出至 bin/web/linux/
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WEB="$ROOT/web-caption-vue"
OUT_DIR="$ROOT/bin/web/linux"
mkdir -p "$OUT_DIR"
cd "$WEB"
pnpm install --frozen-lockfile
node node_modules/vue-tsc/bin/vue-tsc.js --noEmit
node node_modules/vite/bin/vite.js build
cp -r dist/. "$OUT_DIR/"
echo "前端产物: $OUT_DIR"
