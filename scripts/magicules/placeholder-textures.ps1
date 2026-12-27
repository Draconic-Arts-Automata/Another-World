# Writes the Magicule Infuser's and Alloy Kiln's GUIs (vanilla-style panel, slots, progress bars). Both machines are
# dev-only in the pack (MachineSwitch). Their block faces, the ores and raw magisteel are hand-drawn: scripts/art.
# Windows PowerShell 5.1 compatible. Keep this file ASCII.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$assets = Join-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) 'src\main\resources\assets\tensura_anotherworld\textures'

function C($r, $g, $b) { [System.Drawing.Color]::FromArgb(255, $r, $g, $b) }
$panel = C 198 198 198; $light = C 255 255 255; $dark = C 85 85 85; $slotBg = C 139 139 139
$violet = C 140 80 200; $violetLight = C 190 140 240; $violetDark = C 70 30 110

function Save($bmp, $rel) {
    $path = Join-Path $assets $rel
    New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Rect($g, $color, $x, $y, $w, $h) {
    $brush = New-Object System.Drawing.SolidBrush($color)
    $g.FillRectangle($brush, $x, $y, $w, $h)
    $brush.Dispose()
}

# Bevelled slot: 18x18 with the item area at +1,+1
function Slot($g, $x, $y) {
    Rect $g $dark $x $y 17 1; Rect $g $dark $x $y 1 17
    Rect $g $light ($x + 1) ($y + 17) 17 1; Rect $g $light ($x + 17) ($y + 1) 1 17
    Rect $g $slotBg ($x + 1) ($y + 1) 16 16
}

# Right-pointing arrow, 24x17, drawn at x,y
function Arrow($g, $color, $x, $y) {
    Rect $g $color $x ($y + 6) 15 5
    for ($i = 0; $i -lt 9; $i++) { Rect $g $color ($x + 15 + $i) ($y + $i) 1 (17 - 2 * $i) }
}

# --- GUI 256x256: panel 176x166 at 0,0; filled arrow at 176,0 ------------------------------------
$bmp = New-Object System.Drawing.Bitmap(256, 256)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.Clear([System.Drawing.Color]::Transparent)
Rect $g $panel 0 0 176 166
Rect $g $light 0 0 175 2; Rect $g $light 0 0 2 165
Rect $g $dark 2 164 174 2; Rect $g $dark 174 2 2 164
Slot $g 55 34          # input  (slot item area 56,35)
Slot $g 115 34         # output (116,35)
for ($r = 0; $r -lt 3; $r++) { for ($c = 0; $c -lt 9; $c++) { Slot $g (7 + $c * 18) (83 + $r * 18) } }
for ($c = 0; $c -lt 9; $c++) { Slot $g (7 + $c * 18) 141 }
Arrow $g $slotBg 79 34
Arrow $g $violet 176 0
$g.Dispose()
Save $bmp 'gui\infuser.png'

# --- Alloy kiln GUI: input, target, output slots; two pool frames; melt progress at 176,0 (4x16) ------
$bmp = New-Object System.Drawing.Bitmap(256, 256)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.Clear([System.Drawing.Color]::Transparent)
Rect $g $panel 0 0 176 166
Rect $g $light 0 0 175 2; Rect $g $light 0 0 2 165
Rect $g $dark 2 164 174 2; Rect $g $dark 174 2 2 164
Slot $g 43 34          # input  (44,35)
Slot $g 115 16         # target (116,17)
Slot $g 115 52         # output (116,53)
for ($r = 0; $r -lt 3; $r++) { for ($c = 0; $c -lt 9; $c++) { Slot $g (7 + $c * 18) (83 + $r * 18) } }
for ($c = 0; $c -lt 9; $c++) { Slot $g (7 + $c * 18) 141 }
foreach ($x in 71, 87) {   # pool frames around the 10x52 bars at 72/88, 17
    Rect $g $dark $x 16 11 1; Rect $g $dark $x 16 1 53
    Rect $g $light ($x + 1) 69 11 1; Rect $g $light ($x + 11) 17 1 53
    Rect $g (C 55 55 55) ($x + 1) 17 10 52
}
Rect $g $dark 61 34 6 1; Rect $g $dark 61 34 1 18; Rect $g $light 62 52 5 1; Rect $g $light 66 35 1 17
Rect $g (C 55 55 55) 62 35 4 16
Rect $g $violet 176 0 4 16
$g.Dispose()
Save $bmp 'gui\alloy_kiln.png'

Write-Host "textures written to $assets"
