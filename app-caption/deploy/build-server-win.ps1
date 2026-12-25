# Windows 内网后端构建：生成与 app-apex 同队形的 bin/caption-server 交付目录
# 用法：先注入部署环境变量，再执行 powershell -File deploy/build-server-win.ps1
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$Server = Join-Path $Root "java-caption-server"
$OutDir = Join-Path $Root "bin/caption-server"
$WinSwSource = Join-Path $Root "deploy/WinSW-x64.exe"
$DeployDir = if ($env:CAPTION_DEPLOY_DIR) { $env:CAPTION_DEPLOY_DIR } else { "D:\app\caption-server" }
$ServerPort = if ($env:SERVER_PORT) { $env:SERVER_PORT } else { "8098" }
$FileRoot = if ($env:CAPTION_FILE_ROOT) { $env:CAPTION_FILE_ROOT } else { "D:\data\caption" }
$AgentCoreBaseUrl = if ($env:AGENT_CORE_BASE_URL) { $env:AGENT_CORE_BASE_URL } else { "http://127.0.0.1:8100" }

$RequiredEnv = @(
    "CAPTION_DB_URL",
    "CAPTION_DB_USERNAME",
    "CAPTION_DB_PASSWORD",
    "AUTH_TOKEN_SECRET",
    "AGENT_CORE_INTERNAL_TOKEN",
    "CAPTION_SECRET_KEY"
)
$MissingEnv = @($RequiredEnv | Where-Object {
    [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($_))
})
if ($MissingEnv.Count -gt 0) {
    throw "缺少部署环境变量: $($MissingEnv -join ', ')。脚本不会把明文凭据写入源码。"
}
if (-not (Test-Path -LiteralPath $WinSwSource)) {
    throw "未找到 WinSW: $WinSwSource"
}

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Push-Location $Server
try {
    mvn -q clean package '-DskipTests'
    if ($LASTEXITCODE -ne 0) { throw "Maven 打包失败" }
    Copy-Item -Force (Join-Path $Server "target/java-caption-server-0.1.0.jar") (Join-Path $OutDir "caption-server.jar")
} finally {
    Pop-Location
}

Copy-Item -Force $WinSwSource (Join-Path $OutDir "CaptionServer.exe")

function ConvertTo-XmlText([string] $Value) {
    return [System.Security.SecurityElement]::Escape($Value)
}

$ServiceEnv = [ordered]@{
    SERVER_PORT = $ServerPort
    CAPTION_FILE_ROOT = $FileRoot
    AGENT_CORE_BASE_URL = $AgentCoreBaseUrl
    CAPTION_DB_URL = $env:CAPTION_DB_URL
    CAPTION_DB_USERNAME = $env:CAPTION_DB_USERNAME
    CAPTION_DB_PASSWORD = $env:CAPTION_DB_PASSWORD
    AUTH_TOKEN_SECRET = $env:AUTH_TOKEN_SECRET
    AGENT_CORE_INTERNAL_TOKEN = $env:AGENT_CORE_INTERNAL_TOKEN
    CAPTION_SECRET_KEY = $env:CAPTION_SECRET_KEY
}
$EnvXml = ($ServiceEnv.GetEnumerator() | ForEach-Object {
    "  <env name=`"$($_.Key)`" value=`"$(ConvertTo-XmlText ([string]$_.Value))`"/>"
}) -join "`n"
$WorkingDirectoryXml = ConvertTo-XmlText $DeployDir
$ServiceXml = @"
<service>
  <id>caption-server</id>
  <name>AI容量指挥官后端服务</name>
  <description>AI容量指挥官 Spring Boot 后端服务（Java 21 + 虚拟线程）</description>
  <executable>java</executable>
  <arguments>-Xms256m -Xmx512m -jar caption-server.jar</arguments>
  <workingdirectory>$WorkingDirectoryXml</workingdirectory>
$EnvXml
  <log mode="roll-by-size">
    <sizeThreshold>10240</sizeThreshold>
    <keepFiles>8</keepFiles>
  </log>
</service>
"@
[System.IO.File]::WriteAllText(
    (Join-Path $OutDir "CaptionServer.xml"),
    $ServiceXml,
    [System.Text.UTF8Encoding]::new($false)
)

$StartBat = @"
@echo off
chcp 65001 >nul 2>&1
cd /d "$DeployDir"
if not exist CaptionServer.exe (
    echo 未在 $DeployDir 找到 CaptionServer.exe，请先复制整个交付目录。
    pause
    exit /b 1
)
net session >nul 2>&1
if %errorlevel% neq 0 (
    echo 请以管理员身份运行此脚本。
    pause
    exit /b 1
)
CaptionServer.exe install
CaptionServer.exe start
CaptionServer.exe status
echo 后端健康检查: http://127.0.0.1:$ServerPort/api/health
pause
"@
$StartBat = $StartBat -replace "`r?`n", "`r`n"
[System.IO.File]::WriteAllText(
    (Join-Path $OutDir "startServer.bat"),
    $StartBat,
    [System.Text.UTF8Encoding]::new($false)
)

$StopBat = @"
@echo off
chcp 65001 >nul 2>&1
cd /d "$DeployDir"
if not exist CaptionServer.exe (
    echo 未在 $DeployDir 找到 CaptionServer.exe。
    pause
    exit /b 1
)
net session >nul 2>&1
if %errorlevel% neq 0 (
    echo 请以管理员身份运行此脚本。
    pause
    exit /b 1
)
CaptionServer.exe stop
CaptionServer.exe uninstall
pause
"@
$StopBat = $StopBat -replace "`r?`n", "`r`n"
[System.IO.File]::WriteAllText(
    (Join-Path $OutDir "stopServer.bat"),
    $StopBat,
    [System.Text.UTF8Encoding]::new($false)
)

Write-Output "后端产物: $OutDir"
Write-Output "交付文件: caption-server.jar, CaptionServer.exe, CaptionServer.xml, startServer.bat, stopServer.bat"
