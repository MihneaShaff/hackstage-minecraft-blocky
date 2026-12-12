# Genereaza texturile PROVIZORII pentru echipamentele de scena (docs/STAGE-FX.md):
#   item/fx/beam.png        - fascicul de laser (alb; culoarea vine din dye, in joc)
#   item/fx/light_cone.png  - con de lumina volumetric: ingust la sursa (stanga), larg si stins la capat (dreapta)
#   item/fx/glow.png        - "lentila" unei lumini: disc cu margini moi
#   item/fx/co2.png         - nor alb de CO2
# Toate sunt albe: modelele folosesc tint "minecraft:dye", deci aceeasi textura merge in orice culoare.
# Rulare:  powershell -ExecutionPolicy Bypass -File tools/generate-fixture-textures.ps1
# Atentie: suprascrie aceste 4 PNG-uri (nu le atinge pe celelalte).

Add-Type -AssemblyName System.Drawing

$root = Join-Path $PSScriptRoot "..\resourcepack\assets\nibiru\textures\item\fx"
New-Item -ItemType Directory -Force $root | Out-Null

function New-Bitmap([int]$w, [int]$h) {
    return New-Object System.Drawing.Bitmap($w, $h, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
}

function Save-Bitmap($bmp, [string]$name) {
    $path = Join-Path $root $name
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "  item/fx/$name"
}

function Clamp([double]$v) { return [int][Math]::Max(0, [Math]::Min(255, [Math]::Round($v))) }

Write-Host "Texturi pentru echipamente in $root"

# --- Laser: alb, aproape opac, cu miezul putin mai dens --------------------------------------
$bmp = New-Bitmap 16 16
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $d = [Math]::Abs($y - 7.5) / 8.0
        $a = Clamp (255 * (0.95 - 0.35 * $d * $d))
        $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, 255, 255, 255))
    }
}
Save-Bitmap $bmp "beam.png"

# --- Con de lumina: u = de-a lungul fasciculului, v = de-a latul ------------------------------
$w = 64; $h = 64
$bmp = New-Bitmap $w $h
for ($x = 0; $x -lt $w; $x++) {
    $t = $x / ($w - 1)
    $half = 1.5 + 30.0 * $t                     # se lateste spre capat
    $fade = [Math]::Pow(1 - $t, 1.3)           # se stinge spre capat
    for ($y = 0; $y -lt $h; $y++) {
        $d = [Math]::Abs($y - 31.5) / $half
        if ($d -ge 1) { $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(0, 255, 255, 255)); continue }
        $edge = 1 - $d * $d                       # margini moi
        $a = Clamp (120 * $fade * $edge + 70 * $fade * [Math]::Pow($edge, 6))
        $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, 255, 255, 255))
    }
}
Save-Bitmap $bmp "light_cone.png"

# --- Lentila: disc radial ---------------------------------------------------------------------
$bmp = New-Bitmap 32 32
for ($y = 0; $y -lt 32; $y++) {
    for ($x = 0; $x -lt 32; $x++) {
        $r = [Math]::Sqrt([Math]::Pow($x - 15.5, 2) + [Math]::Pow($y - 15.5, 2)) / 16.0
        $a = if ($r -ge 1) { 0 } else { Clamp (255 * [Math]::Pow(1 - $r, 1.8)) }
        $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, 255, 255, 255))
    }
}
Save-Bitmap $bmp "glow.png"

# --- CO2: nor din mai multe "pufuri" gaussiene (determinist) ---------------------------------
$size = 64
$random = New-Object System.Random(4242)
$blobs = @()
for ($i = 0; $i -lt 9; $i++) {
    $blobs += @{ X = 32 + $random.Next(-14, 15); Y = 34 + $random.Next(-14, 12); R = 9 + $random.Next(0, 8) }
}
$bmp = New-Bitmap $size $size
for ($y = 0; $y -lt $size; $y++) {
    for ($x = 0; $x -lt $size; $x++) {
        $sum = 0.0
        foreach ($b in $blobs) {
            $dx = ($x - $b.X) / $b.R; $dy = ($y - $b.Y) / $b.R
            $sum += [Math]::Exp(-($dx * $dx + $dy * $dy))
        }
        $edge = [Math]::Sqrt([Math]::Pow($x - 31.5, 2) + [Math]::Pow($y - 31.5, 2)) / 32.0
        $a = if ($edge -ge 1) { 0 } else { Clamp (200 * [Math]::Min(1, $sum) * (1 - [Math]::Pow($edge, 3))) }
        $shade = Clamp (235 + 20 * [Math]::Min(1, $sum))
        $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, $shade, $shade, 255))
    }
}
Save-Bitmap $bmp "co2.png"
