# Writes the nation's template-built buildings (data/tensura_anotherworld/nation/building/*.json): a box with a 4-high inside, a
# 2-wide door with headroom on the south side (Tensura's people are up to ~2.5 tall; docs/design/08-nation-people.md) -
# halls (hall = $true) are 5 high inside with a 3-wide, 4-high open great door -
# windows on the east and west walls, beds along the north wall - large beds (2x3, for kinds over 2.2 tall) first,
# a second row when there are more than fit - a
# lantern, and each building's own furnishings. Hand-designed buildings (hut, farmhouse, towers, gatehouses) are
# not touched. Run from anywhere; Windows PowerShell 5.1. Keep this file ASCII.
$ErrorActionPreference = 'Stop'
$dir = Join-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) 'src\main\resources\data\tensura_anotherworld\nation\building'
$utf8 = New-Object System.Text.UTF8Encoding $false

# $b: hashtable with W, D (footprint), hall, zone, job, workers, beds, large (how many of beds are large), tier, upgrade, priority, provides, bed (colour),
# mat (floor, wall, corner, roof, door, plus X/Y/Z/W extra blocks) and extras (@(layer, row, col, char) ...).
function New-Building([hashtable]$b) {
    $W = $b.W; $D = $b.D; $mat = $b.mat
    $top = if ($b.hall) { 6 } else { 5 }                          # the roof layer
    $grid = @()
    for ($y = 0; $y -le $top; $y++) {
        $layer = @()
        for ($r = 0; $r -lt $D; $r++) {
            $row = New-Object char[] $W
            for ($c = 0; $c -lt $W; $c++) {
                $edgeR = ($r -eq 0 -or $r -eq $D - 1); $edgeC = ($c -eq 0 -or $c -eq $W - 1)
                if ($y -eq 0) { $ch = 'F' } elseif ($y -eq $top) { $ch = 'R' } elseif ($edgeR -and $edgeC) { $ch = 'L' } elseif ($edgeR -or $edgeC) { $ch = 'P' } else { $ch = 'A' }
                $row[$c] = [char]$ch
            }
            $layer += , $row
        }
        $grid += , $layer
    }
    $mid = [int][math]::Floor(($W - 1) / 2)
    if ($b.hall) {
        $gc = [int][math]::Floor(($W - 3) / 2)
        foreach ($y in 1..4) { foreach ($c in $gc..($gc + 2)) { $grid[$y][$D - 1][$c] = 'A' } }
    } else {
        $grid[1][$D - 1][$mid] = 'D'; $grid[1][$D - 1][$mid + 1] = 'E'
        $grid[2][$D - 1][$mid] = 'd'; $grid[2][$D - 1][$mid + 1] = 'e'
        $grid[3][$D - 1][$mid] = 'A'; $grid[3][$D - 1][$mid + 1] = 'A'
    }
    $wr = [int][math]::Floor(($D - 1) / 2)
    foreach ($y in 2, 3) { $grid[$y][$wr][0] = 'G'; $grid[$y][$wr][$W - 1] = 'G' }
    # large beds: 2 wide, 3 long, head north (rows 1-3, then 5-7), a free column between them
    $large = [int]$b.large; $used = @{}
    foreach ($row in 1, 5) {
        for ($c = 1; $c + 1 -le $W - 2 -and $large -gt 0; $c += 3) {
            $grid[1][$row][$c] = 'K'; $grid[1][$row][$c + 1] = 'k'; $grid[1][$row + 1][$c] = 'M'; $grid[1][$row + 1][$c + 1] = 'm'
            $grid[1][$row + 2][$c] = 'O'; $grid[1][$row + 2][$c + 1] = 'o'
            foreach ($r in $row..($row + 2)) { foreach ($x in $c..($c + 2)) { $used["$r,$x"] = 1 } }   # and the gap beside it
            $large--
        }
    }
    # normal beds, 1 wide, 2 long, head north, every other column where nothing stands
    $placed = 0; $normal = [int]$b.beds - [int]$b.large
    $rows = if ($b.large) { @(1, 5) } else { @(1, 4) }
    foreach ($row in $rows) {
        for ($c = 1; $c -le $W - 2 -and $placed -lt $normal; $c += 2) {
            if ($used["$row,$c"] -or $used["$($row + 1),$c"]) { continue }
            $grid[1][$row][$c] = 'h'; $grid[1][$row + 1][$c] = 'f'; $placed++
        }
    }
    $grid[1][$D - 2][$W - 2] = 'T'
    foreach ($x in $b.extras) { $grid[$x[0]][$x[1]][$x[2]] = [char]$x[3] }

    $keys = [System.Collections.Generic.Dictionary[string, string]]::new([StringComparer]::Ordinal)
    $keys['F'] = $mat.floor; $keys['P'] = $mat.wall; $keys['L'] = $mat.corner; $keys['R'] = $mat.roof
    $keys['G'] = 'minecraft:glass_pane'; $keys['T'] = 'minecraft:lantern'; $keys['A'] = 'minecraft:air'
    if (-not $b.hall) {
        $keys['D'] = "$($mat.door)[half=lower,facing=south,hinge=left]"; $keys['E'] = "$($mat.door)[half=lower,facing=south,hinge=right]"
        $keys['d'] = "$($mat.door)[half=upper,facing=south,hinge=left]"; $keys['e'] = "$($mat.door)[half=upper,facing=south,hinge=right]"
    }
    if ($b.large) {
        foreach ($k in @(@('K', 'head_left'), @('k', 'head_right'), @('M', 'middle_left'), @('m', 'middle_right'), @('O', 'foot_left'), @('o', 'foot_right'))) {
            $keys[$k[0]] = "nations:large_bed[facing=north,part=$($k[1])]"
        }
    }
    if ([int]$b.beds -gt [int]$b.large) { $keys['h'] = "minecraft:$($b.bed)_bed[part=head,facing=north]"; $keys['f'] = "minecraft:$($b.bed)_bed[part=foot,facing=north]" }
    foreach ($k in 'X', 'Y', 'Z', 'W') { if ($mat.ContainsKey($k)) { $keys[$k] = $mat[$k] } }

    $obj = [ordered]@{ zone = $b.zone }
    if ($b.job) { $obj.job = $b.job; $obj.workers = $b.workers }
    if ($b.beds) { $obj.beds = $b.beds }
    if ($b.large) { $obj.large_beds = $b.large }
    if ($b.provides) { $obj.provides = $b.provides }
    if ($b.priority) { $obj.priority = $b.priority }
    if ($b.tier -and $b.tier -gt 1) { $obj.tier = $b.tier }
    if ($b.upgrade) { $obj.upgrade = $b.upgrade }
    $obj.key = $keys
    $obj.layers = @($grid | ForEach-Object { , @($_ | ForEach-Object { -join $_ }) })
    return ($obj | ConvertTo-Json -Depth 6)
}

# barrels along the inside of the north, east and west walls, on one or two layers
function Barrels([int]$W, [int]$D, [int]$layers) {
    $out = @()
    for ($y = 1; $y -le $layers; $y++) {
        for ($c = 1; $c -le $W - 2; $c++) { $out += , @($y, 1, $c, 'X') }
        for ($r = 2; $r -le $D - 3; $r++) { $out += , @($y, $r, 1, 'X'); $out += , @($y, $r, ($W - 2), 'X') }
    }
    $out
}

$wood = @{ floor = 'minecraft:spruce_planks'; wall = 'minecraft:oak_planks'; corner = 'minecraft:dark_oak_log'; roof = 'minecraft:dark_oak_planks'; door = 'minecraft:spruce_door' }
$stone = @{ floor = 'minecraft:stone_bricks'; wall = 'minecraft:cobblestone'; corner = 'minecraft:stone_bricks'; roof = 'minecraft:spruce_planks'; door = 'minecraft:spruce_door' }
$deep = @{ floor = 'minecraft:deepslate_tiles'; wall = 'minecraft:cobbled_deepslate'; corner = 'minecraft:deepslate_bricks'; roof = 'minecraft:dark_oak_planks'; door = 'minecraft:dark_oak_door' }
$brick = @{ floor = 'minecraft:bricks'; wall = 'minecraft:bricks'; corner = 'minecraft:stone_bricks'; roof = 'minecraft:spruce_planks'; door = 'minecraft:spruce_door' }
function With([hashtable]$base, [hashtable]$more) { $m = $base.Clone(); foreach ($k in $more.Keys) { $m[$k] = $more[$k] }; $m }

$buildings = [ordered]@{}
# --- homes for the big kinds (orcs, ogres, giants): large beds only; huts are hand-made ---
$buildings['longhouse'] = @{ W = 11; D = 9; hall = $true; zone = 'home'; beds = 6; large = 6
    mat = (With $wood @{ X = 'minecraft:barrel[facing=up]' }); extras = @(, @(1, 4, 9, 'X')) }
# --- area workplaces (slice 2) ---
$buildings['forester_lodge'] = @{ W = 7; D = 7; zone = 'forest'; job = 'forester'; workers = 2; beds = 2; bed = 'green'
    mat = (With $wood @{ X = 'minecraft:barrel[facing=up]' }); extras = @(, @(1, 4, 1, 'X')) }
$buildings['barn'] = @{ W = 9; D = 7; zone = 'pasture'; job = 'herder'; workers = 1; beds = 2; bed = 'brown'
    mat = @{ floor = 'minecraft:oak_planks'; wall = 'minecraft:spruce_planks'; corner = 'minecraft:stripped_oak_log'; roof = 'minecraft:spruce_planks'; door = 'minecraft:oak_door'; X = 'minecraft:hay_block' }
    extras = @(@(1, 4, 1, 'X'), @(1, 4, 2, 'X')) }
$buildings['fishing_hut'] = @{ W = 7; D = 7; zone = 'fishing'; job = 'fisher'; workers = 2; beds = 1; bed = 'light_blue'
    mat = @{ floor = 'minecraft:birch_planks'; wall = 'minecraft:birch_planks'; corner = 'minecraft:stripped_birch_log'; roof = 'minecraft:spruce_planks'; door = 'minecraft:birch_door'; X = 'minecraft:barrel[facing=up]' }
    extras = @(, @(1, 4, 1, 'X')) }
$beds = @(0, 4, 8); $work = @(2, 3, 4)
foreach ($set in @(@('quarry_hut', 'quarry', 'quarrier', $stone, 'gray'), @('mine_head', 'mine', 'miner', $deep, 'black'))) {
    for ($t = 1; $t -le 3; $t++) {
        $id = if ($t -eq 1) { $set[0] } else { "$($set[0])_$t" }
        $up = if ($t -lt 3) { "tensura_anotherworld:$($set[0])_$($t + 1)" } else { '' }
        $buildings[$id] = @{ W = 9; D = 9; zone = $set[1]; job = $set[2]; workers = $work[$t - 1]; beds = $beds[$t - 1]; bed = $set[4]; tier = $t; upgrade = $up
            mat = (With $set[3] @{ X = 'minecraft:barrel[facing=up]' }); extras = @(, @(1, 7, 1, 'X')) }
    }
}
# --- storage (the storehouse is the first; the warehouse replaces it in place) ---
$buildings['storehouse'] = @{ W = 9; D = 9; zone = 'storage'; provides = @{ storage = 8 }; priority = 0; upgrade = 'tensura_anotherworld:warehouse'
    mat = (With $stone @{ X = 'minecraft:barrel[facing=up]' }); extras = @(@(1, 1, 1, 'X'), @(1, 1, 2, 'X'), @(1, 1, 3, 'X'), @(1, 1, 4, 'X'), @(1, 1, 5, 'X'), @(1, 1, 6, 'X'), @(1, 1, 7, 'X'), @(1, 2, 1, 'X')) }
$buildings['warehouse'] = @{ W = 9; D = 9; hall = $true; zone = 'storage'; provides = @{ storage = 24 }; tier = 2
    mat = (With $stone @{ X = 'minecraft:barrel[facing=up]' }); extras = (Barrels 9 9 2) }
# --- town workplaces (slice 3) ---
$buildings['kitchen'] = @{ W = 9; D = 7; zone = 'town'; job = 'cook'; workers = 2; priority = 5
    mat = (With $brick @{ X = 'minecraft:smoker[facing=south]'; Y = 'minecraft:furnace[facing=south]'; Z = 'minecraft:crafting_table'; W = 'minecraft:barrel[facing=up]' })
    extras = @(@(1, 1, 2, 'X'), @(1, 1, 3, 'X'), @(1, 1, 4, 'Y'), @(1, 1, 6, 'Z'), @(1, 1, 7, 'W'), @(1, 2, 7, 'W')) }
$buildings['workshop'] = @{ W = 9; D = 7; zone = 'town'; job = 'crafter'; workers = 2; priority = 4
    mat = (With $wood @{ X = 'minecraft:crafting_table'; Y = 'minecraft:barrel[facing=up]'; Z = 'minecraft:stonecutter[facing=south]' })
    extras = @(@(1, 1, 2, 'X'), @(1, 1, 3, 'X'), @(1, 1, 5, 'Z'), @(1, 1, 7, 'Y'), @(1, 2, 7, 'Y')) }
$buildings['smelter'] = @{ W = 9; D = 7; zone = 'town'; job = 'smelter'; workers = 2; priority = 3
    mat = (With $stone @{ X = 'minecraft:furnace[facing=south]'; Y = 'minecraft:blast_furnace[facing=south]'; Z = 'minecraft:barrel[facing=up]' })
    extras = @(@(1, 1, 2, 'X'), @(1, 1, 3, 'X'), @(1, 1, 4, 'Y'), @(1, 1, 5, 'Y'), @(1, 1, 7, 'Z')) }
$buildings['smithy'] = @{ W = 9; D = 7; zone = 'town'; job = 'smith'; workers = 1; priority = 2
    mat = (With $deep @{ X = 'minecraft:anvil[facing=north]'; Y = 'minecraft:smithing_table'; Z = 'minecraft:blast_furnace[facing=south]'; W = 'minecraft:grindstone[face=floor,facing=south]' })
    extras = @(@(1, 1, 2, 'X'), @(1, 1, 4, 'Y'), @(1, 1, 6, 'Z'), @(1, 3, 7, 'W')) }
$buildings['courier_station'] = @{ W = 9; D = 7; zone = 'town'; job = 'courier'; workers = 2; beds = 2; bed = 'orange'; priority = 1
    mat = (With $wood @{ X = 'minecraft:barrel[facing=up]' }); extras = @(@(1, 4, 7, 'X'), @(1, 3, 7, 'X')) }

# --- society (slice 4) ---
# the inn: its beds are guest beds (one large); the innkeeper sleeps at home; its two barrels are a pantry (food = stock target)
$buildings['tavern'] = @{ W = 9; D = 9; hall = $true; zone = 'town'; job = 'innkeeper'; workers = 1; beds = 4; large = 1; bed = 'red'; priority = 6; provides = @{ inn = 1; food = 32 }
    mat = (With $wood @{ X = 'minecraft:barrel[facing=up]'; Y = 'minecraft:oak_stairs[facing=north]'; Z = 'minecraft:oak_fence' })
    extras = @(@(1, 6, 7, 'X'), @(1, 5, 7, 'X'), @(1, 5, 4, 'Z'), @(1, 5, 5, 'Z'), @(1, 4, 4, 'Y'), @(1, 4, 5, 'Y')) }
# the restaurant: a dining hall whose three barrels are the pantry the waiters keep stocked (subordinates eat here)
$buildings['restaurant'] = @{ W = 11; D = 9; hall = $true; zone = 'town'; job = 'waiter'; workers = 2; priority = 5; provides = @{ food = 64 }
    mat = (With $wood @{ X = 'minecraft:barrel[facing=up]'; Y = 'minecraft:oak_fence'; Z = 'minecraft:oak_pressure_plate'; W = 'minecraft:oak_stairs[facing=north]' })
    extras = @(@(1, 1, 1, 'X'), @(1, 1, 2, 'X'), @(1, 1, 3, 'X'), @(1, 3, 2, 'Y'), @(1, 3, 8, 'Y'), @(1, 6, 2, 'Y'), @(1, 6, 8, 'Y'),
        @(2, 3, 2, 'Z'), @(2, 3, 8, 'Z'), @(2, 6, 2, 'Z'), @(2, 6, 8, 'Z'), @(1, 2, 2, 'W'), @(1, 2, 8, 'W'), @(1, 5, 2, 'W'), @(1, 5, 8, 'W')) }
$buildings['school'] = @{ W = 9; D = 9; zone = 'town'; job = 'teacher'; workers = 1; priority = 6; provides = @{ school = 8 }
    mat = (With $wood @{ X = 'minecraft:lectern[facing=south]'; Y = 'minecraft:oak_stairs[facing=north]'; Z = 'minecraft:bookshelf' })
    extras = @(@(1, 1, 4, 'X'), @(1, 3, 2, 'Y'), @(1, 3, 3, 'Y'), @(1, 3, 5, 'Y'), @(1, 3, 6, 'Y'), @(1, 5, 2, 'Y'), @(1, 5, 3, 'Y'), @(1, 5, 5, 'Y'), @(1, 5, 6, 'Y'), @(1, 1, 1, 'Z'), @(1, 1, 7, 'Z')) }
$buildings['clinic'] = @{ W = 9; D = 7; zone = 'town'; job = 'healer'; workers = 1; beds = 1; bed = 'white'; priority = 7; provides = @{ clinic = 1 }
    mat = @{ floor = 'minecraft:smooth_quartz'; wall = 'minecraft:white_terracotta'; corner = 'minecraft:quartz_pillar'; roof = 'minecraft:spruce_planks'; door = 'minecraft:birch_door'; X = 'minecraft:brewing_stand'; Y = 'minecraft:barrel[facing=up]' }
    extras = @(@(1, 1, 5, 'X'), @(1, 1, 7, 'Y')) }
$buildings['barracks'] = @{ W = 9; D = 9; hall = $true; zone = 'guard'; job = 'guard'; workers = 4; beds = 6; large = 2; bed = 'red'
    mat = (With $stone @{ X = 'minecraft:barrel[facing=up]'; Y = 'minecraft:target' }); extras = @(@(1, 7, 1, 'X'), @(1, 6, 7, 'Y')) }
$buildings['graveyard'] = @{ W = 9; D = 9; zone = 'town'; job = 'undertaker'; workers = 1; priority = 1; provides = @{ graveyard = 1 }
    mat = @{ floor = 'minecraft:mossy_stone_bricks'; wall = 'minecraft:mossy_cobblestone'; corner = 'minecraft:stone_bricks'; roof = 'minecraft:dark_oak_planks'; door = 'minecraft:dark_oak_door'; X = 'minecraft:candle[lit=true]'; Y = 'minecraft:chiseled_stone_bricks' }
    extras = @(@(1, 2, 2, 'Y'), @(1, 2, 4, 'Y'), @(1, 2, 6, 'Y'), @(2, 2, 2, 'X'), @(2, 2, 4, 'X'), @(2, 2, 6, 'X')) }
$buildings['library'] = @{ W = 9; D = 7; zone = 'town'; job = 'scholar'; workers = 2; priority = 1; provides = @{ library = 1 }
    mat = (With $wood @{ X = 'minecraft:bookshelf'; Y = 'minecraft:lectern[facing=south]' })
    extras = @(@(1, 1, 1, 'X'), @(1, 1, 2, 'X'), @(1, 1, 3, 'X'), @(1, 1, 5, 'X'), @(1, 1, 6, 'X'), @(1, 1, 7, 'X'), @(2, 1, 1, 'X'), @(2, 1, 2, 'X'), @(2, 1, 6, 'X'), @(2, 1, 7, 'X'), @(1, 3, 4, 'Y')) }
for ($t = 1; $t -le 3; $t++) {
    $id = if ($t -eq 1) { 'expedition_lodge' } else { "expedition_lodge_$t" }
    $up = if ($t -lt 3) { "tensura_anotherworld:expedition_lodge_$($t + 1)" } else { '' }
    $buildings[$id] = @{ W = 9; D = 9; zone = 'town'; job = 'explorer'; workers = $work[$t - 1]; beds = $beds[$t - 1]; bed = 'cyan'; tier = $t; upgrade = $up; priority = 1
        mat = (With $wood @{ X = 'minecraft:cartography_table'; Y = 'minecraft:barrel[facing=up]' }); extras = @(@(1, 7, 1, 'X'), @(1, 6, 1, 'Y')) }
}

foreach ($id in $buildings.Keys) {
    $json = (New-Building $buildings[$id]) -replace "`r`n", "`n"
    [IO.File]::WriteAllText((Join-Path $dir "$id.json"), $json + "`n", $utf8)
}
Write-Host "Wrote $($buildings.Count) buildings to $dir"
