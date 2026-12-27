"""Writes the skills mod's en_us lang file and Tensura's ultimate_skills tag from one table (run from the repo root)."""
import json
import pathlib

ULTIMATES = {
    "lucifer": ("Lucifer, Lord of Pride", "The complete reproduction of any ability seen once."),
    "satanael": ("Satanael, Lord of Wrath", "Rage fuses magicules within and around into more: in battle they never run down. Near death, Wrath takes over."),
    "leviathan": ("Leviathan, Lord of Envy", "Wears down the abilities of opponents weaker than the user."),
    "mammon": ("Mammon, Lord of Greed", "The evolution of Greed."),
    "asmodeus": ("Asmodeus, Lord of Lust", "Commands the passage of life and death."),
    "belphegor": ("Belphegor, Lord of Sloth", "Absolute domination over those with wisdom and emotions."),
    "beelzebuth": ("Beelzebuth, Lord of Gluttony", "Absorbs and isolates any energy, even far greater than the user's own; consumes souls."),
    "raphael": ("Raphael, Lord of Wisdom", "Manages the laws of the world: support, analysis and the alteration of skills."),
    "uriel": ("Uriel, Lord of Vows", "Management of space and skills; the Universal Barrier guards the user without a thought."),
    "michael": ("Michael, Lord of Justice", "Control over free will: Castle Guard and Kingly Domination."),
    "gabriel": ("Gabriel, Lord of Patience", "The fixation of states: Snow Crystal, Fixation and Time Stop."),
    "raguel": ("Raguel, Lord of Charity", "Freely manipulates and amplifies all energy."),
    "sariel": ("Sariel, Lord of Hope", "Authority over life and the cycle of reincarnation."),
    "haniel": ("Haniel, Lord of Glory", "Balance of attack and defence; ascertains the enemy's movements and heals all wounds."),
    "metatron": ("Metatron, Lord of Purity", "Purifies energy: spiritrons wielded, magic at half the cost."),
    "sandalphon": ("Sandalphon, Lord of Judgment", "Remove, Dispel, Necrosis, Eraser - and Judgment, once a day."),
    "jibril": ("Jibril, Lord of Rigor", "The target's body suffers all the damage it ever dealt to the opponents it defeated."),
    "melchizedek": ("Melchizedek, Lord of Dominion", "Instantly analyses a target's power and puts it under control."),
    "israfil": ("Israfil, Lord of Trials", "Spatial management; the Distortion Field."),
    "abaddon": ("Abaddon, Lord of Destruction", "Judgment's power, with blows that break barriers and space."),
    "metis": ("Metis, Lord of Retribution", "Spatial management built for combat."),
    "surya": ("Surya, Lord of Brilliance", "Metatron's purification with complete control of spiritrons."),
    "cthugha": ("Cthugha, Lord of Divine Flames", "Cardinal Acceleration, Instant Motion and the connections of spacetime."),
    "cthulhu": ("Cthulhu, Lord of Divine Ice", "Fixation and Absorption."),
    "nodens": ("Nodens, God of Abyss", "Like Lucifer, reproduces any ability seen once."),
    "yog_sothoth": ("Yog-Sothoth, Lord of Spacetime", "Copy, Seize, Infinity Prison and Time Stop."),
    "nyarlathotep": ("Nyarlathotep, Lord of Chaos", "Reaching the truth; probability bent so that attacks pass through."),
    "faust": ("Faust, Lord of Investigation", "Its essence is to reach the ultimate truth."),
    "fortuna": ("Fortuna, Lord of Odds", "Predicts the future more surely than Future Attack Prediction."),
    "agastya": ("Agastya, Book of Prophecy", "Predicts a few seconds into the future."),
    "susanoo": ("Susanoo, Lord of Tyranny", "Counters energy with its own, neutralising it and taking it; steals the enemy's energy into each blow."),
    "amaterasu": ("Amaterasu, Lord of Shimmering Flame", "The body becomes haze that every attack passes through; sunlight and superheated flame."),
    "hastur": ("Hastur, Lord of Starwind", "Weather, sound and wind dominated."),
    "bahamut": ("Bahamut, Lord of Mythical Beasts", "Controls natural influences: interferes with planets and bends gravity across a wide area."),
    "deus_ex_machina": ("Deus Ex Machina, Lord of Machine Gods", "Reverser's powers with total control of minerals: plain armour is useless, the earth becomes any ore."),
    "indra": ("Indra, Lord of Thunderstorm", "Lightning fully controlled; the body itself becomes lightning."),
    "vayu": ("Vayu, Lord of Heavenly Wind", "Speed, the atmosphere, and footholds in the sky."),
    "samael": ("Samael, Lord of Deathly Poison", "Poison made for the target's weakness, and Death for all but the strongest spirits."),
    "azazel": ("Azazel, Lord of Temptation", "The evolution of Seeker and Tempter."),
    "belial": ("Belial, Lord of the Underworld", "Rules the Nihilistic World; its End annihilates all life but the user's allies."),
    "mephisto": ("Mephisto, Lord of Fantasy", "Water and thunder dominated."),
    "angra_mainyu": ("Angra Mainyu, Lord of Vice", "Eternal Twilight: no escape, souls worn down, their anguish its power."),
    "azi_dahaka": ("Azi Dahaka, Lord of Evil Dragons", "Assimilates the power of what it absorbs; the weaker are eaten without resistance."),
    "tsukuyomi": ("Tsukuyomi, Lord of Moonshade", "The evolution of Shadow Striker."),
    "proserpina": ("Proserpina, Queen Worship", "Senses every member of the user's lineage, anywhere."),
    "beelzebub": ("Beelzebub, Lord of Gourmet", "Gourmet's predation and Guardian's defence; ultraspeed regeneration."),
    "grimoire": ("Grimoire, Book of Magic", "Magic learnt and cast without chants."),
    "necronomicon": ("Necronomicon, Book of Magic", "Magic learnt and cast without chants."),
    "mood_maker": ("Mood Maker, Lord of Psychology", "The evolution of Tuner."),
    "true_hero": ("True Hero, Lord of Heroes", "The ultimate balance breaker: luck for the user and their allies."),
    "world_map": ("World Map, Lord of Topography", "Knows the coordinates of any place, and goes there."),
    "terra_mater": ("Terra Mater, Lord of Cosmos", "Leaps across the walls between worlds."),
    "multiple_weapons": ("Multiple Weapons, Lord of Martial Creation", "Materialises god-grade equipment in any form, to use or lend - a few at a time, and none outlive their maker."),
    "shub_niggurath": ("Shub-Niggurath, Lord of Harvest", "Gives your followers skills of your own, unique skills too, and more of them. You keep every skill you give."),
    "orpheus": ("Orpheus, Optimistic Performer", "Strength that climbs without limit in battle, and can be given to others."),
}

MODES = {
    "overview": "Overview",
    "cardinal_acceleration.beam": "Cardinal Acceleration: Beam",
    "cardinal_acceleration.meteor": "Cardinal Acceleration: Meteor",
    "spiritron_ray": "Spiritron Ray",
    "death": "Death",
    "lethal_dose": "Lethal Dose",
    "infinite_eater": "Infinite Eater",
    "nihilistic_end": "Nihilistic End",
    "eraser": "Eraser",
    "remove": "Remove",
    "dispel": "Dispel",
    "necrosis": "Necrosis",
    "judgment": "Judgment",
    "time_stop": "Time Stop",
    "snow_crystal": "Snow Crystal",
    "fixation": "Fixation",
    "eternal_twilight": "Eternal Twilight",
    "kingly_domination": "Kingly Domination",
    "absolute_domination": "Absolute Domination",
    "analyse_control": "Analysis and Control",
    "instant_motion": "Instant Motion",
    "spacetime_leap": "Spacetime Leap",
    "spacetime_connection": "Spacetime Connection",
    "ultra_sense": "Ultra Sense",
    "earth_transmutation": "Earth",
    "amplification": "Amplification",
    "amplified_strike": "Amplification: Strike",
    "conversion": "Conversion",
    "optimist_gift": "Optimist: Gift",
    "retribution": "Retribution",
    "materialise": "Materialise",
    "dismiss": "Dismiss",
}

MESSAGES = {
    "tensura_anotherworld.ultimate.carries": "%s carries: %s",
    "tensura_anotherworld.lucifer.copied": "Seen once, reproduced: %s",
    "tensura_anotherworld.ability.no_target": "Nothing in sight to use it on.",
    "tensura_anotherworld.ability.no_ally": "No ally in sight.",
    "tensura_anotherworld.death.resisted": "%s is a spiritual life-form at the ultimate level - Death does not take it.",
    "tensura_anotherworld.eater.too_strong": "%s exists too strongly to be eaten.",
    "tensura_anotherworld.domination.too_strong": "%s is too powerful to control.",
    "tensura_anotherworld.domination.resisted": "%s holds an ultimate skill and resists.",
    "tensura_anotherworld.domination.done": "%s is under your will.",
    "tensura_anotherworld.analysis.power": "%s: %s EP (yours: %s)",
    "tensura_anotherworld.spacetime.blocked": "Space around you is sealed.",
    "tensura_anotherworld.spacetime.fixed": "Coordinates fixed: %s %s %s",
    "tensura_anotherworld.spacetime.no_coordinates": "No coordinates fixed - sneak to fix them first.",
    "tensura_anotherworld.spacetime.world": "Leaping to: %s",
    "tensura_anotherworld.spacetime.same_world": "Choose another world first (sneak).",
    "tensura_anotherworld.spacetime.no_footing": "No footing there.",
    "tensura_anotherworld.spacetime.designated": "%s designated.",
    "tensura_anotherworld.spacetime.none_designated": "No one designated - sneak while looking at someone.",
    "tensura_anotherworld.spacetime.not_found": "The designated being can't be found.",
    "tensura_anotherworld.sense.none": "No one of your lineage to sense.",
    "tensura_anotherworld.sense.entry": "%s at %s %s %s (%s)",
    "tensura_anotherworld.earth.chosen": "Earth becomes: %s",
    "tensura_anotherworld.earth.no_stone": "That isn't earth or stone.",
    "tensura_anotherworld.amplify.level": "%s amplified to level %s.",
    "tensura_anotherworld.amplify.strike": "Your next blow is amplified x%s.",
    "tensura_anotherworld.conversion.0": "Attack and defence as they are.",
    "tensura_anotherworld.conversion.1": "Attack turned into defence.",
    "tensura_anotherworld.conversion.2": "Defence turned into attack.",
    "tensura_anotherworld.retribution.resisted": "%s holds a higher authority.",
    "tensura_anotherworld.retribution.innocent": "%s has defeated no one.",
    "tensura_anotherworld.manifest.form": "Materialises: %s",
    "effect.tensura_anotherworld.stasis": "Stasis",
    "effect.tensura_anotherworld.degraded": "Degraded",
    "effect.tensura_anotherworld.shattered": "Barriers Shattered",
    "effect.tensura_anotherworld.amplified": "Amplified",
    "message.tensura_anotherworld.ultimate_evolved": "%s has evolved into the ultimate skill %s.",
    "message.tensura_anotherworld.ultimate_gained": "You have acquired the ultimate skill %s.",
}


def main():
    lang = dict(MESSAGES)
    for key, name in MODES.items():
        lang["tensura_anotherworld.skill.mode." + key] = name
    for key, (name, desc) in ULTIMATES.items():
        lang["tensura_anotherworld.skill." + key] = name
        lang["tensura_anotherworld.skill." + key + ".description"] = desc
    out = pathlib.Path("src/main/resources/assets/tensura_anotherworld/lang/en_us.json")
    # the lang file is shared by the whole mod: this script's keys are merged in, the rest kept
    merged = json.loads(out.read_text(encoding="utf-8")) if out.exists() else {}
    merged.update(lang)
    out.write_text(json.dumps(merged, indent=2, ensure_ascii=True) + "\n", encoding="utf-8", newline="\n")
    tag = pathlib.Path("src/main/resources/data/tensura/tags/manascore_skill/skills/ultimate_skills.json")
    tag.write_text(json.dumps({"replace": False, "values": ["tensura_anotherworld:" + k for k in ULTIMATES]}, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(len(ULTIMATES), "ultimates,", len(lang), "lang keys")


if __name__ == "__main__":
    main()
