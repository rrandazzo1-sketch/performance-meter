# Esegue tutte le verifiche: test ML (pytest), test backend (JUnit), lint + build frontend e, se lo stack è
# avviato (scripts\dev.ps1 o docker compose up), il test end-to-end.
#   powershell -ExecutionPolicy Bypass -File scripts\test-all.ps1

$root = Split-Path -Parent $PSScriptRoot
$results = [ordered]@{}

function Invoke-Step($name, [scriptblock]$block) {
    Write-Host "`n=== $name ===" -ForegroundColor Cyan
    & $block
    $results[$name] = if ($LASTEXITCODE -eq 0) { "OK" } else { "FALLITO" }
}

if (Test-Path "$root\ml\.venv\Scripts\python.exe") {
    Invoke-Step "ML (pytest)" { $env:PYTHONWARNINGS = "ignore"; Push-Location "$root\ml"; .\.venv\Scripts\python.exe -m pytest -q tests; Pop-Location }
} else { $results["ML (pytest)"] = "saltato (manca ml\.venv)" }

if (-not $env:JAVA_HOME) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -ErrorAction SilentlyContinue | Where-Object Name -like "jdk-21*" | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
}
Invoke-Step "Backend (JUnit)" { Push-Location "$root\backend"; .\mvnw.cmd -q test; Pop-Location }
Invoke-Step "Frontend (lint)" { Push-Location "$root\frontend"; npm run lint; Pop-Location }
Invoke-Step "Frontend (build)" { Push-Location "$root\frontend"; npm run build; Pop-Location }

$up = $false
try { Invoke-WebRequest "http://localhost:3000/api/pm/companies" -UseBasicParsing -TimeoutSec 3 | Out-Null; $up = $true } catch {}
if ($up) { Invoke-Step "End-to-end" { node "$root\scripts\e2e-smoke.mjs" } }
else { $results["End-to-end"] = "saltato (stack non avviato)" }

Write-Host "`n=== Riepilogo ===" -ForegroundColor Cyan
$results.GetEnumerator() | ForEach-Object { Write-Host ("{0,-20} {1}" -f $_.Key, $_.Value) }
if ($results.Values -contains "FALLITO") { exit 1 }
