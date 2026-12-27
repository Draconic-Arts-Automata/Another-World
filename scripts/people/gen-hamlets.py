"""Writes People's hamlets (run from the repo root): one worldgen structure per race, the
structure set that places them, and the biomes each is found in. Houses are drawn in text, floor first, rows north to
south, the door on the south side (houses are turned to face the hamlet's middle); see HouseLayout.java. S marks where
an adult of the household stands, s a child; each house's first adult follows one of the race's trades. With --preview DIR it also draws each building (isometric, flat colours).
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent.parent / "src/main/resources/data/tensura_anotherworld"


def door(block):
    return {"D": f"{block}[half=lower,facing=south,hinge=left]", "d": f"{block}[half=upper,facing=south,hinge=left]"}


def bed(colour):
    return {"H": f"minecraft:{colour}_bed[part=head,facing=north]", "F": f"minecraft:{colour}_bed[part=foot,facing=north]"}


COMMON = {"A": "minecraft:air", "T": "minecraft:lantern[hanging=true]", "t": "minecraft:lantern[hanging=false]",
          "B": "minecraft:barrel[facing=up]", "K": "minecraft:crafting_table"}

# ---- elves: birch cottages under leaf roofs, around a pool with flowers --------------------------------------------
ELF_KEY = {**COMMON, **door("minecraft:birch_door"), **bed("green"), "P": "minecraft:birch_planks", "L": "minecraft:stripped_birch_log[axis=y]",
           "G": "minecraft:glass_pane", "R": "minecraft:oak_leaves[persistent=true]", "W": "minecraft:flowering_azalea_leaves[persistent=true]",
           "M": "minecraft:moss_block", "m": "minecraft:moss_carpet", "w": "minecraft:water", "f": "minecraft:lily_of_the_valley",
           "o": "minecraft:oxeye_daisy", "y": "minecraft:mossy_stone_bricks", "c": "minecraft:mossy_cobblestone_wall"}
ELF_HOUSE = [
    ["         ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", "         "],
    ["         ", " LPPPPPL ", " PHAAAHP ", " PFAAAFP ", " PASASAP ", " PAAsAAP ", " PBAmAKP ", " LPPDPPL ", "         "],
    ["         ", " LPGPGPL ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " LPPdPPL ", "         "],
    ["         ", " LPPPPPL ", " PAAAAAP ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " PAAAAAP ", " LPPPPPL ", "         "],
    ["RRRRRRRRR", "RRRRRRRRR", "RRRRWRRRR", "RRRRRRRRR", "RRWRRRWRR", "RRRRRRRRR", "RRRRWRRRR", "RRRRRRRRR", "RRRRRRRRR"],
    ["         ", " RRRRRRR ", " RRRRRRR ", " RRRWRRR ", " RRRRRRR ", " RRRWRRR ", " RRRRRRR ", " RRRRRRR ", "         "],
    ["         ", "         ", "  RRRRR  ", "  RRRRR  ", "  RRWRR  ", "  RRRRR  ", "  RRRRR  ", "         ", "         "],
    ["         ", "         ", "         ", "   RRR   ", "   RWR   ", "   RRR   ", "         ", "         ", "         "],
]
ELF_LODGE = [   # a longer house: a bigger family
    [" PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", "         "],
    [" LPPPPPL ", " PHAAAHP ", " PFAAAFP ", " PAAAAAP ", " PHASASP ", " PFAAsAP ", " PAAsAAP ", " PBAmAKP ", " LPPDPPL ", "         "],
    [" LPGPGPL ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " LPPdPPL ", "         "],
    [" LPPPPPL ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " LPPPPPL ", "         "],
    ["RRRRRRRRR", "RRRRWRRRR", "RRRRRRRRR", "RRWRRRWRR", "RRRRRRRRR", "RRRRRRRRR", "RRWRRRWRR", "RRRRRRRRR", "RRRRWRRRR", "RRRRRRRRR"],
    [" RRRRRRR ", " RRRRRRR ", " RRRWRRR ", " RRRRRRR ", " RRRRRRR ", " RRRWRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", "         "],
    ["         ", "  RRRRR  ", "  RRRRR  ", "  RRWRR  ", "  RRRRR  ", "  RRWRR  ", "  RRRRR  ", "  RRRRR  ", "         ", "         "],
]
ELF_CENTRE = [
    ["MMMMMMM", "MyyyyyM", "MywwwyM", "MywwwyM", "MywwwyM", "MyyyyyM", "MMMMMMM"],
    ["f o f o", "ocAAAcf", "fAAAAAo", "oAAAAAf", "fAAAAAo", "ocAAAcf", "o f o f"],
    ["       ", " t   t ", "       ", "       ", "       ", " t   t ", "       "],
]

# ---- dwarves: stone houses with a forge corner, around a well -------------------------------------------------------
DWARF_KEY = {**COMMON, **door("minecraft:spruce_door"), **bed("red"), "P": "minecraft:stone_bricks", "L": "minecraft:polished_deepslate",
             "G": "minecraft:iron_bars", "R": "minecraft:deepslate_tiles", "r": "minecraft:deepslate_tile_slab[type=bottom]",
             "O": "minecraft:polished_andesite", "N": "minecraft:anvil[facing=north]", "U": "minecraft:blast_furnace[facing=south]",
             "C": "minecraft:cobblestone", "c": "minecraft:cobblestone_wall", "w": "minecraft:water", "b": "minecraft:stone_brick_slab[type=bottom]",
             "Y": "minecraft:smoker[facing=south]", "Z": "minecraft:campfire[lit=true]"}
DWARF_HOUSE = [
    ["OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO"],
    ["LPPPPPPPL", "PHAAAHUYP", "PFAAAFAAP", "PAASASAAP", "PAAAsAANP", "PBAAAAAKP", "PAAAAAAAP", "LPPPDPPPL"],
    ["LPPGPGPPL", "PAAAAAAAP", "PAAAAAAAP", "GAAAAAAAG", "PAAAAAAAP", "PAAAAAAAP", "PAAAAAAAP", "LPPPdPPPL"],
    ["LPPPPPPPL", "PAAAAAAAP", "PAAATAAAP", "PAAAAAAAP", "PAAAAAAAP", "PAAATAAAP", "PAAAAAAAP", "LPPPPPPPL"],
    ["RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR"],
    ["rrrrrrrrr", "rRRRRRRCr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rrrrrrrrr"],
    ["         ", "       C ", "         ", "         ", "         ", "         ", "         ", "         "],
    ["         ", "       Z ", "         ", "         ", "         ", "         ", "         ", "         "],
]
DWARF_HALL = [   # a bigger family's hall
    ["OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO", "OOOOOOOOO"],
    ["LPPPPPPPL", "PHAHAHAHP", "PFAFAFAFP", "PAAAAAAAP", "PAASASAAP", "PAAsAsAAP", "PUAAAAANP", "PYAAAAAKP", "PBAAAAABP", "LPPPDPPPL"],
    ["LPPGPGPPL", "PAAAAAAAP", "PAAAAAAAP", "GAAAAAAAG", "PAAAAAAAP", "PAAAAAAAP", "GAAAAAAAG", "PAAAAAAAP", "PAAAAAAAP", "LPPPdPPPL"],
    ["LPPPPPPPL", "PAAAAAAAP", "PAAATAAAP", "PAAAAAAAP", "PAAAAAAAP", "PAAAAAAAP", "PAAATAAAP", "PAAAAAAAP", "PAAAAAAAP", "LPPPPPPPL"],
    ["RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR"],
    ["rrrrrrrrr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rRRRRRRRr", "rrrrrrrrr"],
]
DWARF_CENTRE = [
    ["CCCCC", "CCCCC", "CCwCC", "CCCCC", "CCCCC"],
    ["     ", " CCC ", " CAC ", " CCC ", "     "],
    ["     ", " c c ", "     ", " c c ", "     "],
    ["     ", " c c ", "     ", " c c ", "     "],
    ["     ", " bbb ", " bbb ", " bbb ", "     "],
]

# ---- beastfolk: thatched huts around a fire -------------------------------------------------------------------------
BEAST_KEY = {**COMMON, **door("minecraft:spruce_door"), **bed("brown"), "P": "minecraft:spruce_planks", "L": "minecraft:spruce_log[axis=y]",
             "G": "minecraft:spruce_fence", "R": "minecraft:hay_block[axis=y]", "u": "minecraft:brown_carpet", "y": "minecraft:yellow_carpet",
             "C": "minecraft:cobblestone", "Z": "minecraft:campfire[lit=true]", "l": "minecraft:stripped_spruce_log[axis=x]",
             "e": "minecraft:stripped_spruce_log[axis=z]", "h": "minecraft:hay_block[axis=y]"}
BEAST_HUT = [
    ["         ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", "         "],
    ["         ", " LPPPPPL ", " PHAAAHP ", " PFAuAFP ", " PASuSAP ", " PAusuAP ", " PBAuAKP ", " LPPDPPL ", "         "],
    ["         ", " LPGPGPL ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " LPPdPPL ", "         "],
    ["RRRRRRRRR", "RLPPPPPLR", "RPAAAAAPR", "RPAAAAAPR", "RPAATAAPR", "RPAAAAAPR", "RPAAAAAPR", "RLPPPPPLR", "RRRRRRRRR"],
    ["         ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", "         "],
    ["         ", "         ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "         ", "         "],
    ["         ", "         ", "         ", "   RRR   ", "   RRR   ", "   RRR   ", "         ", "         ", "         "],
]
BEAST_LONGHUT = [
    [" PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP "],
    [" LPPPPPL ", " PHAAAHP ", " PFAyAFP ", " PAyyyAP ", " PHSySAP ", " PFysyAP ", " PAAsAAP ", " PBAAAKP ", " LPPDPPL "],
    [" LPGPGPL ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " LPPdPPL "],
    ["RLPPPPPLR", "RPAAAAAPR", "RPAATAAPR", "RPAAAAAPR", "RPAAAAAPR", "RPAAAAAPR", "RPAATAAPR", "RPAAAAAPR", "RLPPPPPLR"],
    [" RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR "],
    ["         ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "         "],
    ["         ", "         ", "   RRR   ", "   RRR   ", "   RRR   ", "   RRR   ", "   RRR   ", "         ", "         "],
]
BEAST_CENTRE = [
    ["CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC"],
    ["h     h", "  lll  ", " e   e ", " e Z e ", " e   e ", "  lll  ", "h     h"],
]

# ---- roofs on two slopes, drawn from the wall top up ----------------------------------------------------------------
def stairs(block):
    """The four ways a roof's stairs climb: v to the south, ^ north, > east, < west."""
    return {c: f"{block}[facing={d},half=bottom,shape=straight]" for c, d in {"v": "south", "^": "north", ">": "east", "<": "west"}.items()}


def turned(layer):
    """A layer mirrored over its diagonal: the ridge runs north to south instead of west to east."""
    swap = str.maketrans("v^", "><")
    return ["".join(row[x] for row in layer).translate(swap) for x in range(len(layer[0]))]


def gabled(top, fill, beams=(), long=False, pad=0):
    """The wall top top with a stair roof over it, one block out on every side: its eaves round the wall top, then each
    course a block in, to a ridge of slabs (r). fill closes the two gable ends, beams are the rows a beam (l)
    crosses to hang the lanterns from, long runs the ridge north to south, pad empty rows stay south of it."""
    if long:
        top = turned(top)
    w, d = len(top[0]), len(top)
    out = []
    for k in range(d // 2 + 1):
        layer = []
        for z in range(d):
            if k == d // 2:
                layer.append("r" * w if z == k else " " * w)
            elif z in (k, d - 1 - k):
                layer.append(("v" if z == k else "^") * w)
            elif z < k or z > d - 1 - k:
                layer.append(" " * w)
            else:
                layer.append(top[z] if k == 0 else " " + fill + "A" * (w - 4) + fill + " ")
        out.append(turned(layer) if long else layer)
    for z in beams:
        out[1][z] = "".join("l" if c == "A" else c for c in out[1][z])
    return [layer + [" " * len(layer[0])] * pad for layer in out]


# ---- goblins: small round huts of mud and thatch, around a fire ------------------------------------------------------
GOBLIN_KEY = {**COMMON, **door("minecraft:spruce_door"), **bed("green"), "P": "minecraft:packed_mud", "L": "minecraft:spruce_log[axis=y]",
              "G": "minecraft:spruce_fence", "R": "tensura:thatch_block[axis=y]", "C": "minecraft:mossy_cobblestone", "M": "minecraft:coarse_dirt",
              "Z": "minecraft:campfire[lit=true]", "l": "minecraft:stripped_spruce_log[axis=x]", "e": "minecraft:stripped_spruce_log[axis=z]"}
GOBLIN_HUT = [
    ["         ", "   CCC   ", "  CMMMC  ", " CMMMMMC ", " CMMMMMC ", " CMMMMMC ", "  CMMMC  ", "   CCC   ", "         "],
    ["         ", "   LPL   ", "  PAAAP  ", " LHAAAHL ", " PFAsAFP ", " LASASAL ", "  PBAKP  ", "   LDL   ", "         "],
    ["         ", "   LPL   ", "  PAAAP  ", " LAAAAAL ", " GAAAAAG ", " LAAAAAL ", "  PAAAP  ", "   LdL   ", "         "],
    ["   RRR   ", "  RLPLR  ", " RPAAAPR ", "RLAAAAALR", "RPAATAAPR", "RLAAAAALR", " RPAAAPR ", "  RLPLR  ", "   RRR   "],
    ["         ", "   RRR   ", "  RRRRR  ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", "  RRRRR  ", "   RRR   ", "         "],
    ["         ", "         ", "   RRR   ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "   RRR   ", "         ", "         "],
    ["         ", "         ", "         ", "   RRR   ", "   RRR   ", "   RRR   ", "         ", "         ", "         "],
    ["         ", "         ", "         ", "         ", "    R    ", "         ", "         ", "         ", "         "],
]
GOBLIN_LONGHUT = [   # goblins have big families
    ["         ", "   CCC   ", "  CMMMC  ", " CMMMMMC ", " CMMMMMC ", " CMMMMMC ", " CMMMMMC ", " CMMMMMC ", "  CMMMC  ", "   CCC   ", "         "],
    ["         ", "   LPL   ", "  PAsAP  ", " LHAAAHL ", " PFAsAFP ", " LHASAHL ", " PFASAFP ", " LAAsAAL ", "  PBAKP  ", "   LDL   ", "         "],
    ["         ", "   LPL   ", "  PAAAP  ", " LAAAAAL ", " GAAAAAG ", " LAAAAAL ", " GAAAAAG ", " LAAAAAL ", "  PAAAP  ", "   LdL   ", "         "],
    ["   RRR   ", "  RLPLR  ", " RPAAAPR ", "RLAAAAALR", "RPAATAAPR", "RLAAAAALR", "RPAATAAPR", "RLAAAAALR", " RPAAAPR ", "  RLPLR  ", "   RRR   "],
    ["         ", "   RRR   ", "  RRRRR  ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", " RRRRRRR ", "  RRRRR  ", "   RRR   ", "         "],
    ["         ", "         ", "   RRR   ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "  RRRRR  ", "   RRR   ", "         ", "         "],
    ["         ", "         ", "         ", "   RRR   ", "   RRR   ", "   RRR   ", "   RRR   ", "   RRR   ", "         ", "         ", "         "],
]
GOBLIN_CENTRE = [
    ["  MMM  ", " MMMMM ", "MMCCCMM", "MMCCCMM", "MMCCCMM", " MMMMM ", "  MMM  "],
    ["  B    ", "  lll G", " e   e ", " e Z e ", " e   e ", "G lll  ", "    B  "],
    ["       ", "      G", "       ", "       ", "       ", "G      ", "       "],
    ["       ", "      t", "       ", "       ", "       ", "t      ", "       "],
]

# ---- orcs: longhouses of dark oak on blackstone, wide open doorways, around a great fire --------------------------
ORC_KEY = {**COMMON, **bed("black"), **stairs("minecraft:dark_oak_stairs"), "r": "minecraft:dark_oak_slab[type=bottom]",
           "P": "minecraft:dark_oak_planks", "L": "minecraft:dark_oak_log[axis=y]", "l": "minecraft:stripped_dark_oak_log[axis=x]",
           "e": "minecraft:stripped_dark_oak_log[axis=z]", "O": "minecraft:polished_blackstone_bricks", "G": "minecraft:dark_oak_fence",
           "C": "minecraft:blackstone", "Z": "minecraft:campfire[lit=true]", "b": "minecraft:bone_block[axis=y]"}
ORC_HOUSE = [
    ["         ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", "         "],
    ["         ", " LOOOOOL ", " OHAAAHO ", " OFAAAFO ", " OASASAO ", " OAAsAAO ", " OBAAAKO ", " LOAAAOL ", "         "],
    ["         ", " LPPPPPL ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " LPAAAPL ", "         "],
    ["         ", " LPPPPPL ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " LPAAAPL ", "         "],
    *gabled(["         ", " LPPPPPL ", " PAAAAAP ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " PAAAAAP ", " LPPPPPL ", "         "], "P", beams=[4], long=True),
]
ORC_LONGHOUSE = [
    ["         ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", " OOOOOOO ", "         "],
    ["         ", " LOOOOOL ", " OHAAAHO ", " OFAAAFO ", " OASASAO ", " OHAsAHO ", " OFAAAFO ", " OAAsAAO ", " OBAAAKO ", " LOAAAOL ", "         "],
    ["         ", " LPPPPPL ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " LPAAAPL ", "         "],
    ["         ", " LPPPPPL ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " LPAAAPL ", "         "],
    *gabled(["         ", " LPPPPPL ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " LPPPPPL ", "         "],
            "P", beams=[3, 7], long=True),
]
ORC_CENTRE = [
    ["CCCCCCC", "COOOOOC", "COOOOOC", "COOOOOC", "COOOOOC", "COOOOOC", "CCCCCCC"],
    ["b     b", "  lll  ", " eCCCe ", " eCZCe ", " eCCCe ", "  lll  ", "b     b"],
    ["b     b", "       ", "       ", "       ", "       ", "       ", "b     b"],
    ["b     b", "       ", "       ", "       ", "       ", "       ", "b     b"],
    ["t     t", "       ", "       ", "       ", "       ", "       ", "t     t"],
]

# ---- lizardmen: mangrove houses on stilts over the marsh, stairs up to the door --------------------------------------
LIZARD_KEY = {**COMMON, **door("minecraft:mangrove_door"), **bed("cyan"), **stairs("minecraft:bamboo_mosaic_stairs"),
              "r": "minecraft:bamboo_mosaic_slab[type=bottom]", "P": "minecraft:mangrove_planks", "L": "minecraft:mangrove_log[axis=y]",
              "l": "minecraft:stripped_mangrove_log[axis=x]", "G": "minecraft:mangrove_fence", "n": "minecraft:mangrove_stairs[facing=north,half=bottom,shape=straight]",
              "M": "minecraft:mud_bricks", "m": "minecraft:packed_mud", "w": "minecraft:water", "p": "minecraft:lily_pad"}
LIZARD_HOUSE = [
    ["         ", " L  L  L ", "         ", "         ", " L  L  L ", "         ", "         ", " L  L  L ", "         ", "   MMM   "],
    ["         ", " L  L  L ", "         ", "         ", " L  L  L ", "         ", "         ", " L  L  L ", "   MMM   ", "   nnn   "],
    ["         ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", "   nnn   ", "         "],
    ["         ", " LPPPPPL ", " PHAAAHP ", " PFAAAFP ", " PASASAP ", " PAAsAAP ", " PBAAAKP ", " LPPDPPL ", "         ", "         "],
    ["         ", " LPGPGPL ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " LGPdPGL ", "         ", "         "],
    *gabled(["         ", " LPPPPPL ", " PAAAAAP ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " PAAAAAP ", " LPPPPPL ", "         "], "P", beams=[4], pad=1),
]
LIZARD_LODGE = [
    ["         ", " L  L  L ", "         ", "         ", "         ", " L  L  L ", "         ", "         ", "         ", " L  L  L ", "         ", "   MMM   "],
    ["         ", " L  L  L ", "         ", "         ", "         ", " L  L  L ", "         ", "         ", "         ", " L  L  L ", "   MMM   ", "   nnn   "],
    ["         ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", " PPPPPPP ", "   nnn   ", "         "],
    ["         ", " LPPPPPL ", " PHAAAHP ", " PFAAAFP ", " PASASAP ", " PHAsAHP ", " PFAAAFP ", " PAAsAAP ", " PBAAAKP ", " LPPDPPL ", "         ", "         "],
    ["         ", " LPGPGPL ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " GAAAAAG ", " PAAAAAP ", " LGPdPGL ", "         ", "         "],
    *gabled(["         ", " LPPPPPL ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " PAATAAP ", " PAAAAAP ", " PAAAAAP ", " PAAAAAP ", " LPPPPPL ", "         "],
            "P", beams=[5], pad=1),
]
LIZARD_CENTRE = [
    [" mmmmm ", "mMMMMMm", "mMwwwMm", "mMwwwMm", "mMwwwMm", "mMMMMMm", " mmmmm "],
    [" G   G ", "       ", "  p    ", "       ", "    p  ", "       ", " G   G "],
    [" t   t ", "       ", "       ", "       ", "       ", "       ", " t   t "],
]

# ---- ogres: white-walled houses with tatami floors and a veranda, around a small garden ----------------------------
OGRE_KEY = {**COMMON, **door("minecraft:cherry_door"), **bed("red"), **stairs("minecraft:deepslate_tile_stairs"),
            "r": "minecraft:deepslate_tile_slab[type=bottom]", "C": "minecraft:polished_andesite", "o": "minecraft:spruce_planks",
            "N": "tensura:tatami_block[facing=up]", "L": "minecraft:dark_oak_log[axis=y]", "W": "minecraft:white_terracotta",
            "G": "minecraft:white_stained_glass_pane", "l": "minecraft:stripped_dark_oak_log[axis=x]", "b": "minecraft:spruce_slab[type=bottom]",
            "g": "minecraft:gravel", "w": "minecraft:water", "c": "minecraft:stone_brick_wall", "E": "minecraft:cherry_log[axis=y]",
            "R": "minecraft:cherry_leaves[persistent=true]", "M": "minecraft:moss_block", "p": "minecraft:pink_petals[facing=north,flower_amount=3]"}
OGRE_HOUSE = [
    ["CCCCCCCCCCC"] * 9 + ["    CCC    "],
    ["ooooooooooo", "oNNNNNNNNNo", "oNNNNNNNNNo", "oNNNNNNNNNo", "oNNNNNNNNNo", "oNNNNNNNNNo", "oNNNNNNNNNo", "oNNNNNNNNNo", "ooooooooooo", "    bbb    "],
    ["           ", " LWWWWWWWL ", " WHAAAAAHW ", " WFAAAAAFW ", " WAASASAAW ", " WAAAsAAAW ", " WBAAAAAKW ", " LWWWDWWWL ", "           ", "           "],
    ["           ", " LWGGWGGWL ", " WAAAAAAAW ", " WAAAAAAAW ", " GAAAAAAAG ", " WAAAAAAAW ", " WAAAAAAAW ", " LGGWdWGGL ", "           ", "           "],
    *gabled(["           ", " LWWWWWWWL ", " WAAAAAAAW ", " WAAAAAAAW ", " WATAAATAW ", " WAAAAAAAW ", " WAAAAAAAW ", " LWWWWWWWL ", "           "], "W",
            beams=[4], pad=1),
]
OGRE_HALL = [
    ["CCCCCCCCCCC"] * 11 + ["    CCC    "],
    ["ooooooooooo", *["oNNNNNNNNNo"] * 9, "ooooooooooo", "    bbb    "],
    ["           ", " LWWWWWWWL ", " WHAHAHAHW ", " WFAFAFAFW ", " WAAAAAAAW ", " WAASASAAW ", " WAAsAsAAW ", " WAAAAAAAW ", " WBAAAAAKW ", " LWWWDWWWL ",
     "           ", "           "],
    ["           ", " LWGGWGGWL ", " WAAAAAAAW ", " WAAAAAAAW ", " GAAAAAAAG ", " GAAAAAAAG ", " GAAAAAAAG ", " WAAAAAAAW ", " WAAAAAAAW ", " LGGWdWGGL ",
     "           ", "           "],
    *gabled(["           ", " LWWWWWWWL ", " WAAAAAAAW ", " WAAAAAAAW ", " WAAAAAAAW ", " WATAAATAW ", " WAAAAAAAW ", " WAAAAAAAW ", " WAAAAAAAW ", " LWWWWWWWL ",
             "           "], "W", beams=[5], pad=1),
]
OGRE_CENTRE = [
    ["CCCCCCC", "CMMMggC", "CMMMggC", "CMMggwC", "CggggwC", "CgggwwC", "CCCCCCC"],
    ["c     c", " ppp   ", " pEp   ", " pp    ", "       ", "       ", "c     c"],
    ["t     t", "       ", "  E    ", "       ", "       ", "       ", "t     t"],
    [" RRR   ", "RRRRR  ", "RRERR  ", "RRRRR  ", " RRR   ", "       ", "       "],
    ["       ", " RRR   ", " RRR   ", " RRR   ", "       ", "       ", "       "],
]

# ---- humans: timber-framed houses under brick roofs, around a well -------------------------------------------------
HUMAN_KEY = {**COMMON, **door("minecraft:oak_door"), **bed("blue"), **stairs("minecraft:brick_stairs"), "r": "minecraft:brick_slab[type=bottom]",
             "C": "minecraft:stone_bricks", "P": "minecraft:oak_planks", "W": "minecraft:white_terracotta", "L": "minecraft:oak_log[axis=y]",
             "l": "minecraft:stripped_oak_log[axis=x]", "G": "minecraft:glass_pane", "k": "minecraft:bookshelf", "Y": "minecraft:furnace[facing=south]",
             "g": "minecraft:gravel", "c": "minecraft:stone_brick_wall", "w": "minecraft:water", "f": "minecraft:oak_fence", "h": "minecraft:hay_block[axis=y]"}
HUMAN_HOUSE = [
    ["         ", " CCCCCCC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CCCCCCC ", "         "],
    ["         ", " LCCCCCL ", " CHAkAHC ", " CFAAAFC ", " CASASAC ", " CAAsAAC ", " CBAAAKC ", " LCCDCCL ", "         "],
    ["         ", " LWGWGWL ", " WAAAAAW ", " WAAAAAW ", " GAAAAAG ", " WAAAAAW ", " WAAAAAW ", " LGWdWGL ", "         "],
    *gabled(["         ", " LWWWWWL ", " WAAAAAW ", " WAAAAAW ", " WAATAAW ", " WAAAAAW ", " WAAAAAW ", " LWWWWWL ", "         "], "W", beams=[4]),
]
HUMAN_FARMHOUSE = [
    ["         ", " CCCCCCC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CPPPPPC ", " CCCCCCC ", "         "],
    ["         ", " LCCCCCL ", " CHAYAHC ", " CFAAAFC ", " CASASAC ", " CHAsAHC ", " CFAAAFC ", " CAAsAAC ", " CBAAAKC ", " LCCDCCL ", "         "],
    ["         ", " LWWWWWL ", " WAAAAAW ", " GAAAAAG ", " WAAAAAW ", " WAAAAAW ", " WAAAAAW ", " GAAAAAG ", " WAAAAAW ", " LGWdWGL ", "         "],
    *gabled(["         ", " LWWWWWL ", " WAAAAAW ", " WAAAAAW ", " WAAAAAW ", " WAATAAW ", " WAAAAAW ", " WAAAAAW ", " WAAAAAW ", " LWWWWWL ", "         "],
            "W", beams=[5]),
]
HUMAN_CENTRE = [
    ["ggggggg", "gCCCCCg", "gCCCCCg", "gCCwCCg", "gCCCCCg", "gCCCCCg", "ggggggg"],
    ["h     h", "       ", "  CCC  ", "  CAC  ", "  CCC  ", "       ", "h     B"],
    ["       ", "       ", "  f f  ", "       ", "  f f  ", "       ", "       "],
    ["       ", "       ", "  f f  ", "       ", "  f f  ", "       ", "       "],
    ["       ", "       ", "  rrr  ", "  rrr  ", "  rrr  ", "       ", "       "],
]

HAMLETS = {
    "elf": dict(key=ELF_KEY, centre=ELF_CENTRE, houses=[ELF_HOUSE, ELF_HOUSE, ELF_LODGE], count=(3, 5), radius=13,
                biomes=["#minecraft:is_forest"], trades=["librarian", "cleric", "fletcher", "cartographer"]),
    "dwarf": dict(key=DWARF_KEY, centre=DWARF_CENTRE, houses=[DWARF_HOUSE, DWARF_HOUSE, DWARF_HALL], count=(3, 5), radius=12,
                  biomes=["minecraft:meadow", "minecraft:windswept_hills", "minecraft:windswept_gravelly_hills", "minecraft:windswept_forest",
                          "minecraft:grove", "minecraft:snowy_plains"], trades=["armorer", "weaponsmith", "toolsmith", "mason"]),
    "beastfolk": dict(key=BEAST_KEY, centre=BEAST_CENTRE, houses=[BEAST_HUT, BEAST_HUT, BEAST_LONGHUT], count=(3, 6), radius=12,
                      biomes=["#minecraft:is_savanna", "#minecraft:is_taiga", "minecraft:plains", "minecraft:sunflower_plains"],
                      trades=["farmer", "butcher", "leatherworker", "shepherd", "fisherman"]),
    "goblin": dict(key=GOBLIN_KEY, centre=GOBLIN_CENTRE, houses=[GOBLIN_HUT, GOBLIN_HUT, GOBLIN_LONGHUT], count=(4, 6), radius=12,
                   biomes=["minecraft:forest", "minecraft:birch_forest", "minecraft:windswept_forest", "#minecraft:is_jungle"],
                   trades=["leatherworker", "fletcher", "farmer", "butcher"]),
    "orc": dict(key=ORC_KEY, centre=ORC_CENTRE, houses=[ORC_HOUSE, ORC_HOUSE, ORC_LONGHOUSE], count=(3, 5), radius=13,
                biomes=["#minecraft:is_badlands", "minecraft:savanna_plateau", "minecraft:windswept_savanna", "minecraft:stony_peaks"],
                trades=["farmer", "butcher", "weaponsmith", "mason"]),
    "lizardman": dict(key=LIZARD_KEY, centre=LIZARD_CENTRE, houses=[LIZARD_HOUSE, LIZARD_HOUSE, LIZARD_LODGE], count=(3, 5), radius=13,
                      biomes=["minecraft:swamp", "minecraft:mangrove_swamp"], trades=["fisherman", "fletcher", "weaponsmith", "leatherworker"]),
    "ogre": dict(key=OGRE_KEY, centre=OGRE_CENTRE, houses=[OGRE_HOUSE, OGRE_HOUSE, OGRE_HALL], count=(3, 4), radius=14,
                 biomes=["minecraft:cherry_grove", "minecraft:dark_forest", "minecraft:bamboo_jungle", "minecraft:old_growth_pine_taiga"],
                 trades=["weaponsmith", "armorer", "shepherd", "toolsmith"]),
    "human": dict(key=HUMAN_KEY, centre=HUMAN_CENTRE, houses=[HUMAN_HOUSE, HUMAN_HOUSE, HUMAN_FARMHOUSE], count=(3, 6), radius=13,
                  biomes=["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:flower_forest"],
                  trades=["farmer", "librarian", "mason", "shepherd", "toolsmith"]),
}


def layout(key, layers):
    """The layout with only the key entries it uses; checks the drawing."""
    used = {c for layer in layers for row in layer for c in row} - {" ", "S", "s"}
    width, depth = len(layers[0][0]), len(layers[0])
    for y, layer in enumerate(layers):
        assert len(layer) == depth, f"layer {y}: {len(layer)} rows, not {depth}"
        for row in layer:
            assert len(row) == width, f"layer {y}: row '{row}' is not {width} wide"
    missing = used - set(key)
    assert not missing, f"no block for {missing}"
    return {"key": {c: key[c] for c in sorted(used)}, "layers": layers}


def write(path, data, indent=1):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=indent) + "\n", encoding="utf-8", newline="\n")


# ---- preview: an isometric drawing of each building, blocks in flat colours (for checking without a client) ------

COLOURS = {"birch_planks": (216, 201, 140), "stripped_birch_log": (196, 176, 118), "glass_pane": (170, 210, 230), "oak_leaves": (70, 130, 50),
           "flowering_azalea_leaves": (110, 150, 80), "moss_block": (90, 120, 50), "moss_carpet": (90, 120, 50), "water": (60, 90, 200),
           "mossy_stone_bricks": (110, 120, 100), "mossy_cobblestone_wall": (100, 115, 95), "stone_bricks": (125, 125, 125),
           "polished_deepslate": (70, 70, 75), "iron_bars": (150, 150, 150), "deepslate_tiles": (55, 55, 60), "deepslate_tile_slab": (60, 60, 65),
           "polished_andesite": (135, 138, 136), "cobblestone": (115, 115, 115), "cobblestone_wall": (115, 115, 115),
           "stone_brick_slab": (125, 125, 125), "campfire": (230, 140, 40), "spruce_planks": (110, 80, 50), "spruce_log": (75, 55, 35),
           "spruce_fence": (110, 80, 50), "hay_block": (200, 170, 40), "stripped_spruce_log": (120, 90, 55), "lantern": (240, 200, 90),
           "barrel": (120, 85, 50), "crafting_table": (140, 100, 60), "anvil": (60, 60, 60), "blast_furnace": (90, 90, 95), "smoker": (100, 90, 80),
           "birch_door": (220, 210, 160), "spruce_door": (100, 75, 45), "green_bed": (80, 140, 60), "red_bed": (170, 40, 40),
           "brown_bed": (120, 80, 50), "brown_carpet": (120, 80, 50), "yellow_carpet": (230, 200, 60), "lily_of_the_valley": (240, 240, 240),
           "oxeye_daisy": (240, 240, 200), "packed_mud": (142, 106, 80), "thatch_block": (178, 148, 84), "mossy_cobblestone": (100, 115, 95),
           "coarse_dirt": (119, 85, 59), "dark_oak_planks": (67, 43, 20), "dark_oak_log": (52, 38, 24), "stripped_dark_oak_log": (97, 77, 50),
           "dark_oak_stairs": (72, 47, 23), "dark_oak_slab": (72, 47, 23), "dark_oak_fence": (67, 43, 20), "polished_blackstone_bricks": (54, 49, 57),
           "blackstone": (42, 36, 41), "bone_block": (229, 225, 207), "black_bed": (35, 35, 40), "bamboo_mosaic_stairs": (190, 170, 78),
           "bamboo_mosaic_slab": (190, 170, 78), "mangrove_planks": (117, 54, 48), "mangrove_log": (84, 66, 41), "stripped_mangrove_log": (120, 54, 48),
           "mangrove_fence": (117, 54, 48), "mangrove_stairs": (117, 54, 48), "mangrove_door": (113, 48, 47), "mud_bricks": (137, 104, 79),
           "lily_pad": (50, 120, 40), "cyan_bed": (30, 140, 150), "deepslate_tile_stairs": (58, 58, 63), "tatami_block": (170, 175, 100),
           "white_terracotta": (210, 178, 161), "white_stained_glass_pane": (240, 240, 240), "spruce_slab": (110, 80, 50), "gravel": (130, 127, 126),
           "stone_brick_wall": (125, 125, 125), "cherry_door": (225, 175, 170), "cherry_log": (60, 35, 45), "cherry_leaves": (235, 170, 200),
           "pink_petals": (240, 175, 205), "brick_stairs": (150, 97, 83), "brick_slab": (150, 97, 83), "oak_planks": (162, 130, 78),
           "oak_log": (109, 85, 50), "stripped_oak_log": (177, 144, 86), "oak_fence": (162, 130, 78), "bookshelf": (130, 100, 60),
           "furnace": (110, 110, 110), "blue_bed": (50, 60, 160), "oak_door": (150, 115, 70)}


def png(path, w, h, px):
    import struct
    import zlib
    raw = b"".join(b"\x00" + bytes(c for p in px[y * w:(y + 1) * w] for c in (*p, 255)) for y in range(h))
    def chunk(k, d):
        return struct.pack(">I", len(d)) + k + d + struct.pack(">I", zlib.crc32(k + d) & 0xFFFFFFFF)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def preview(key, layers, path, s=10):
    """Isometric, from the south-east (the door side, south, faces down-left); far blocks first."""
    blocks = []
    for y, layer in enumerate(layers):
        for z, row in enumerate(layer):
            for x, c in enumerate(row):
                if c in " Ss" or key.get(c) in (None, "minecraft:air"):
                    continue
                name = key[c].split("[")[0].split(":")[1]
                blocks.append((x, y, z, COLOURS.get(name, (255, 0, 255)), any(t in name for t in ("slab", "carpet", "petals", "lily_pad"))))
    w, d, h = len(layers[0][0]), len(layers[0]), len(layers)
    W, H = (w + d) * s + 2 * s, (w + d) * s // 2 + h * s + 2 * s
    px = [(200, 210, 220)] * (W * H)
    ox, oy = d * s + s, h * s + s

    def poly(pts, col):
        xs, ys = [p[0] for p in pts], [p[1] for p in pts]
        for yy in range(int(min(ys)), int(max(ys)) + 1):
            for xx in range(int(min(xs)), int(max(xs)) + 1):
                inside, sign = True, 0
                for i in range(len(pts)):
                    (ax, ay), (bx, by) = pts[i], pts[(i + 1) % len(pts)]
                    cr = (bx - ax) * (yy + 0.5 - ay) - (by - ay) * (xx + 0.5 - ax)
                    sg = (cr > 0) - (cr < 0)
                    if sg and sign and sg != sign:
                        inside = False
                        break
                    sign = sign or sg
                if inside and 0 <= xx < W and 0 <= yy < H:
                    px[yy * W + xx] = col

    def iso(x, y, z):
        return ox + (x - z) * s, oy + (x + z) * s / 2 - y * s

    for x, y, z, col, thin in sorted(blocks, key=lambda b: (b[0] + b[2], b[1])):
        top = y + (0.5 if thin else 1)
        dim = [tuple(int(c * k) for c in col) for k in (0.75, 0.6)]
        poly([iso(x, top, z), iso(x + 1, top, z), iso(x + 1, top, z + 1), iso(x, top, z + 1)], col)                  # top
        poly([iso(x, top, z + 1), iso(x + 1, top, z + 1), iso(x + 1, y, z + 1), iso(x, y, z + 1)], dim[0])          # south
        poly([iso(x + 1, top, z), iso(x + 1, top, z + 1), iso(x + 1, y, z + 1), iso(x + 1, y, z)], dim[1])           # east
    path.parent.mkdir(parents=True, exist_ok=True)
    png(path, W, H, px)


def main():
    for race, h in HAMLETS.items():
        lo, hi = h["count"]
        write(ROOT / f"worldgen/structure/hamlet_{race}.json", {
            "type": "tensura_anotherworld:hamlet", "biomes": f"#tensura_anotherworld:has_structure/hamlet_{race}", "step": "surface_structures",
            "terrain_adaptation": "beard_thin", "spawn_overrides": {}, "race": f"tensura_anotherworld:{race}",
            "centre": layout(h["key"], h["centre"]), "houses": [layout(h["key"], x) for x in h["houses"]],
            "count": {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}, "radius": h["radius"],
            "professions": [f"minecraft:{x}" for x in h["trades"]]})
        write(ROOT / f"tags/worldgen/biome/has_structure/hamlet_{race}.json", {"values": h["biomes"]}, 2)
    # every hamlet, for the 'visited a hamlet' advancement
    write(ROOT / "tags/worldgen/structure/hamlets.json", {"values": [f"tensura_anotherworld:hamlet_{r}" for r in HAMLETS]})
    # rarer than villages (34 apart, 8 between); one hamlet a placement, whichever race the biome suits
    write(ROOT / "worldgen/structure_set/hamlets.json", {
        "structures": [{"structure": f"tensura_anotherworld:hamlet_{r}", "weight": 1} for r in HAMLETS],
        "placement": {"type": "minecraft:random_spread", "spacing": 40, "separation": 12, "salt": 1749261}})
    print(f"{len(HAMLETS)} hamlets")
    if len(sys.argv) > 2 and sys.argv[1] == "--preview":
        out = pathlib.Path(sys.argv[2])
        for race, h in HAMLETS.items():
            for i, layers in enumerate([h["centre"]] + h["houses"]):
                preview(h["key"], layers, out / f"{race}-{'centre' if i == 0 else i}.png")
        print(f"previews in {out}")


if __name__ == "__main__":
    main()
