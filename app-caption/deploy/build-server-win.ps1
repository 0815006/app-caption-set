# Windows 后端构建：Maven 打包 JAR 输出至 bin/server/win/
# 用法：powershell -File deploy/build-server-win.ps1
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Server = Join-Path $Root "java-caption-server"
$OutDir = Join-Path $Root "bin/server/win"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Push-Location $Server
try {
    mvn -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw "Maven 打包失败" }
    Copy-Item -Force (Join-Path $Server "target/java-caption-server-0.1.0.jar") $OutDir
} finally {
    Pop-Location
}
Write-Output "后端产物: $OutDir/java-caption-server-0.1.0.jar"
