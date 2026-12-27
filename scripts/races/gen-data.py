"""Writes the Races mod's data and assets: race names and tags, items and blocks, the Spirit World (dimension, regions,
terrain, features, structures), the Dwelling of the Elementals and elemental shrines, the new races' settlements (on
the People mod's hamlets) and bodies (Forms), creature variants and the elemental players' aura. The creatures' bodies are voxel
sculpts built by scripts/races/bodykit.py. Block and item textures are
hand-drawn pixel art (scripts/art, sprites.py) and never written here.

Run from anywhere: python scripts/gen-data.py. Reads vanilla's floating-islands terrain from the Minecraft 1.21.1 jar
in the Gradle cache. Every race in RaceLines.java must have a name and description here (checked).
"""
import gzip
import json
import math
import pathlib
import re
import struct
import zipfile
import zlib

ROOT = pathlib.Path(__file__).resolve().parent.parent.parent
RES = ROOT / "src/main/resources"
DATA = RES / "data/tensura_anotherworld"
ASSETS = RES / "assets/tensura_anotherworld"
NS = "tensura_anotherworld"
DATA_VERSION = 3955                                    # Minecraft 1.21.1 (structure files)
MC_JAR = pathlib.Path.home() / ".gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar"
ELEMENTS = ["flame", "water", "wind", "earth", "space", "light", "darkness"]
ELEMENT_NAMES = {"flame": "Flame", "water": "Water", "wind": "Wind", "earth": "Earth", "space": "Space", "light": "Light",
                 "darkness": "Darkness"}
ELEMENT_COLOURS = {"flame": "#FF6A2A", "water": "#3D8BFF", "wind": "#7DE8A0", "earth": "#B38A4E", "space": "#D36BFF",
                   "light": "#FFF3A8", "darkness": "#5B2C8F"}

# ---- races: names and descriptions -----------------------------------------------------------------------------------
RACES = {
    "lesser_elemental": ("Lesser Elemental", "A spirit newly formed in the Spirit World, embodying the element of the land it formed on. A spiritual body: untouched by mind control, open to spirit-damaging attacks, and at home only where the world is spiritual."),
    "medium_elemental": ("Medium Elemental", "An elemental grown strong enough to take shape at will and fly. It may stay a spirit, or incarnate into a vessel and become a fairy - a pixie, or a dryad in a Dryas tree."),
    "greater_elemental": ("Greater Elemental", "A great spirit of its element, its body nearly beyond harm by that element, its magic the element itself."),
    "elemental_lord": ("Elemental Lord", "One of the great powers of the Spirit World, a demon-lord-class spirit holding dominion over its element."),
    "pixie": ("Pixie", "An elemental incarnated into a vessel - a tiny winged fairy, Ramiris's kind: quick, charming, full of mischief and far stronger in magic than its size."),
    "fairy_noble": ("Fairy Noble", "A pixie grown into a power among fairies, its charm and magic hard to stand against."),
    "fairy_queen": ("Fairy Queen", "A queen of the fairies, a demon-lord-class power whose barriers and presence fill the air around her."),
    "dryad": ("Dryad", "An elemental that took a Dryas tree as its body: immortal, healing, and strongest in its own grove, which it rarely leaves."),
    "elder_dryad": ("Elder Dryad", "A dryad of long years, whose grove grows around it and whose body mends almost as fast as it is hurt."),
    "dryad_sovereign": ("Dryad Sovereign", "The sovereign of the great forests, the earth itself at its command."),
    "beetle_insectar": ("Insectar (Beetle)", "A demi-spiritual majin from another universe, a humanoid insect in a metal-infused shell. The beetle kind is armoured and immovable. Born for combat, hard for magic to touch, and the natural counter to daemons."),
    "mantis_insectar": ("Insectar (Mantis)", "A demi-spiritual majin from another universe, a humanoid insect in a metal-infused shell. The mantis kind strikes fast and hard. Born for combat, hard for magic to touch, and the natural counter to daemons."),
    "wasp_insectar": ("Insectar (Wasp)", "A demi-spiritual majin from another universe, a humanoid insect in a metal-infused shell. The wasp kind glides on its wings and stings with poison. Born for combat, hard for magic to touch, and the natural counter to daemons."),
    "ant_insectar": ("Insectar (Ant)", "A demi-spiritual majin from another universe, a humanoid insect in a metal-infused shell. The ant kind is strong past its size and speaks mind to mind. Born for combat, hard for magic to touch, and the natural counter to daemons."),
    "greater_beetle_insectar": ("Greater Insectar (Beetle)", "A beetle insectar grown into a living fortress."),
    "greater_mantis_insectar": ("Greater Insectar (Mantis)", "A mantis insectar whose blades few eyes can follow."),
    "greater_wasp_insectar": ("Greater Insectar (Wasp)", "A wasp insectar whose sting paralyses."),
    "greater_ant_insectar": ("Greater Insectar (Ant)", "An ant insectar with a body like steel."),
    "insect_queen": ("Insect Queen", "The rare breed of insectar that creates insects en masse: a queen raises a brood of insect soldiers that fight for her (the race ability)."),
    "insect_lord": ("Insect Lord", "The strongest of the insectars, reaching demon-lord power."),
    "kobold": ("Kobold", "Small furry demi-humans, degenerated lycanthropes like orcs and rabbitfolk: clever but weak fighters, the nomadic merchants of the demon lords' lands."),
    "high_kobold": ("High Kobold", "A kobold turning back toward the lycanthrope it came from - stronger, and on the way to becoming a Beast Lord."),
    "dragonoid": ("Dragonoid", "A being of a True Dragon's power: a dragonewt or a saint who took that power into themselves. Milim alone was ever born one."),
    "true_dragonoid": ("True Dragonoid", "A dragonoid awakened: a power to stand beside the True Dragons."),
    "high_human": ("High Human", "A human whose body and spirit have outgrown the common kind, between a mortal and an Enlightened Human."),
    "high_elf": ("High Elf", "An elf of deep magic, between a mortal elf and an Enlightened Elf."),
    "high_dwarf": ("High Dwarf", "A dwarf of great strength and craft, between a mortal dwarf and an Enlightened Dwarf."),
    "high_merfolk": ("High Merfolk", "A merfolk at home in any water, between a mortal merfolk and an Enlightened Merfolk."),
    "goblin_lord": ("Goblin Lord", "A hobgoblin risen to lead its kind, between a Hobgoblin and an Enlightened Hobgoblin."),
    "high_harpy": ("High Harpy", "A harpy of the high winds, between a mortal harpy and a Harpy Queen."),
    "greater_giant": ("Greater Giant", "A giant grown greater, between a giant and an Ancient Giant."),
    "greater_wight": ("Greater Wight", "A wight whose hold on death has deepened, between a wight and a Wight King."),
    "greater_dragonewt": ("Greater Dragonewt", "A dragonewt nearer its draconic blood, between a Dragonewt and a True Dragonewt."),
    "wolf_lycanthrope": ("Wolf Lycanthrope", "A beastfolk true to the wolf in it: fast, keen-sensed, tireless. On the way to Beast Lord."),
    "tiger_lycanthrope": ("Tiger Lycanthrope", "A beastfolk true to the tiger in it: a hunter's strength. On the way to Beast Lord."),
    "bear_lycanthrope": ("Bear Lycanthrope", "A beastfolk true to the bear in it: huge, hard to stop. On the way to Beast Lord."),
    "rabbit_lycanthrope": ("Rabbit Lycanthrope", "A beastfolk true to the rabbit in it: the quickest of them, ears that miss nothing. On the way to Beast Lord."),
}

# what the race ability key does (KeyPowers.java; numbers in data/.../races/ability): name, sentence for the description
ABILITY_NAMES = {"scent": "Keen Nose", "shell": "Closed Shell", "lunge": "Scythe Lunge", "wing_burst": "Wing Burst", "rally": "Colony's Call",
                 "pressure": "Lord's Presence", "roots": "Grasping Roots", "howl": "Pack Howl", "pounce": "Pounce", "slam": "Ground Slam",
                 "leap": "Great Leap", "drift": "Drift"}
KEY = " Race ability: "
ABILITY_TEXT = {
    "flight": "fly, and land again.",
    "scent": "Keen Nose - creatures near show through walls, and you run faster for a while.",
    "shell": "Closed Shell - little harm gets through for a few seconds, but you walk slowly.",
    "lunge": "Scythe Lunge - dash where you look and cut everything on the way.",
    "wing_burst": "Wing Burst - a beat of the wings throws you up into a glide.",
    "rally": "Colony's Call - you and your allies near hit harder and dig faster for a while.",
    "pressure": "Lord's Presence - every foe near is struck, weakened and thrown back.",
    "roots": "Grasping Roots - roots hold every foe near and mend you; they reach twice as far among Dryas trees.",
    "howl": "Pack Howl - you and your allies near run faster and bite harder, and foes near show.",
    "pounce": "Pounce - leap where you look and hold down the first creature you strike.",
    "slam": "Ground Slam - strike the ground: foes near are hurt, slowed and thrown back.",
    "leap": "Great Leap - jump high and far, and land unhurt.",
    "drift": "Drift - rise a little off the ground and float slowly down.",
}
ABILITIES = {
    "flight": ["medium_elemental", "greater_elemental", "elemental_lord", "pixie", "fairy_noble", "fairy_queen", "dragonoid", "true_dragonoid"],
    "roots": ["dryad", "elder_dryad", "dryad_sovereign"],
    "shell": ["beetle_insectar", "greater_beetle_insectar"], "lunge": ["mantis_insectar", "greater_mantis_insectar"],
    "wing_burst": ["wasp_insectar", "greater_wasp_insectar"], "rally": ["ant_insectar", "greater_ant_insectar"],
    "drift": ["lesser_elemental"], "pressure": ["insect_lord"], "scent": ["kobold", "high_kobold"],
    "howl": ["wolf_lycanthrope"], "pounce": ["tiger_lycanthrope"], "slam": ["bear_lycanthrope"], "leap": ["rabbit_lycanthrope"],
}
ABILITY_OF = {race: ability for ability, races in ABILITIES.items() for race in races}

# race tags (our races added to Tensura's)
TENSURA_RACE_TAGS = {
    "spiritual": ["lesser_elemental", "medium_elemental", "greater_elemental", "elemental_lord", "fairy_queen", "dryad_sovereign",
                  "insect_lord", "dragonoid", "true_dragonoid"],
    "divine": ["true_dragonoid"],
    "beastfolk": ["wolf_lycanthrope", "tiger_lycanthrope", "bear_lycanthrope", "rabbit_lycanthrope"],
    "human_like": ["high_human", "high_elf", "high_dwarf", "high_merfolk", "wolf_lycanthrope", "tiger_lycanthrope", "bear_lycanthrope",
                   "rabbit_lycanthrope"],
    "can_breath_water": ["high_merfolk"],
    "need_moist": ["high_merfolk"],
    "can_glide": ["high_harpy", "greater_dragonewt", "wasp_insectar", "greater_wasp_insectar", "insect_queen"],
    "cold_blooded": ["greater_dragonewt", "beetle_insectar", "mantis_insectar", "wasp_insectar", "ant_insectar", "greater_beetle_insectar",
                     "greater_mantis_insectar", "greater_wasp_insectar", "greater_ant_insectar", "insect_queen"],
    "undead": ["greater_wight"],
    "necromancer": ["greater_wight"],
}

# Forms: which body each race is drawn as (absent: the player model)
FORMS = {
    "kobold": (["kobold"], "tensura_anotherworld:kobold", "tensura_anotherworld:human", []),
    "high_kobold": (["high_kobold"], "tensura_anotherworld:high_kobold", "tensura_anotherworld:human", []),
    "pixie": (["pixie"], "tensura_anotherworld:pixie", "tensura_anotherworld:human", ["fly"]),
    "fairy_noble": (["fairy_noble"], "tensura_anotherworld:fairy_noble", "tensura_anotherworld:human", ["fly"]),
    "fairy_queen": (["fairy_queen"], "tensura_anotherworld:fairy_queen", "tensura_anotherworld:human", ["fly"]),
    "dryad": (["dryad"], "tensura_anotherworld:dryad", "tensura_anotherworld:human", []),
    "elder_dryad": (["elder_dryad"], "tensura_anotherworld:elder_dryad", "tensura_anotherworld:human", []),
    "dryad_sovereign": (["dryad_sovereign"], "tensura_anotherworld:dryad_sovereign", "tensura_anotherworld:human", []),
    "beetle_insectar": (["beetle_insectar"], "tensura_anotherworld:beetle_insectar", "tensura_anotherworld:human", []),
    "greater_beetle_insectar": (["greater_beetle_insectar"], "tensura_anotherworld:greater_beetle_insectar", "tensura_anotherworld:human", []),
    "mantis_insectar": (["mantis_insectar"], "tensura_anotherworld:mantis_insectar", "tensura_anotherworld:human", []),
    "greater_mantis_insectar": (["greater_mantis_insectar"], "tensura_anotherworld:greater_mantis_insectar", "tensura_anotherworld:human", []),
    "wasp_insectar": (["wasp_insectar"], "tensura_anotherworld:wasp_insectar", "tensura_anotherworld:human", []),
    "greater_wasp_insectar": (["greater_wasp_insectar"], "tensura_anotherworld:greater_wasp_insectar", "tensura_anotherworld:human", []),
    "ant_insectar": (["ant_insectar"], "tensura_anotherworld:ant_insectar", "tensura_anotherworld:human", []),
    "greater_ant_insectar": (["greater_ant_insectar"], "tensura_anotherworld:greater_ant_insectar", "tensura_anotherworld:human", []),
    "insect_queen": (["insect_queen"], "tensura_anotherworld:insect_queen", "tensura_anotherworld:human", ["fly"]),
    "insect_lord": (["insect_lord"], "tensura_anotherworld:insect_lord", "tensura_anotherworld:human", []),
}
# our stages of Tensura's lines drawn as Tensura's own forms
FORMS_TENSURA = {"goblin_lord": ("tensura_anotherworld:goblin", "tensura_anotherworld:human"), "greater_dragonewt": ("tensura_anotherworld:lizardman", "tensura_anotherworld:human")}

ITEMS = {
    "spirit_stone": "Spirit Stone",
    "fairy_vessel": "Fairy Vessel",
    "dryas_heartwood": "Dryas Heartwood",
    "royal_jelly": "Royal Jelly",
    "true_dragon_factor": "True Dragon Factor",
    "elemental_lord_core": "Elemental Lord Core",
    "element_core_light": "Element Core (Light)",
    "element_core_darkness": "Element Core (Darkness)",
}
BLOCKS = {
    "spirit_rock": "Spirit Rock",
    "spirit_stone_ore": "Spirit Stone Ore",
    "dryas_log": "Dryas Log",
    "dryas_leaves": "Dryas Leaves",
    "dryas_sapling": "Dryas Sapling",
    "spirit_gate": "Spirit Gate",
    "lord_altar": "Elemental Lord's Altar",
    "elemental_shrine": "Elemental Shrine",
}
BODY_NAMES = {"kobold": "Kobold", "high_kobold": "High Kobold", "pixie": "Pixie", "fairy_noble": "Fairy Noble", "fairy_queen": "Fairy Queen",
              "dryad": "Dryad", "elder_dryad": "Elder Dryad", "dryad_sovereign": "Dryad Sovereign", "insect_queen": "Insect Queen",
              "insect_lord": "Insect Lord", **{f"{g}{k}_insectar": f"{g.replace('_', ' ').title()}{k.title()} Insectar"
                                               for g in ("", "greater_") for k in ("beetle", "mantis", "wasp", "ant")}}

LANG = {
    "itemGroup.tensura_anotherworld": "Tensura: Another World",
    "entity.tensura_anotherworld.elemental": "Elemental",
    "entity.tensura_anotherworld.elemental.1": "Lesser %s Elemental",
    "entity.tensura_anotherworld.elemental.2": "Medium %s Elemental",
    "entity.tensura_anotherworld.elemental.3": "Greater %s Elemental",
    "entity.tensura_anotherworld.elemental.4": "%s Elemental Lord",
    "entity.tensura_anotherworld.elemental_lord": "Elemental Lord",
    "entity.tensura_anotherworld.elemental_lord.of": "Elemental Lord of %s",
    "entity.tensura_anotherworld.insect_soldier": "Insect Soldier",
    "message.tensura_anotherworld.element": "You have formed as an elemental of %s.",
    "message.tensura_anotherworld.gate_opening": "The gate is opening...",
    "message.tensura_anotherworld.gate_left": "You stepped away, and the gate closed.",
    "message.tensura_anotherworld.gate_failed": "The gate did not open. Try it again.",
    "message.tensura_anotherworld.gate_refused": "The gate does not open for a body of flesh: only a spiritual body passes into the Spirit World.",
    "message.tensura_anotherworld.brood_resting": "Your brood is not ready yet (%s s).",
    "message.tensura_anotherworld.ability_resting": "%s is not ready yet (%s s).",
    "item.tensura_anotherworld.element_core_light.desc": "Use: mends you and allies nearby, burns the undead. Not spent.",
    "item.tensura_anotherworld.element_core_darkness.desc": "Use: hides you, and what hunts you loses the trail. Not spent.",
    "tensura_anotherworld.configuration.lords": "Elemental Lords",
    "message.tensura_anotherworld.contract.offer": "%s lowers its guard: it would dwell in you. Give it an %s within %s seconds to form a contract, or strike to refuse.",
    "message.tensura_anotherworld.contract.lapsed": "%s takes your silence for a no.",
    "message.tensura_anotherworld.contract.formed": "Contract formed. The Elemental Lord of %s dwells in you.",
    "message.tensura_anotherworld.contract.released": "Your contract with the Elemental Lord of %s has ended.",
    "message.tensura_anotherworld.contract.none": "You have no contract with a lord of that element.",
    "tensura_anotherworld.configuration.lords.max_contracts": "Contracts per Player",
    "tensura_anotherworld.configuration.lords.contract_at": "Contract Offered at Health",
    "tensura_anotherworld.configuration.lords.contract_wait": "Contract Offer (Seconds)",
    "tensura_anotherworld.configuration.lords.contract_magicule": "Magicules per Contract",
    "message.tensura_anotherworld.caravan": "A kobold caravan is passing. Its trader has wares from far off.",
    "entity.tensura_anotherworld.caravan_kobold": "Caravan Kobold",
    "tensura_anotherworld.configuration.caravans": "Caravans",
    "tensura_anotherworld.configuration.caravans.most": "Most Caravans",
    "tensura_anotherworld.configuration.caravans.range": "Longest Leg (Blocks)",
    "tensura_anotherworld.configuration.caravans.speed": "Speed Out of Sight",
    "tensura_anotherworld.configuration.caravans.rest": "Rest at a Settlement (Minutes)",
    "tensura_anotherworld.configuration.lords.core_rest": "Core Rest (Seconds)",
    "variant.tensura_anotherworld.elite": "Elite %s",
    "variant.tensura_anotherworld.champion": "Champion %s",
}

# Tensura's creatures that come in variants (bosses, named people, daemons and body parts don't)
VARIANT_CREATURES = ["aqua_frog", "armorsaurus", "army_wasp", "barghest", "basilisk", "beast_gnome", "black_spider", "blade_tiger", "cattledeer",
                     "direwolf", "dragon_peacock", "evil_centipede", "feathered_serpent", "giant_ant", "giant_bat", "giant_bear", "giant_cod",
                     "giant_salmon", "goblin", "hell_caterpillar", "hell_moth", "horned_bear", "horned_rabbit", "hound_dog", "hover_lizard",
                     "knight_spider", "landfish", "leech_lizard", "lizardman", "megalodon", "metal_slime", "one_eyed_owl", "orc", "pegacorn",
                     "pegasus", "phantaspore", "salamander", "skeleton", "slime", "spear_toro", "tempest_serpent", "unicorn", "winged_cat",
                     "zombie"]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1, ensure_ascii=True) + "\n", encoding="utf-8", newline="\n")


def check_races():
    java = (ROOT / "src/main/java/nz/co/draconicartsautomata/tensura_anotherworld/races/race/RaceLines.java").read_text(encoding="utf-8")
    ids = set(re.findall(r'(?:spec|start)\("' + NS + r':([a-z_]+)"', java))
    for kind in ("beetle", "mantis", "wasp", "ant"):
        ids |= {f"{kind}_insectar", f"greater_{kind}_insectar"}
    ids |= {f"{a}_lycanthrope" for a in ("wolf", "tiger", "bear", "rabbit")}
    ids |= set(re.findall(r'between\("' + NS + r':([a-z_]+)"', java))
    missing, extra = ids - RACES.keys(), RACES.keys() - ids
    assert not missing and not extra, f"races without names: {sorted(missing)}; names without races: {sorted(extra)}"


# ---- data: tags, forms, recipes, loot ------------------------------------------------------------------------------

def item_loot(block, drop=None):
    return {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                                                  "entries": [{"type": "minecraft:item", "name": drop or f"{NS}:{block}"}]}]}


def tags_and_forms():
    for tag, races in TENSURA_RACE_TAGS.items():
        write(RES / f"data/tensura/tags/manascore_race/races/{tag}.json", {"replace": False, "values": [f"{NS}:{r}" for r in races]})
    write(RES / "data/tensura/tags/entity_type/spiritual.json", {"replace": False, "values": [f"{NS}:elemental", f"{NS}:elemental_lord"]})
    write(DATA / "tags/entity_type/has_variants.json", {"values": [{"id": f"tensura:{c}", "required": False} for c in VARIANT_CREATURES]})
    for name, (races, form, human, abilities) in FORMS.items():
        body = {"entity": form}
        if abilities:
            body["abilities"] = abilities
        write(DATA / f"forms/form/{name}.json", body)
        rule = {"races": [f"{NS}:{r}" for r in races], "form": f"{NS}:{name}"}
        if human:
            rule["human_form"] = human
        write(DATA / f"forms/race/{name}.json", rule)
    for race, (form, human) in FORMS_TENSURA.items():
        write(DATA / f"forms/race/{race}.json", {"races": [f"{NS}:{race}"], "form": form, "human_form": human})
    # blocks: tools and kinds
    write(RES / "data/minecraft/tags/block/mineable/pickaxe.json", {"values": [f"{NS}:spirit_rock", f"{NS}:spirit_stone_ore", f"{NS}:elemental_shrine"]})
    write(RES / "data/minecraft/tags/block/mineable/axe.json", {"values": [f"{NS}:dryas_log"]})
    write(RES / "data/minecraft/tags/block/mineable/hoe.json", {"values": [f"{NS}:dryas_leaves"]})
    write(RES / "data/minecraft/tags/block/needs_iron_tool.json", {"values": [f"{NS}:spirit_stone_ore", f"{NS}:elemental_shrine"]})
    for t in ("block/logs_that_burn", "item/logs_that_burn"):
        write(RES / f"data/minecraft/tags/{t}.json", {"values": [f"{NS}:dryas_log"]})
    for t in ("block/leaves", "item/leaves"):
        write(RES / f"data/minecraft/tags/{t}.json", {"values": [f"{NS}:dryas_leaves"]})
    for t in ("block/saplings", "item/saplings"):
        write(RES / f"data/minecraft/tags/{t}.json", {"values": [f"{NS}:dryas_sapling"]})


def recipes():
    def shaped(name, pattern, key, result, count=1):
        write(DATA / f"recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
                                             "key": {k: {"item": v} for k, v in key.items()}, "result": {"id": result, "count": count}})

    def shapeless(name, items, result, count=1):
        write(DATA / f"recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
                                             "ingredients": [{"item": i} for i in items], "result": {"id": result, "count": count}})
    shaped("fairy_vessel", [" E ", "SBS", " E "], {"E": "tensura:elemental_essence", "S": f"{NS}:spirit_stone", "B": "minecraft:glass_bottle"},
           f"{NS}:fairy_vessel")
    shapeless("dryas_heartwood", [f"{NS}:dryas_log"] * 4 + ["tensura:elemental_essence"], f"{NS}:dryas_heartwood")
    shapeless("royal_jelly", ["minecraft:honey_bottle", "minecraft:honeycomb", "minecraft:honeycomb", "tensura:magic_ore_shard"], f"{NS}:royal_jelly")
    shaped("true_dragon_factor", ["DDD", "DND", "DDD"], {"D": "tensura:dragon_essence", "N": "minecraft:nether_star"}, f"{NS}:true_dragon_factor")
    shaped("elemental_shrine", ["CEC", "EME", "CEC"], {"C": "tensura:low_quality_magic_crystal", "E": "tensura:elemental_essence",
                                                         "M": "tensura:magic_ore_block"}, f"{NS}:elemental_shrine")
    for e, thing in (("light", "minecraft:glowstone"), ("darkness", "minecraft:sculk")):      # as Tensura's: eight shards about an empty core
        shaped(f"element_core_{e}", ["STS", "TCT", "STS"], {"S": f"{NS}:spirit_stone", "T": thing, "C": "tensura:element_core_empty"},
               f"{NS}:element_core_{e}")
    write(DATA / "recipe/spirit_stone_smelting.json", {"type": "minecraft:smelting", "category": "misc", "ingredient": {"item": f"{NS}:spirit_stone_ore"},
                                                       "result": {"id": f"{NS}:spirit_stone"}, "experience": 0.7, "cookingtime": 200})


def loot():
    for b in ("spirit_rock", "dryas_log", "dryas_sapling", "elemental_shrine"):
        write(DATA / f"loot_table/blocks/{b}.json", item_loot(b))
    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    write(DATA / "loot_table/blocks/spirit_stone_ore.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": f"{NS}:spirit_stone_ore", "conditions": [silk]},
            {"type": "minecraft:item", "name": f"{NS}:spirit_stone", "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
                {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                {"function": "minecraft:explosion_decay"}]}]}]}]})
    shears_or_silk = {"condition": "minecraft:any_of", "terms": [
        {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}, silk]}
    write(DATA / "loot_table/blocks/dryas_leaves.json", {"type": "minecraft:block", "pools": [
        {"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": f"{NS}:dryas_leaves", "conditions": [shears_or_silk]},
            {"type": "minecraft:item", "name": f"{NS}:dryas_sapling", "conditions": [
                {"condition": "minecraft:survives_explosion"},
                {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.05, 0.0625, 0.083333336, 0.1]}]}]}]},
        {"rolls": 1, "bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:inverted", "term": shears_or_silk}], "entries": [
            {"type": "minecraft:item", "name": "minecraft:stick", "conditions": [
                {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.02, 0.022222223, 0.025, 0.033333335, 0.1]}],
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
                           {"function": "minecraft:explosion_decay"}]}]}]})

    # what an elite or champion leaves on top of its kind's own drops (races/world/Variants)
    def pool(item, low, high, chance=1.0):
        out = {"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": item, "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}},
            {"function": "minecraft:enchanted_count_increase", "enchantment": "minecraft:looting", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]}
        if chance < 1:
            out["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
        return out
    for rank, pools in (("elite", [("tensura:medium_quality_magic_crystal", 1, 2), ("tensura:magic_ore_shard", 1, 3, 0.5),
                                   ("tensura:high_quality_magic_crystal", 1, 1, 0.1)]),
                        ("champion", [("tensura:high_quality_magic_crystal", 1, 2), ("tensura:medium_quality_magic_crystal", 2, 4),
                                      (f"{NS}:spirit_stone", 1, 3, 0.5), ("tensura:element_core_empty", 1, 1, 0.15)])):
        write(DATA / f"loot_table/variant/{rank}.json", {"type": "minecraft:entity", "pools": [pool(*p) for p in pools]})


# ---- the Spirit World ----------------------------------------------------------------------------------------------
SURFACE = {          # each region's land: top, then the layer under it (spirit rock below)
    "flame": ("minecraft:netherrack", "minecraft:blackstone"),
    "water": ("minecraft:prismarine", "minecraft:dark_prismarine"),
    "wind": ("minecraft:grass_block", "minecraft:dirt"),
    "earth": ("minecraft:moss_block", "minecraft:rooted_dirt"),
    "space": ("minecraft:end_stone", "minecraft:end_stone"),
    "light": ("minecraft:calcite", "minecraft:smooth_quartz"),
    "darkness": ("minecraft:sculk", "minecraft:deepslate"),
}
DEEP = {"flame": 6}               # a region whose under layer runs deeper (0-N more blocks, by noise): its cliffs show it
UNDERSIDE = {"flame": "minecraft:basalt"}                     # a region's islands seen from below (else spirit rock)
PARTICLES = {"flame": "minecraft:small_flame", "water": "minecraft:falling_water", "wind": "minecraft:white_ash",
             "earth": "minecraft:spore_blossom_air", "space": "minecraft:portal", "light": "minecraft:end_rod", "darkness": "minecraft:ash"}
PARTICLE_CHANCE = {"flame": 0.03}                             # embers drifting everywhere (the rest 0.004)
TENSURA_SPIRITS = {"flame": "tensura:salamander", "earth": "tensura:beast_gnome"}
VEGETATION = {"wind": ["minecraft:patch_grass_plain", "minecraft:flower_default", f"{NS}:dryas_tree_spirit"],
              "earth": ["minecraft:patch_grass_forest", f"{NS}:dryas_tree_spirit"],
              "space": ["minecraft:chorus_plant"],
              "flame": [f"{NS}:spirit_fire"]}
SURFACE_FEATURES = {"flame": [f"{NS}:spirit_lava_delta"]}     # lava pools rimmed with magma, cut into the ground
# A region's own colours where the element's tint over the pale spirit sky washes out: fire mixed toward white read
# grey and white, so the Flame region has an ember sky, a red haze, lava-orange water and scorched grass.
EFFECTS = {"flame": {"sky_color": "#E8683A", "fog_color": "#C4461C", "water_color": "#F2711C", "water_fog_color": "#5C1606",
                     "grass_color": "#A8502A", "foliage_color": "#96401C"}}
CLIMATE = {"flame": (2.0, 0.0)}                               # temperature, downfall (the rest 0.7, 0.4)
SOUNDS = {"flame": {"ambient_sound": "minecraft:ambient.basalt_deltas.loop",
                    "additions_sound": {"sound": "minecraft:ambient.basalt_deltas.additions", "tick_chance": 0.0111},
                    "mood_sound": {"sound": "minecraft:ambient.basalt_deltas.mood", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0}}}
MUSIC = {"flame": "minecraft:music.nether.basalt_deltas"}     # (the rest the meadow's)


def colour(h):
    return int(h[1:], 16)


def mix(h, other, f):
    a, b = colour(h), colour(other)
    return sum(int(((a >> s) & 255) * (1 - f) + ((b >> s) & 255) * f) << s for s in (16, 8, 0))


def depth(add, secondary=0, side="floor"):
    return {"type": "minecraft:stone_depth", "offset": 0, "surface_type": side, "add_surface_depth": add, "secondary_depth_range": secondary}


def spirit_world():
    for e in ELEMENTS:
        c = ELEMENT_COLOURS[e]
        features = [[] for _ in range(11)]
        features[4] = SURFACE_FEATURES.get(e, [])
        features[6] = [f"{NS}:spirit_stone_ore"]
        features[9] = VEGETATION.get(e, []) + [f"{NS}:lord_altar"]          # every region has its lord's altars
        monsters = [{"type": f"{NS}:elemental", "weight": 40, "minCount": 1, "maxCount": 2}]
        if e in TENSURA_SPIRITS:
            monsters.append({"type": TENSURA_SPIRITS[e], "weight": 10, "minCount": 1, "maxCount": 1})
        effects = {"sky_color": mix(c, "#C8E0FF", 0.55), "fog_color": mix(c, "#FFFFFF", 0.6), "water_color": mix(c, "#3F76E4", 0.5),
                   "water_fog_color": mix(c, "#050533", 0.5), "grass_color": mix(c, "#91BD59", 0.5), "foliage_color": mix(c, "#77AB2F", 0.5)}
        effects.update({k: colour(v) for k, v in EFFECTS.get(e, {}).items()})
        effects["particle"] = {"options": {"type": PARTICLES[e]}, "probability": PARTICLE_CHANCE.get(e, 0.004)}
        effects.update(SOUNDS.get(e, {}))
        effects["music"] = {"sound": MUSIC.get(e, "minecraft:music.overworld.meadow"), "min_delay": 12000, "max_delay": 24000,
                            "replace_current_music": False}
        temperature, downfall = CLIMATE.get(e, (0.7, 0.4))
        write(DATA / f"worldgen/biome/spirit_{e}.json", {
            "has_precipitation": False, "temperature": temperature, "downfall": downfall, "effects": effects,
            "spawners": {"monster": monsters}, "spawn_costs": {}, "carvers": {}, "features": features})
    write(DATA / "tags/worldgen/biome/spirit_world.json", {"values": [f"{NS}:spirit_{e}" for e in ELEMENTS]})
    write(DATA / "dimension_type/spirit_world.json", {
        "fixed_time": 6000, "has_skylight": True, "has_ceiling": False, "ultrawarm": False, "natural": False, "coordinate_scale": 1.0,
        "bed_works": False, "respawn_anchor_works": False, "min_y": 0, "height": 256, "logical_height": 256,
        "infiniburn": "#minecraft:infiniburn_overworld", "effects": "minecraft:overworld", "ambient_light": 0.4, "piglin_safe": False,
        "has_raids": False, "monster_spawn_light_level": 15, "monster_spawn_block_light_limit": 15})
    points = []
    for i, e in enumerate(ELEMENTS):                      # each region a cell around a point on a circle of climates
        a = i * 2 * math.pi / len(ELEMENTS)
        points.append({"biome": f"{NS}:spirit_{e}", "parameters": {
            "temperature": round(0.55 * math.cos(a), 3), "humidity": round(0.55 * math.sin(a), 3), "continentalness": 0.0,
            "erosion": 0.0, "weirdness": 0.0, "depth": 0.0, "offset": 0.0}})
    write(DATA / "dimension/spirit_world.json", {"type": f"{NS}:spirit_world", "generator": {
        "type": "minecraft:noise", "settings": f"{NS}:spirit_world", "biome_source": {"type": "minecraft:multi_noise", "biomes": points}}})
    with zipfile.ZipFile(MC_JAR) as jar:
        terrain = json.loads(jar.read("data/minecraft/worldgen/noise_settings/floating_islands.json"))
    rules = []
    for e in ELEMENTS:
        top, under = SURFACE[e]
        layers = [{"type": "minecraft:condition", "if_true": depth(False), "then_run": {"type": "minecraft:block", "result_state": {"Name": top}}},
                  {"type": "minecraft:condition", "if_true": depth(True, DEEP.get(e, 0)), "then_run": {"type": "minecraft:block", "result_state": {"Name": under}}}]
        if e in UNDERSIDE:
            layers.append({"type": "minecraft:condition", "if_true": depth(True, 0, "ceiling"),
                           "then_run": {"type": "minecraft:block", "result_state": {"Name": UNDERSIDE[e]}}})
        rules.append({"type": "minecraft:condition", "if_true": {"type": "minecraft:biome", "biome_is": [f"{NS}:spirit_{e}"]},
                      "then_run": {"type": "minecraft:sequence", "sequence": layers}})
    terrain["surface_rule"] = {"type": "minecraft:sequence", "sequence": rules}
    terrain["default_block"] = {"Name": f"{NS}:spirit_rock"}
    write(DATA / "worldgen/noise_settings/spirit_world.json", terrain)
    # features: spirit stone, Dryas trees (overworld forests and the Spirit World), lord altars, and the Flame region's
    # lava pools (vanilla's basalt-delta pools, fewer) and fires (vanilla's fire patches, which take its netherrack:
    # they burn on, the dimension's infiniburn being the overworld's - netherrack and magma)
    write(DATA / "worldgen/placed_feature/spirit_lava_delta.json", {"feature": "minecraft:delta", "placement": [
        {"type": "minecraft:count_on_every_layer", "count": 6}, {"type": "minecraft:biome"}]})
    write(DATA / "worldgen/placed_feature/spirit_fire.json", {"feature": "minecraft:patch_fire", "placement": [
        {"type": "minecraft:count", "count": {"type": "minecraft:uniform", "min_inclusive": 0, "max_inclusive": 2}}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING"}, {"type": "minecraft:biome"}]})
    write(DATA / "worldgen/configured_feature/spirit_stone_ore.json", {"type": "minecraft:ore", "config": {
        "size": 6, "discard_chance_on_air_exposure": 0.2, "targets": [
            {"target": {"predicate_type": "minecraft:block_match", "block": f"{NS}:spirit_rock"}, "state": {"Name": f"{NS}:spirit_stone_ore"}}]}})
    write(DATA / "worldgen/placed_feature/spirit_stone_ore.json", {"feature": f"{NS}:spirit_stone_ore", "placement": [
        {"type": "minecraft:count", "count": 12}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": 0}, "max_inclusive": {"absolute": 220}}},
        {"type": "minecraft:biome"}]})
    leaves = {"Name": f"{NS}:dryas_leaves", "Properties": {"distance": "7", "persistent": "false", "waterlogged": "false"}}
    write(DATA / "worldgen/configured_feature/dryas_tree.json", {"type": "minecraft:tree", "config": {
        "decorators": [], "dirt_provider": {"type": "minecraft:simple_state_provider", "state": {"Name": "minecraft:dirt"}},
        "foliage_placer": {"type": "minecraft:blob_foliage_placer", "height": 4, "offset": 0, "radius": 3},
        "foliage_provider": {"type": "minecraft:simple_state_provider", "state": leaves}, "force_dirt": False, "ignore_vines": True,
        "minimum_size": {"type": "minecraft:two_layers_feature_size", "limit": 1, "lower_size": 0, "upper_size": 1},
        "trunk_placer": {"type": "minecraft:straight_trunk_placer", "base_height": 6, "height_rand_a": 3, "height_rand_b": 1},
        "trunk_provider": {"type": "minecraft:simple_state_provider", "state": {"Name": f"{NS}:dryas_log", "Properties": {"axis": "y"}}}}})
    survive = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:would_survive", "state": {
        "Name": f"{NS}:dryas_sapling", "Properties": {"stage": "0"}}}}
    write(DATA / "worldgen/placed_feature/dryas_tree.json", {"feature": f"{NS}:dryas_tree", "placement": [
        {"type": "minecraft:rarity_filter", "chance": 14}, {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0}, {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:biome"}, survive]})
    write(DATA / "worldgen/placed_feature/dryas_tree_spirit.json", {"feature": f"{NS}:dryas_tree", "placement": [
        {"type": "minecraft:rarity_filter", "chance": 3}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING"}, {"type": "minecraft:biome"}, survive]})
    write(DATA / "neoforge/biome_modifier/dryas_trees.json", {"type": "neoforge:add_features", "biomes": "#minecraft:is_forest",
                                                             "features": f"{NS}:dryas_tree", "step": "vegetal_decoration"})
    write(DATA / "worldgen/configured_feature/lord_altar.json", {"type": "minecraft:simple_block", "config": {
        "to_place": {"type": "minecraft:simple_state_provider", "state": {"Name": f"{NS}:lord_altar", "Properties": {"element": "flame"}}}}})
    write(DATA / "worldgen/placed_feature/lord_altar.json", {"feature": f"{NS}:lord_altar", "placement": [
        {"type": "minecraft:rarity_filter", "chance": 40}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"},
        {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
            {"type": "minecraft:solid", "offset": [0, -1, 0]}, {"type": "minecraft:replaceable"}]}},
        {"type": "minecraft:biome"}]})


# ---- structures: the Dwelling of the Elementals, elemental shrines -----------------------------------------------------

def nbt(tag, value):
    """(type, value) tree -> bytes payload."""
    if tag == "byte":
        return struct.pack(">b", value)
    if tag == "int":
        return struct.pack(">i", value)
    if tag == "double":
        return struct.pack(">d", value)
    if tag == "string":
        b = value.encode("utf-8")
        return struct.pack(">H", len(b)) + b
    if tag == "list":
        kind, items = value
        return bytes([TAGS[kind] if items else 0]) + struct.pack(">i", len(items)) + b"".join(nbt(kind, v) for v in items)
    if tag == "compound":
        out = b""
        for k, (t, v) in value.items():
            kb = k.encode("utf-8")
            out += bytes([TAGS[t]]) + struct.pack(">H", len(kb)) + kb + nbt(t, v)
        return out + b"\x00"
    raise ValueError(tag)


TAGS = {"byte": 1, "int": 3, "double": 6, "string": 8, "list": 9, "compound": 10}


class Template:
    def __init__(self, sx, sy, sz):
        self.size = (sx, sy, sz)
        self.blocks = {}

    def set(self, x, y, z, name, props=None):
        self.blocks[(x, y, z)] = (name, tuple(sorted((props or {}).items())))

    def fill(self, x0, y0, z0, x1, y1, z1, name, props=None):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, props)

    def save(self, path):
        palette, index, blocks = [], {}, []
        for pos in sorted(self.blocks):
            state = self.blocks[pos]
            if state not in index:
                index[state] = len(palette)
                entry = {"Name": ("string", state[0])}
                if state[1]:
                    entry["Properties"] = ("compound", {k: ("string", v) for k, v in state[1]})
                palette.append(entry)
            blocks.append({"pos": ("list", ("int", list(pos))), "state": ("int", index[state])})
        root = {"DataVersion": ("int", DATA_VERSION), "size": ("list", ("int", list(self.size))),
                "palette": ("list", ("compound", palette)), "blocks": ("list", ("compound", blocks)),
                "entities": ("list", ("compound", []))}
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(gzip.compress(b"\x0a\x00\x00" + nbt("compound", root), mtime=0))


PILLAR_TOPS = {"flame": "minecraft:magma_block", "water": "minecraft:prismarine_bricks", "wind": "minecraft:light_blue_stained_glass",
               "earth": "minecraft:moss_block", "space": "minecraft:amethyst_block", "light": "minecraft:glowstone",
               "darkness": "minecraft:crying_obsidian"}


def dryas(t, x, z, h):
    t.fill(x, 1, z, x, h, z, f"{NS}:dryas_log", {"axis": "y"})
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for dy in (h - 1, h, h + 1):
                if abs(dx) + abs(dz) <= (3 if dy < h + 1 else 1) and (dx, dz) != (0, 0) or dy == h + 1 and (dx, dz) == (0, 0):
                    t.set(x + dx, dy, z + dz, f"{NS}:dryas_leaves", {"persistent": "true", "distance": "1", "waterlogged": "false"})


def dwelling():
    """The Dwelling of the Elementals: a sacred grove - a ring of seven pillars, one per element, Dryas trees, flowers,
    and in the middle on a dais the gate to the Spirit World."""
    t = Template(15, 9, 15)
    t.fill(0, 1, 0, 14, 8, 14, "minecraft:air")
    for x in range(15):
        for z in range(15):
            d = math.hypot(x - 7, z - 7)
            t.set(x, 0, z, "minecraft:calcite" if d <= 3.2 else "minecraft:mossy_stone_bricks" if d <= 6.6 else "minecraft:moss_block")
            if 3.6 < d < 4.6 and (x + z) % 2 == 0:
                t.set(x, 1, z, ["minecraft:lily_of_the_valley", "minecraft:allium", "minecraft:azure_bluet"][(x * 3 + z) % 3])
    t.fill(6, 1, 6, 8, 1, 8, "minecraft:smooth_quartz")
    t.set(7, 2, 7, f"{NS}:spirit_gate")
    for i, e in enumerate(ELEMENTS):
        a = i * 2 * math.pi / len(ELEMENTS)
        x, z = 7 + round(5.6 * math.cos(a)), 7 + round(5.6 * math.sin(a))
        t.fill(x, 1, z, x, 3, z, "minecraft:quartz_pillar", {"axis": "y"})
        t.set(x, 4, z, PILLAR_TOPS[e])
    dryas(t, 1, 13, 5)
    dryas(t, 13, 1, 5)
    for (x, z) in ((1, 1), (13, 13)):
        t.set(x, 1, z, "minecraft:lantern", {"hanging": "false", "waterlogged": "false"})
    return t


def shrine():
    """An elemental shrine: a small stone platform with the shrine stone in the middle (its element is the land's)."""
    t = Template(7, 5, 7)
    t.fill(0, 1, 0, 6, 4, 6, "minecraft:air")
    t.fill(0, 0, 0, 6, 0, 6, "minecraft:stone_bricks")
    t.fill(1, 0, 1, 5, 0, 5, "minecraft:chiseled_stone_bricks")
    for (x, z) in ((0, 0), (6, 0), (0, 6), (6, 6)):
        t.fill(x, 1, z, x, 2, z, "minecraft:stone_brick_wall", {"up": "true", "north": "none", "south": "none", "east": "none",
                                                                 "west": "none", "waterlogged": "false"})
        t.set(x, 3, z, "minecraft:lantern", {"hanging": "false", "waterlogged": "false"})
    t.set(3, 1, 3, f"{NS}:elemental_shrine", {"element": "flame"})
    return t


def jigsaw(sid, biomes_tag, adaptation="beard_thin"):
    write(DATA / f"worldgen/template_pool/{sid}/start.json", {"fallback": "minecraft:empty", "elements": [
        {"weight": 1, "element": {"element_type": "minecraft:single_pool_element", "location": f"{NS}:{sid}",
                                  "projection": "rigid", "processors": "minecraft:empty"}}]})
    write(DATA / f"worldgen/structure/{sid}.json", {
        "type": "minecraft:jigsaw", "biomes": f"#{NS}:{biomes_tag}", "step": "surface_structures", "spawn_overrides": {},
        "terrain_adaptation": adaptation, "start_pool": f"{NS}:{sid}/start", "size": 1, "start_height": {"absolute": 0},
        "project_start_to_heightmap": "WORLD_SURFACE_WG", "max_distance_from_center": 80, "use_expansion_hack": False})


def structures():
    dwelling().save(DATA / "structure/dwelling_of_the_elementals.nbt")
    shrine().save(DATA / "structure/elemental_shrine.nbt")
    jigsaw("dwelling_of_the_elementals", "has_dwelling")
    jigsaw("elemental_shrine", "has_elemental_shrine")
    write(DATA / "worldgen/structure_set/dwelling_of_the_elementals.json", {
        "structures": [{"structure": f"{NS}:dwelling_of_the_elementals", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 64, "separation": 24, "salt": 1162037}})
    write(DATA / "worldgen/structure_set/elemental_shrines.json", {
        "structures": [{"structure": f"{NS}:elemental_shrine", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 36, "separation": 12, "salt": 1162038}})
    write(DATA / "tags/worldgen/biome/has_dwelling.json", {"values": ["#minecraft:is_forest", "minecraft:meadow", "minecraft:cherry_grove",
                                                                      "minecraft:plains", "minecraft:sunflower_plains"]})
    write(DATA / "tags/worldgen/biome/has_elemental_shrine.json", {"values": [
        "#minecraft:is_forest", "#minecraft:is_taiga", "#minecraft:is_mountain", "#minecraft:is_badlands", "#minecraft:is_jungle",
        "#minecraft:is_savanna", "minecraft:plains", "minecraft:desert", "minecraft:snowy_plains", "minecraft:swamp", "minecraft:meadow",
        "minecraft:cherry_grove", "minecraft:mangrove_swamp", "minecraft:ice_spikes"]})


# ---- settlements (the People mod's hamlets): kobold caravans, insectar hives, pixie rings, dryad groves -----------------
MUSHROOM_CAP = "minecraft:red_mushroom_block[up=true,down=false,north=true,south=true,east=true,west=true]"
STEM = "minecraft:mushroom_stem[up=false,down=false,north=true,south=true,east=true,west=true]"
DRYAS_LEAF = f"{NS}:dryas_leaves[persistent=true,distance=1]"
SETTLEMENTS = {
    "kobold_caravan": {
        "race": "kobold", "radius": 11, "count": (3, 5), "biomes": ["#minecraft:is_savanna", "minecraft:plains", "#minecraft:is_badlands",
                                                                     "#minecraft:is_taiga", "minecraft:desert"],
        "professions": ["minecraft:cartographer", "minecraft:armorer", "minecraft:toolsmith", "minecraft:weaponsmith", "minecraft:leatherworker"],
        "centre": {"key": {"P": "minecraft:coarse_dirt", "C": "minecraft:campfire[lit=true]", "L": "minecraft:spruce_log[axis=x]",
                           "B": "minecraft:barrel[facing=up]"},
                   "layers": [["PPPPPPP"] * 7, ["       ", "  L L  ", " B   B ", "   C   ", " B   B ", "  L L  ", "       "]]},
        "houses": [{"key": {"d": "minecraft:coarse_dirt", "w": wool, "A": "minecraft:air", "B": "minecraft:barrel[facing=up]",
                            "H": f"minecraft:{bed}_bed[part=head,facing=north]", "F": f"minecraft:{bed}_bed[part=foot,facing=north]"},
                    "layers": [["ddddd"] * 6,
                               ["wwwww", "wSAsw", "wABAw", "wHAAw", "wFAAw", "wwAww"],
                               ["wwwww", "wAAAw", "wAAAw", "wAAAw", "wAAAw", "wwAww"],
                               [" www "] * 6,
                               ["  w  "] * 6]}
                   for wool, bed in (("minecraft:brown_wool", "red"), ("minecraft:orange_wool", "brown"))]},
    "insectar_hive": {
        "race": "insectar", "radius": 12, "count": (3, 5), "biomes": ["#minecraft:is_jungle", "minecraft:swamp", "#minecraft:is_savanna",
                                                                      "minecraft:dark_forest"],
        "professions": ["minecraft:mason", "minecraft:farmer", "minecraft:weaponsmith"],
        "centre": {"key": {"m": "minecraft:packed_mud", "M": "minecraft:mud_bricks", "h": "minecraft:honey_block", "f": "minecraft:dandelion",
                           "o": "minecraft:poppy"},
                   "layers": [["mmmmmmm"] * 7, ["f o f o", "o     f", "   M   ", "f MhM o", "   M   ", "o     f", "f o f o"],
                              ["       ", "       ", "   M   ", "  MhM  ", "   M   ", "       ", "       "],
                              ["       ", "       ", "       ", "   h   ", "       ", "       ", "       "]]},
        "houses": [{"key": {"m": "minecraft:packed_mud", "M": "minecraft:mud_bricks", "C": "minecraft:honeycomb_block", "A": "minecraft:air",
                            "B": "minecraft:barrel[facing=up]"},
                    "layers": [["mmmmmmm"] * 7,
                               [" MMMMM ", "MAASAAM", "MAAAAAM", "MBAAAsM", "MAAAAAM", "MAAAAAM", " MMAMM "],
                               [" MCCCM ", "MAAAAAM", "CAAAAAC", "CAAAAAC", "CAAAAAC", "MAAAAAM", " MMAMM "],
                               ["  MMM  ", " MAAAM ", "MAAAAAM", "MAAAAAM", "MAAAAAM", " MAAAM ", "  MMM  "],
                               ["       ", "  CCC  ", " CMMMC ", " CMMMC ", " CMMMC ", "  CCC  ", "       "],
                               ["       ", "       ", "   M   ", "  MMM  ", "   M   ", "       ", "       "]]}]},
    "pixie_ring": {
        "race": "pixie", "radius": 10, "count": (3, 5), "biomes": ["minecraft:flower_forest", "minecraft:meadow", "minecraft:cherry_grove",
                                                                   "minecraft:sunflower_plains"],
        "professions": ["minecraft:cleric", "minecraft:librarian"],
        "centre": {"key": {"g": "minecraft:grass_block", "r": "minecraft:red_mushroom", "b": "minecraft:brown_mushroom", "f": "minecraft:allium",
                           "l": "minecraft:lily_of_the_valley"},
                   "layers": [["ggggggg"] * 7, [" rfbfr ", "r     b", "f     l", "b     f", "l     r", "b     f", " rlbfr "]]},
        "houses": [{"key": {"P": "minecraft:moss_block", "T": STEM, "G": "minecraft:glass_pane", "R": MUSHROOM_CAP, "A": "minecraft:air"},
                    "layers": [["       ", " PPPPP ", " PPPPP ", " PPPPP ", " PPPPP ", " PPPPP ", "       "],
                               ["       ", " TTTTT ", " TSAsT ", " TAAAT ", " TAAAT ", " TTATT ", "       "],
                               ["       ", " TGTGT ", " TAAAT ", " GAAAG ", " TAAAT ", " TTATT ", "       "],
                               ["RRRRRRR"] * 7,
                               ["       ", " RRRRR ", " RRRRR ", " RRRRR ", " RRRRR ", " RRRRR ", "       "],
                               ["       ", "       ", "  RRR  ", "  RRR  ", "  RRR  ", "       ", "       "]]}]},
    "dryad_grove": {
        "race": "dryad", "radius": 11, "count": (3, 4), "biomes": ["#minecraft:is_forest"],
        "professions": ["minecraft:farmer", "minecraft:fletcher", "minecraft:shepherd"],
        "centre": {"key": {"M": "minecraft:moss_block", "L": f"{NS}:dryas_log[axis=y]", "R": DRYAS_LEAF, "f": "minecraft:lily_of_the_valley"},
                   "layers": [["MMMMMMM"] * 7, ["f  f  f", "       ", "       ", "f  L  f", "       ", "       ", "f  f  f"],
                              ["       ", "       ", "       ", "   L   ", "       ", "       ", "       "],
                              ["       ", "       ", "       ", "   L   ", "       ", "       ", "       "],
                              ["  RRR  ", " RRRRR ", "RRRRRRR", "RRRLRRR", "RRRRRRR", " RRRRR ", "  RRR  "],
                              ["       ", "  RRR  ", " RRRRR ", " RRLRR ", " RRRRR ", "  RRR  ", "       "],
                              ["       ", "       ", "  RRR  ", "  RRR  ", "  RRR  ", "       ", "       "]]},
        "houses": [{"key": {"M": "minecraft:moss_block", "L": f"{NS}:dryas_log[axis=y]", "G": DRYAS_LEAF, "R": DRYAS_LEAF, "A": "minecraft:air"},
                    "layers": [["MMMMM"] * 5,
                               ["LLLLL", "LSAsL", "LAAAL", "LAAAL", "LLALL"],
                               ["LLLLL", "LAAAL", "GAAAG", "LAAAL", "LLALL"],
                               ["LLLLL", "LAAAL", "LAAAL", "LAAAL", "LLLLL"],
                               ["LLLLL"] * 5,
                               ["RRRRR"] * 5,
                               [" RRR ", "RRRRR", "RRRRR", "RRRRR", " RRR "],
                               ["     ", " RRR ", " RRR ", " RRR ", "     "]]}]},
}
PEOPLE = {
    "kobold": {"body": f"{NS}:kobold", "male_names": ["Rufus", "Barko", "Tobb", "Wolle", "Fennick", "Pip", "Garrow", "Snuffle"],
               "female_names": ["Nissa", "Koko", "Brindle", "Tansy", "Mira", "Fen"],
               "family_names": ["Longtrail", "Saltpaw", "Brightnose", "Wanderwell", "Dustcoat"],
               "skin_tones": ["#8A6A4A", "#A07850", "#6E5038", "#C8A878"], "hair_colors": ["#4A3020", "#7A5A3A", "#D8C8A8"],
               "eye_colors": ["#2A1A10", "#C9A227"]},
    "insectar": {"body": f"{NS}:ant_insectar", "male_names": ["Kztal", "Vresh", "Thakk", "Iskir", "Zarn", "Kessik"],
                 "female_names": ["Vexa", "Tissra", "Zelk", "Shira", "Kaati"],
                 "skin_tones": ["#5A3020", "#3A2418", "#7A4A28"], "hair_colors": ["#1B1B1B"], "eye_colors": ["#1B1B1B", "#B03A2E"]},
    "pixie": {"body": f"{NS}:pixie", "male_names": ["Pip", "Flit", "Bramble", "Thistle", "Wren", "Sorrel"],
              "female_names": ["Lumi", "Fay", "Petal", "Dew", "Twinkle", "Nixie"],
              "skin_tones": ["#F6E0D0", "#E8D0F0", "#D8F0E0"], "hair_colors": ["#F0C0E0", "#A0E0F0", "#F0E080", "#C0F0A0"],
              "eye_colors": ["#3A7D44", "#2E5E9E", "#9A3AB0"]},
    "dryad": {"body": f"{NS}:dryad", "male_names": ["Ash", "Rowan", "Elm", "Alder", "Oakheart"],
              "female_names": ["Willow", "Hazel", "Laurel", "Myrtle", "Linden", "Briar"],
              "skin_tones": ["#C8D8A8", "#B8C890", "#D8C8A0"], "hair_colors": ["#5A8A3A", "#3A6A2A", "#A0C060", "#D8A040"],
              "eye_colors": ["#3A7D44", "#C9A227"]},
}


def settlements():
    for name, p in PEOPLE.items():
        write(DATA / f"people/race/{name}.json", p)
    for sid, s in SETTLEMENTS.items():
        write(DATA / f"tags/worldgen/biome/has_structure/{sid}.json", {"values": s["biomes"]})
        write(DATA / f"worldgen/structure/{sid}.json", {
            "type": "tensura_anotherworld:hamlet", "biomes": f"#{NS}:has_structure/{sid}", "step": "surface_structures",
            "terrain_adaptation": "beard_thin", "spawn_overrides": {}, "race": f"{NS}:{s['race']}", "centre": s["centre"], "houses": s["houses"],
            "count": {"type": "minecraft:uniform", "min_inclusive": s["count"][0], "max_inclusive": s["count"][1]}, "radius": s["radius"],
            "professions": s["professions"]})
    write(DATA / "worldgen/structure_set/settlements.json", {
        "structures": [{"structure": f"{NS}:{sid}", "weight": 1} for sid in SETTLEMENTS],
        "placement": {"type": "minecraft:random_spread", "spacing": 44, "separation": 14, "salt": 1162039}})


# ---- the elemental players' aura (the creatures' bodies are sculpted: bodykit.py) ----------------------------------------

def png(path, px):
    """RGBA rows -> PNG file (any size)."""
    h, w = len(px), len(px[0])
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in px)

    def chunk(k, d):
        return struct.pack(">I", len(d)) + k + d + struct.pack(">I", zlib.crc32(k + d) & 0xFFFFFFFF)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def aura():
    """The moving glow over an elemental player (ElementalAuraLayer): soft diagonal bands."""
    px = [[(255, 255, 255, 150) if math.sin((x + y) / 3.0) + 0.6 * math.sin(x / 5.0) > 0.9 else (0, 0, 0, 0) for x in range(64)]
          for y in range(64)]
    png(ASSETS / "textures/entity/elemental_aura.png", px)


def cores():
    """The cores of light and darkness (32 x 32): a faceted orb held by four claws of dull metal, its element's mark in it."""
    looks = {"light": ([(150, 96, 30), (214, 160, 52), (246, 212, 104), (255, 240, 178), (255, 255, 240)], [(96, 84, 62), (150, 134, 98), (206, 190, 148)]),
             "darkness": ([(16, 8, 30), (40, 20, 68), (72, 38, 116), (116, 68, 170), (190, 140, 236)], [(34, 32, 44), (62, 58, 78), (104, 98, 128)])}
    for name, (orb, metal) in looks.items():
        px = [[(0, 0, 0, 0)] * 32 for _ in range(32)]
        for y in range(32):
            for x in range(32):
                dx, dy = x - 15.5, y - 15.5
                r = math.hypot(dx, dy)
                if r < 10.6:
                    lit = (-dx - dy) / 15.0 + (0.35 if (int(dx + 40) // 4 + int(dy + 40) // 4) % 2 else 0)      # lit from the upper left, in facets
                    shade = 0 if r > 9.4 else max(1, min(3, round(1.9 + lit)))
                    mark = abs(dx) + abs(dy) if name == "light" else math.hypot(dx - 2.2, dy + 1.4)
                    if name == "light" and (mark < 3.2 or min(abs(dx), abs(dy)) < 0.6 and mark < 7):
                        shade = 4
                    if name == "darkness" and r < 5.4 and mark >= 4.2:
                        shade = 4
                    px[y][x] = (*orb[shade], 255)
        for y in range(32):
            for x in range(32):
                u, v = abs(x - 15.5), abs(y - 15.5)
                r = math.hypot(u, v)
                if abs(u - v) < 2.1 and 8.6 < r < 15.2 - abs(u - v):
                    px[y][x] = (*metal[0 if abs(u - v) > 1.2 or r > 14 else 2 if (x < 16) == (y < 16) and x < 16 else 1], 255)
        png(ASSETS / f"textures/item/element_core_{name}.png", px)


# ---- items and blocks: textures, models, blockstates; the language file -----------------------------------------------

def block_models():
    def model(name, data):
        write(ASSETS / f"models/block/{name}.json", data)

    def state(name, variants):
        write(ASSETS / f"blockstates/{name}.json", {"variants": variants})
    for b in ("spirit_rock", "spirit_stone_ore", "spirit_gate"):
        model(b, {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/{b}"}})
        state(b, {"": {"model": f"{NS}:block/{b}"}})
    model("dryas_leaves", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped", "textures": {"all": f"{NS}:block/dryas_leaves"}})
    state("dryas_leaves", {"": {"model": f"{NS}:block/dryas_leaves"}})
    model("dryas_log", {"parent": "minecraft:block/cube_column", "textures": {"end": f"{NS}:block/dryas_log_top", "side": f"{NS}:block/dryas_log"}})
    model("dryas_log_horizontal", {"parent": "minecraft:block/cube_column_horizontal",
                                   "textures": {"end": f"{NS}:block/dryas_log_top", "side": f"{NS}:block/dryas_log"}})
    state("dryas_log", {"axis=y": {"model": f"{NS}:block/dryas_log"},
                        "axis=z": {"model": f"{NS}:block/dryas_log_horizontal", "x": 90},
                        "axis=x": {"model": f"{NS}:block/dryas_log_horizontal", "x": 90, "y": 90}})
    model("dryas_sapling", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": f"{NS}:block/dryas_sapling"}})
    state("dryas_sapling", {"stage=0": {"model": f"{NS}:block/dryas_sapling"}, "stage=1": {"model": f"{NS}:block/dryas_sapling"}})
    for b, bottom in (("lord_altar", f"{NS}:block/spirit_rock"), ("elemental_shrine", "minecraft:block/stone_bricks")):
        model(b, {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"{NS}:block/{b}_top", "bottom": bottom,
                                                                            "side": f"{NS}:block/{b}_side"}})
        state(b, {f"element={e}": {"model": f"{NS}:block/{b}"} for e in ELEMENTS})
    for i in ITEMS:
        write(ASSETS / f"models/item/{i}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{i}"}})
    for b in ("spirit_rock", "spirit_stone_ore", "dryas_log", "dryas_leaves", "elemental_shrine"):
        write(ASSETS / f"models/item/{b}.json", {"parent": f"{NS}:block/{b}"})
    write(ASSETS / "models/item/dryas_sapling.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/dryas_sapling"}})


def lang():
    out = dict(LANG)
    for rid, (name, desc) in RACES.items():
        out[f"{NS}.race.{rid}"] = name
        out[f"{NS}.race.{rid}.description"] = desc + (KEY + ABILITY_TEXT[ABILITY_OF[rid]] if rid in ABILITY_OF else "")
    for a, name in ABILITY_NAMES.items():
        out[f"race_ability.{NS}.{a}"] = name
    for i, name in ITEMS.items():
        out[f"item.{NS}.{i}"] = name
    for b, name in BLOCKS.items():
        out[f"block.{NS}.{b}"] = name
    for b, name in BODY_NAMES.items():
        out[f"entity.{NS}.{b}"] = name
    for e, name in ELEMENT_NAMES.items():
        out[f"element.{NS}.{e}"] = name
        out[f"biome.{NS}.spirit_{e}"] = f"Spirit World - {name}"
    for w in WILD:
        out[f"entity.{NS}.wild_{w}"] = "Insectar" if w == "insectar" else BODY_NAMES[w]
        out[f"item.{NS}.wild_{w}_spawn_egg"] = out[f"entity.{NS}.wild_{w}"] + " Spawn Egg"
    path = ASSETS / "lang/en_us.json"
    # the lang file is shared by the whole mod: this script's keys are merged in, the rest kept
    merged = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    merged.update(out)
    path.write_text(json.dumps(merged, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")


# ---- advancements (what the quests wait on): reaching races, finding places -----------------------------------------
KINDS = ["beetle", "mantis", "wasp", "ant"]
RACE_MILESTONES = {
    "lengthened": ["high_human", "high_elf", "high_dwarf", "high_merfolk", "goblin_lord", "high_harpy", "greater_giant", "greater_wight",
                   "greater_dragonewt"],
    "lycanthrope": [f"{a}_lycanthrope" for a in ("wolf", "tiger", "bear", "rabbit")],
    "kobold": ["kobold", "high_kobold"],
    "high_kobold": ["high_kobold"],
    "elemental": ["lesser_elemental", "medium_elemental", "greater_elemental", "elemental_lord"],
    "medium_elemental": ["medium_elemental"],
    "greater_elemental": ["greater_elemental"],
    "elemental_lord": ["elemental_lord"],
    "pixie": ["pixie", "fairy_noble", "fairy_queen"],
    "fairy_queen": ["fairy_queen"],
    "dryad": ["dryad", "elder_dryad", "dryad_sovereign"],
    "dryad_sovereign": ["dryad_sovereign"],
    "insectar": [f"{k}_insectar" for k in KINDS] + [f"greater_{k}_insectar" for k in KINDS],
    "greater_insectar": [f"greater_{k}_insectar" for k in KINDS],
    "insect_queen": ["insect_queen"],
    "insect_lord": ["insect_lord"],
    "dragonoid": ["dragonoid", "true_dragonoid"],
    "true_dragonoid": ["true_dragonoid"],
}
PLACES = {"dwelling": "dwelling_of_the_elementals", "elemental_shrine": "elemental_shrine", **{sid: sid for sid in SETTLEMENTS}}


def advancements():
    for name, races in RACE_MILESTONES.items():
        write(DATA / f"advancement/race/{name}.json", {"criteria": {"race": {"trigger": f"{NS}:race", "conditions": {
            "races": [f"{NS}:{r}" for r in races]}}}})
    for name, structure in PLACES.items():
        adv = {"criteria": {"found": {"trigger": "minecraft:location", "conditions": {"player": [
            {"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"location": {"structures": f"{NS}:{structure}"}}}]}}}}
        write(DATA / f"advancement/found/{name}.json", adv)


# ---- our races in the wild (races/entity/WildFolk): where, how often, what they like, what they leave ---------------
WILD = {        # biomes, (weight, fewest, most), what wins them over, drops (item, low, high, chance)
    "kobold": (["minecraft:plains", "minecraft:sunflower_plains", "minecraft:savanna", "minecraft:savanna_plateau", "minecraft:taiga", "minecraft:meadow"],
               (3, 2, 4), ["minecraft:bone", "minecraft:cooked_beef", "minecraft:cooked_mutton", "minecraft:cooked_porkchop"],
               [("minecraft:leather", 0, 2, 1.0), ("minecraft:emerald", 1, 1, 0.2)]),
    "pixie": (["minecraft:flower_forest", "minecraft:cherry_grove", "minecraft:birch_forest", "minecraft:dark_forest"],
              (3, 1, 3), ["minecraft:honey_bottle", "minecraft:sugar", "minecraft:sweet_berries", "minecraft:cookie"],
              [("minecraft:glowstone_dust", 0, 2, 1.0), ("tensura:elemental_essence", 1, 1, 0.25)]),
    "dryad": (["minecraft:forest", "minecraft:old_growth_birch_forest", "minecraft:old_growth_pine_taiga", "minecraft:old_growth_spruce_taiga"],
              (2, 1, 2), ["minecraft:bone_meal", f"{NS}:dryas_sapling", "minecraft:honeycomb"],
              [("minecraft:stick", 0, 3, 1.0), (f"{NS}:dryas_sapling", 1, 1, 0.25)]),
    "insectar": (["#minecraft:is_jungle", "minecraft:lush_caves", "minecraft:wooded_badlands", "minecraft:savanna"],
                 (3, 1, 3), [f"{NS}:royal_jelly", "minecraft:honeycomb", "minecraft:honey_block"],
                 [("minecraft:string", 0, 2, 1.0), (f"{NS}:royal_jelly", 1, 1, 0.1)]),
}


def wild():
    for name, (biomes, (weight, fewest, most), likes, drops) in WILD.items():
        write(DATA / f"tags/worldgen/biome/has_wild_{name}.json", {"values": biomes})
        write(DATA / f"neoforge/biome_modifier/wild_{name}.json", {"type": "neoforge:add_spawns", "biomes": f"#{NS}:has_wild_{name}",
              "spawners": {"type": f"{NS}:wild_{name}", "weight": weight, "minCount": fewest, "maxCount": most}})
        write(DATA / f"tags/item/{name}_likes.json", {"values": likes})
        pools = []
        for item, low, high, chance in drops:
            p = {"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": item, "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]}]}
            if chance < 1:
                p["conditions"] = [{"condition": "minecraft:killed_by_player"}, {"condition": "minecraft:random_chance", "chance": chance}]
            pools.append(p)
        write(DATA / f"loot_table/entities/wild_{name}.json", {"type": "minecraft:entity", "pools": pools})
        write(ASSETS / f"models/item/wild_{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    ids = [f"{NS}:wild_{n}" for n in WILD]
    write(RES / "data/tensura/tags/entity_type/can_be_named.json", {"replace": False, "values": ids})
    write(RES / "data/tensura/tags/entity_type/neutral_monster.json", {"replace": False, "values": ids})
    write(DATA / "advancement/found/wild_race.json", {"criteria": {"tamed": {"trigger": "minecraft:tame_animal", "conditions": {
        "entity": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"type": ids}}]}}}})


# ---- what travelling caravans deal in (races/world/CaravanGoods): (price, count) -> (ware, count), times ------------------
CARAVAN_GOODS = [
    (("minecraft:leather", 6), ("minecraft:emerald", 1), 12), (("minecraft:cooked_beef", 8), ("minecraft:emerald", 1), 12),
    (("minecraft:iron_ingot", 5), ("minecraft:emerald", 1), 12), (("minecraft:string", 16), ("minecraft:emerald", 1), 12),
    (("minecraft:emerald", 6), ("minecraft:saddle", 1), 2), (("minecraft:emerald", 5), ("minecraft:name_tag", 1), 2),
    (("minecraft:emerald", 2), ("minecraft:lead", 2), 4), (("minecraft:emerald", 3), ("minecraft:spyglass", 1), 2),
    (("minecraft:emerald", 4), ("minecraft:ender_pearl", 1), 5), (("minecraft:emerald", 1), ("minecraft:glowstone_dust", 4), 8),
    (("minecraft:emerald", 2), ("minecraft:cocoa_beans", 8), 4), (("minecraft:emerald", 3), ("minecraft:blue_ice", 4), 4),
    (("minecraft:emerald", 2), ("tensura:hipokute_seeds", 2), 4), (("minecraft:emerald", 5), ("tensura:hell_moth_silk", 1), 3),
    (("minecraft:emerald", 4), ("tensura:low_quality_magic_crystal", 2), 6), (("minecraft:emerald", 6), ("tensura:elemental_essence", 1), 3),
    (("minecraft:emerald", 4), (f"{NS}:dryas_sapling", 1), 2), (("minecraft:emerald", 8), (f"{NS}:royal_jelly", 1), 2),
    (("minecraft:emerald", 7), ("tensura:giant_ant_carapace", 1), 4),
]


def caravans():
    write(DATA / "races/caravan_goods/kobold.json", {"offers": [{"price": {"item": p, "count": pn}, "ware": {"item": i, "count": n}, "uses": uses}
                                                                for (p, pn), (i, n), uses in CARAVAN_GOODS]})
    write(DATA / "tags/worldgen/structure/caravan_stops.json", {"values": ["#minecraft:village"] + [f"#{NS}:hamlets"] + [f"{NS}:{s}" for s in SETTLEMENTS]})
    write(DATA / "advancement/found/travelling_caravan.json", {"criteria": {"done": {"trigger": "minecraft:impossible"}}})


def main():
    check_races()
    tags_and_forms()
    recipes()
    loot()
    spirit_world()
    structures()
    settlements()
    advancements()
    wild()
    caravans()
    aura()
    cores()
    block_models()
    lang()
    print("races data written")


if __name__ == "__main__":
    main()
