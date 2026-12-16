#!/usr/bin/env bash
# Linux 服务端构建：Maven 打包 JAR 输出至 bin/server/linux/
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="$ROOT/bin/server/linux"
mkdir -p "$OUT_DIR"
cd "$ROOT/java-caption-server"
mvn -q -DskipTests package
cp target/java-caption-server-0.1.0.jar "$OUT_DIR/"
echo "后端产物: $OUT_DIR/java-caption-server-0.1.0.jar"
