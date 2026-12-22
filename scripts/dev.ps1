# Avvia backend (Spring Boot, :8080) e frontend (Next.js, :3000) in due finestre PowerShell.
#   powershell -ExecutionPolicy Bypass -File scripts\dev.ps1
# Requisiti: JDK 21, Node.js 20+. I modelli ONNX sono già in ml\models (Python serve solo per riaddestrarli).

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Java", "C:\Program Files\Microsoft" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '^jdk-?21' } | Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw "JDK 21 non trovato: installalo con 'winget install EclipseAdoptium.Temurin.21.JDK' o imposta JAVA_HOME." }
    $env:JAVA_HOME = $jdk.FullName
}
Write-Host "JAVA_HOME = $env:JAVA_HOME"

if (-not (Test-Path "$root\frontend\node_modules")) {
    Write-Host "Installo le dipendenze del frontend..."
    Push-Location "$root\frontend"; npm install; Pop-Location
}

Start-Process powershell -ArgumentList "-NoExit", "-Command", "`$env:JAVA_HOME='$env:JAVA_HOME'; Set-Location '$root\backend'; .\mvnw.cmd spring-boot:run" -WindowStyle Normal
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\frontend'; npm run dev" -WindowStyle Normal

Write-Host "Attendo il backend su http://localhost:8080 ..."
for ($i = 0; $i -lt 90; $i++) {
    try { Invoke-WebRequest "http://localhost:8080/actuator/health" -UseBasicParsing -TimeoutSec 2 | Out-Null; break } catch { Start-Sleep 2 }
}
Write-Host ""
Write-Host "Applicazione:  http://localhost:3000"
Write-Host "API / Swagger: http://localhost:8080/swagger-ui.html  (admin / admin-dev)"
Start-Process "http://localhost:3000"
