# Genereaza texturile PROVIZORII din resourcepack/ (flacara, fum, flash, logo, cosmetic, pack.png).
# Artistii le inlocuiesc cu cele finale; scriptul exista doar ca pack-ul sa mearga din prima zi.
# Rulare (Windows PowerShell):  powershell -ExecutionPolicy Bypass -File tools/generate-placeholder-textures.ps1
# Atentie: suprascrie PNG-urile existente.

Add-Type -AssemblyName System.Drawing

$root = Join-Path $PSScriptRoot "..\resourcepack\assets\nibiru\textures"

function New-Canvas([int]$w, [int]$h) {
    $bmp = New-Object System.Drawing.Bitmap($w, $h, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.Clear([System.Drawing.Color]::Transparent)
    return @($bmp, $g)
}

function Save-Png($bmp, [string]$relative) {
    $path = Join-Path $root $relative
    New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "  $relative"
}

Write-Host "Texturi provizorii in $root"

# --- Flacara: 4 cadre de 32x32, una sub alta (animata prin flame.png.mcmeta) -------------
$frames = 4; $size = 32
$canvas = New-Canvas $size ($size * $frames); $bmp = $canvas[0]; $g = $canvas[1]
for ($f = 0; $f -lt $frames; $f++) {
    $top = $f * $size
    $sway = @(0, 2, 0, -2)[$f]
    $layers = @(
        @{ Color = [System.Drawing.Color]::FromArgb(220, 255, 60, 20);  Inset = 2 },
        @{ Color = [System.Drawing.Color]::FromArgb(235, 255, 140, 0);  Inset = 7 },
        @{ Color = [System.Drawing.Color]::FromArgb(250, 255, 230, 90); Inset = 12 }
    )
    foreach ($layer in $layers) {
        $i = $layer.Inset
        $brush = New-Object System.Drawing.SolidBrush($layer.Color)
        $path = New-Object System.Drawing.Drawing2D.GraphicsPath
        # "Picatura" de flacara: varf sus (cu leganare), baza rotunda jos.
        $path.AddBezier(($size / 2 + $sway), ($top + $i), ($size - $i), ($top + $size * 0.45), ($size - $i), ($top + $size - 2), ($size / 2), ($top + $size - 2))
        $path.AddBezier(($size / 2), ($top + $size - 2), $i, ($top + $size - 2), $i, ($top + $size * 0.45), ($size / 2 + $sway), ($top + $i))
        $g.FillPath($brush, $path)
        $brush.Dispose(); $path.Dispose()
    }
}
$g.Dispose(); Save-Png $bmp "item\fx\flame.png"

# --- Fum: 4 cadre de 32x32, nori gri semi-transparenti ----------------------------------
$canvas = New-Canvas $size ($size * $frames); $bmp = $canvas[0]; $g = $canvas[1]
$rand = New-Object System.Random 7
for ($f = 0; $f -lt $frames; $f++) {
    $top = $f * $size
    for ($p = 0; $p -lt 7; $p++) {
        $r = $rand.Next(7, 12)
        $x = $rand.Next(4, $size - 4 - $r); $y = $top + $rand.Next(4, $size - 4 - $r)
        $shade = $rand.Next(150, 210)
        $brush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(120, $shade, $shade, $shade))
        $g.FillEllipse($brush, $x, $y, $r * 1.6, $r * 1.6)
        $brush.Dispose()
    }
}
$g.Dispose(); Save-Png $bmp "item\fx\smoke.png"

# --- Flash: dreptunghi alb plin; culoarea vine din textul titlului (alb = se poate colora) --
$canvas = New-Canvas 64 16; $bmp = $canvas[0]; $g = $canvas[1]
$g.Clear([System.Drawing.Color]::White); $g.Dispose(); Save-Png $bmp "font\flash.png"

# --- Logo demo (Demo Energy): fulger galben pe fundal transparent ------------------------
$canvas = New-Canvas 32 32; $bmp = $canvas[0]; $g = $canvas[1]
$brush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 255, 209, 102))
$bolt = [System.Drawing.PointF[]]@(
    (New-Object System.Drawing.PointF 19, 1), (New-Object System.Drawing.PointF 6, 18),
    (New-Object System.Drawing.PointF 15, 18), (New-Object System.Drawing.PointF 11, 31),
    (New-Object System.Drawing.PointF 26, 12), (New-Object System.Drawing.PointF 17, 12))
$g.FillPolygon($brush, $bolt); $brush.Dispose(); $g.Dispose(); Save-Png $bmp "font\logos\demo_energy.png"

# --- Cosmetic demo: sapca ------------------------------------------------------------------
$canvas = New-Canvas 16 16; $bmp = $canvas[0]; $g = $canvas[1]
$cap = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 255, 79, 216))
$visor = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 122, 92, 255))
$g.FillPie($cap, 2, 3, 12, 14, 180, 180); $g.FillRectangle($visor, 1, 9, 14, 3)
$cap.Dispose(); $visor.Dispose(); $g.Dispose(); Save-Png $bmp "item\cosmetic\demo_cap.png"

# --- pack.png (iconita din meniul de resource packs): "planeta" roz pe fundal mov --------
$canvas = New-Canvas 128 128; $bmp = $canvas[0]; $g = $canvas[1]
$bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush((New-Object System.Drawing.Point 0, 0), (New-Object System.Drawing.Point 128, 128), [System.Drawing.Color]::FromArgb(255, 20, 10, 40), [System.Drawing.Color]::FromArgb(255, 60, 20, 90))
$g.FillRectangle($bg, 0, 0, 128, 128)
$planet = New-Object System.Drawing.Drawing2D.LinearGradientBrush((New-Object System.Drawing.Point 24, 24), (New-Object System.Drawing.Point 104, 104), [System.Drawing.Color]::FromArgb(255, 255, 79, 216), [System.Drawing.Color]::FromArgb(255, 122, 92, 255))
$g.FillEllipse($planet, 24, 24, 80, 80)
$ring = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(200, 255, 209, 102), 5)
$g.DrawEllipse($ring, 6, 52, 116, 24)
$bg.Dispose(); $planet.Dispose(); $ring.Dispose(); $g.Dispose()
$packPng = Join-Path $PSScriptRoot "..\resourcepack\pack.png"
$bmp.Save($packPng, [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
Write-Host "  pack.png"
