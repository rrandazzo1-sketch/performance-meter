# Genera l'icona del launcher (launcher\PerformanceMeter.ico) nello stile dell'app: tessera madreperla e indicatore ad arco.
param([string]$Out = (Join-Path (Split-Path -Parent $PSScriptRoot) "launcher\PerformanceMeter.ico"))

Add-Type -AssemblyName System.Drawing

function New-IconPng([int]$s) {
    $bmp = New-Object System.Drawing.Bitmap $s, $s
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = "AntiAlias"
    $g.Clear([System.Drawing.Color]::Transparent)
    $r = [single]($s * 0.25)
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $path.AddArc(0, 0, $r, $r, 180, 90); $path.AddArc($s - $r - 1, 0, $r, $r, 270, 90)
    $path.AddArc($s - $r - 1, $s - $r - 1, $r, $r, 0, 90); $path.AddArc(0, $s - $r - 1, $r, $r, 90, 90); $path.CloseFigure()
    $bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush (New-Object System.Drawing.Point 0, 0), (New-Object System.Drawing.Point $s, $s),
        ([System.Drawing.Color]::FromArgb(236, 230, 251)), ([System.Drawing.Color]::FromArgb(248, 230, 238))
    $blend = New-Object System.Drawing.Drawing2D.ColorBlend 3
    $blend.Colors = @([System.Drawing.Color]::FromArgb(236, 230, 251), [System.Drawing.Color]::FromArgb(227, 241, 246), [System.Drawing.Color]::FromArgb(248, 230, 238))
    $blend.Positions = @([single]0, [single]0.5, [single]1)
    $bg.InterpolationColors = $blend
    $g.FillPath($bg, $path)
    $w = [single]($s * 0.095)
    $box = New-Object System.Drawing.RectangleF ([single]($s * 0.25)), ([single]($s * 0.30)), ([single]($s * 0.5)), ([single]($s * 0.5))
    $track = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(215, 214, 230)), $w
    $track.StartCap = "Round"; $track.EndCap = "Round"
    $g.DrawArc($track, $box, 180, 180)
    $val = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(91, 91, 214)), $w
    $val.StartCap = "Round"; $val.EndCap = "Round"
    $g.DrawArc($val, $box, 180, 128)
    $d = [single]($s * 0.125)
    $g.FillEllipse((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(29, 29, 31))), [single]($s / 2 - $d / 2), [single]($s * 0.55 - $d / 2), $d, $d)
    $g.Dispose()
    $ms = New-Object System.IO.MemoryStream
    $bmp.Save($ms, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    return ,$ms.ToArray()
}

$sizes = 16, 24, 32, 48, 64, 128, 256
$pngs = @($sizes | ForEach-Object { ,(New-IconPng $_) })
$fs = [System.IO.File]::Create($Out)
$bw = New-Object System.IO.BinaryWriter $fs
$bw.Write([uint16]0); $bw.Write([uint16]1); $bw.Write([uint16]$sizes.Count)
$offset = 6 + 16 * $sizes.Count
for ($i = 0; $i -lt $sizes.Count; $i++) {
    $s = $sizes[$i]; $b = if ($s -ge 256) { 0 } else { $s }
    $bw.Write([byte]$b); $bw.Write([byte]$b); $bw.Write([byte]0); $bw.Write([byte]0)
    $bw.Write([uint16]1); $bw.Write([uint16]32); $bw.Write([uint32]$pngs[$i].Length); $bw.Write([uint32]$offset)
    $offset += $pngs[$i].Length
}
foreach ($p in $pngs) { $bw.Write($p) }
$bw.Close()
Write-Host "Icona: $Out"
