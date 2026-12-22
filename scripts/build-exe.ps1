# Crea il pacchetto Windows portabile dist\PerformanceMeter\ (PerformanceMeter.exe + runtime Java e Node inclusi)
# e lo comprime in dist\PerformanceMeter-win-x64.zip. Sul PC di destinazione non serve installare nulla.
#   powershell -ExecutionPolicy Bypass -File scripts\build-exe.ps1
# Requisiti solo per la build: JDK 21 (con jlink), Node.js 20+.

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root "dist\PerformanceMeter"
$csc = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe"

function Step($t) { Write-Host "`n=== $t ===" -ForegroundColor Cyan }
function Check($what) { if ($LASTEXITCODE -ne 0) { throw "$what non riuscito (exit $LASTEXITCODE)" } }

if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\jlink.exe")) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Java", "C:\Program Files\Microsoft" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '^jdk-?21' } | Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw "JDK 21 non trovato (serve jlink). Imposta JAVA_HOME." }
    $env:JAVA_HOME = $jdk.FullName
}
$nodeExe = (Get-Command node -ErrorAction Stop).Source

if (Test-Path $out) {
    if (Get-Process PerformanceMeter -ErrorAction SilentlyContinue) { throw "Chiudi PerformanceMeter.exe prima di ricostruire il pacchetto." }
    $keep = Join-Path $out "data"
    Get-ChildItem $out -Exclude data | Remove-Item -Recurse -Force   # i dati dell'utente restano
}
New-Item -ItemType Directory -Force "$out\app", "$out\runtime" | Out-Null

Step "Backend (jar)"
Push-Location "$root\backend"; .\mvnw.cmd -q -DskipTests package; Check "Build backend"; Pop-Location
$jar = Get-ChildItem "$root\backend\target\*.jar" | Where-Object { $_.Name -notmatch 'plain|original' } | Sort-Object Length -Descending | Select-Object -First 1
Copy-Item $jar.FullName "$out\app\backend.jar"

# ONNX Runtime include le librerie native per Linux e macOS: nel pacchetto Windows serve solo win-x64 (~ -40 MB)
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$work = Join-Path $root "dist\_ort"
if (Test-Path $work) { Remove-Item $work -Recurse -Force }
$boot = [IO.Compression.ZipFile]::OpenRead("$out\app\backend.jar")
$entry = $boot.Entries | Where-Object FullName -like "BOOT-INF/lib/onnxruntime-*.jar" | Select-Object -First 1
if ($entry) {
    $inner = Join-Path $work $entry.FullName.Replace('/', '\')
    New-Item -ItemType Directory -Force (Split-Path $inner) | Out-Null
    [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $inner, $true)
    $boot.Dispose()
    $ort = [IO.Compression.ZipFile]::Open($inner, "Update")
    $drop = @($ort.Entries | Where-Object { $_.FullName -like "ai/onnxruntime/native/*" -and $_.FullName -notlike "ai/onnxruntime/native/win-x64/*" })
    foreach ($d in $drop) { $d.Delete() }
    $ort.Dispose()
    # i jar annidati di Spring Boot devono restare non compressi (opzione 0)
    & "$env:JAVA_HOME\bin\jar.exe" uf0 "$out\app\backend.jar" -C $work $entry.FullName
    Check "Aggiornamento onnxruntime nel jar"
    Remove-Item $work -Recurse -Force
} else { $boot.Dispose() }
Copy-Item "$root\ml\models" "$out\app\models" -Recurse

Step "Frontend (Next.js standalone)"
Push-Location "$root\frontend"
if (-not (Test-Path node_modules)) { npm ci; Check "npm ci" }
npm run build; Check "Build frontend"
Pop-Location
# robocopy segue i collegamenti (junction) del pacchetto standalone e copia i file reali: il pacchetto resta spostabile
robocopy "$root\frontend\.next\standalone" "$out\app\frontend" /E /NFL /NDL /NJH /NJS /NP | Out-Null
robocopy "$root\frontend\.next\static" "$out\app\frontend\.next\static" /E /NFL /NDL /NJH /NJS /NP | Out-Null
robocopy "$root\frontend\public" "$out\app\frontend\public" /E /NFL /NDL /NJH /NJS /NP | Out-Null
if ($LASTEXITCODE -ge 8) { throw "Copia del frontend non riuscita" }
$global:LASTEXITCODE = 0

Step "Runtime Java ridotto (jlink)"
$modules = "java.base,java.compiler,java.desktop,java.instrument,java.logging,java.management,java.naming,java.net.http," +
           "java.prefs,java.rmi,java.scripting,java.security.jgss,java.security.sasl,java.sql,java.transaction.xa,java.xml," +
           "jdk.crypto.ec,jdk.management,jdk.naming.dns,jdk.unsupported,jdk.zipfs,jdk.localedata"
& "$env:JAVA_HOME\bin\jlink.exe" --add-modules $modules --include-locales=it,en --strip-debug --no-header-files --no-man-pages `
    --compress=zip-6 --output "$out\runtime\java"
Check "jlink"

Step "Runtime Node"
New-Item -ItemType Directory -Force "$out\runtime\node" | Out-Null
Copy-Item $nodeExe "$out\runtime\node\node.exe"

Step "Launcher (PerformanceMeter.exe)"
$ico = "$root\launcher\PerformanceMeter.ico"
if (-not (Test-Path $ico)) { & "$PSScriptRoot\make-icon.ps1" -Out $ico }
& $csc /nologo /target:winexe /optimize+ /out:"$out\PerformanceMeter.exe" /win32icon:"$ico" `
    /r:System.Windows.Forms.dll /r:System.Drawing.dll "$root\launcher\PerformanceMeter.cs"
Check "Compilazione launcher"

@"
Performance Meter
=================
Avvio: doppio clic su PerformanceMeter.exe. Si apre il browser su http://127.0.0.1:13000
(porta diversa se occupata). Chiudendo la finestra di Performance Meter l'applicazione si ferma.

Non serve installare Java o Node: sono inclusi nella cartella "runtime".
I dati restano nella cartella "data" accanto all'eseguibile (database e log): per spostare
o fare il backup dell'applicazione basta copiare l'intera cartella.
L'applicazione accetta connessioni solo da questo computer.
"@ | Set-Content "$out\LEGGIMI.txt" -Encoding utf8

Step "Archivio zip"
$zip = Join-Path $root "dist\PerformanceMeter-win-x64.zip"
if (Test-Path $zip) { Remove-Item $zip }
$tmp = Join-Path $root "dist\_zip\PerformanceMeter"
if (Test-Path (Split-Path $tmp)) { Remove-Item (Split-Path $tmp) -Recurse -Force }
robocopy $out $tmp /E /XD data /NFL /NDL /NJH /NJS /NP | Out-Null
Compress-Archive -Path $tmp -DestinationPath $zip -CompressionLevel Optimal
Remove-Item (Split-Path $tmp) -Recurse -Force

$size = "{0:N0} MB" -f ((Get-ChildItem $out -Recurse -File | Where-Object FullName -notlike "$out\data\*" | Measure-Object Length -Sum).Sum / 1MB)
$zsize = "{0:N0} MB" -f ((Get-Item $zip).Length / 1MB)
Write-Host "`nPronto: $out\PerformanceMeter.exe  ($size)" -ForegroundColor Green
Write-Host "Archivio da distribuire: $zip  ($zsize)" -ForegroundColor Green
