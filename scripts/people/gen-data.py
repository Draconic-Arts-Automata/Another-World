"""Writes the People mod's race data and lang file from one table (run from the repo root)."""
import json
import pathlib

SKIN_LIGHT = ["#F6D7C3", "#F1C9A5", "#E0AC69", "#C68642", "#8D5524", "#5C3A21"]
HAIR = ["#1B1B1B", "#3B2416", "#6A4E2A", "#A0703A", "#D9B46A", "#E8D27A", "#B03A2E", "#D7D7D7"]
EYES = ["#3A7D44", "#2E5E9E", "#5B3A1E", "#7A7A7A", "#2F2F2F"]

RACES = {
    "human": dict(traveller=6, villagers=True, beard=0.3, body="tensura:human", skin_tones=SKIN_LIGHT, hair_colors=HAIR, eye_colors=EYES,
                  male_names=["Alan", "Ken", "Edwin", "Corin", "Darius", "Elric", "Bernard", "Roy", "Owen", "Tomas", "Lucas", "Hans"],
                  female_names=["Elen", "Lia", "Anna", "Mira", "Sara", "Clara", "Ines", "Rosa", "Mai", "Nell", "Greta", "Ilse"],
                  family_names=["Brooks", "Falkner", "Weston", "Ashford", "Hale", "Marlow", "Ingram", "Dorn", "Ferris", "Vale"]),
    "elf": dict(traveller=2, body="tensura:elf", skin_tones=["#F6E3D3", "#F1D2BB", "#E7C3A3"],
                hair_colors=["#F2E6A0", "#E8D27A", "#D7D7D7", "#8FB36A", "#C9A0DC"], eye_colors=["#3A7D44", "#5CB8B2", "#7FA6D9"],
                male_names=["Aelir", "Thalion", "Erevan", "Faelar", "Ilyndor", "Soveliss", "Aerendil", "Galinndan"],
                female_names=["Aerith", "Elaria", "Lianne", "Sylwen", "Naivara", "Thessa", "Ielenia", "Quelenna"],
                family_names=["Amakiir", "Galanodel", "Liadon", "Siannodel", "Xiloscient"]),
    "dwarf": dict(traveller=2, beard=1.0, body="tensura:dwarf", skin_tones=["#E0AC69", "#C68642", "#D9A066", "#B0764A"],
                  hair_colors=["#3B2416", "#6A4E2A", "#B03A2E", "#D7D7D7", "#1B1B1B"], eye_colors=EYES,
                  male_names=["Grom", "Dain", "Balder", "Orsik", "Borin", "Thrain", "Durik", "Harbek", "Rurik"],
                  female_names=["Hilda", "Brunna", "Dagna", "Kathra", "Mardred", "Riswynn", "Vistra", "Gunnloda"],
                  family_names=["Ironfist", "Stonebeard", "Deepdelver", "Hammerfall", "Coppervein"]),
    "beastfolk": dict(traveller=3, beard=0.15, body="tensura:beastfolk", skin_tones=SKIN_LIGHT[:5], hair_colors=HAIR,
                      eye_colors=["#C9A227", "#3A7D44", "#5B3A1E", "#2E5E9E"], animals=["wolf", "fox", "cat", "tiger", "rabbit", "bear"],
                      male_names=["Garreth", "Volk", "Fenrik", "Sorin", "Kaldr", "Rauk", "Torvin", "Brann"],
                      female_names=["Ylva", "Saffi", "Rena", "Kira", "Mio", "Yena", "Tasha", "Lyra"],
                      family_names=["Fang", "Mane", "Claw", "Swift", "Howl"]),
    "goblin": dict(body="tensura:goblin", skin_tones=["#6E8B3D", "#7FA34A", "#5C7A33"],
                   hair_colors=["#1B1B1B", "#3B2416", "#2A3A1A"], eye_colors=["#C9A227", "#B03A2E"],
                   male_names=["Grik", "Snag", "Burk", "Ratch", "Nubb", "Krell", "Zug", "Plib"],
                   female_names=["Grisha", "Nettle", "Rikka", "Snibb", "Tikka", "Vix"], family_names=[]),
    "orc": dict(body="tensura:orc", skin_tones=["#8A9A5B", "#7A8A4B", "#9AA66B"],
                hair_colors=["#1B1B1B", "#3B2416"], eye_colors=["#B03A2E", "#C9A227"],
                male_names=["Bulg", "Gorg", "Brug", "Durg", "Harg", "Morg", "Thrug", "Zurg"],
                female_names=["Gerda", "Brugga", "Mogra", "Ursa", "Haga", "Torna"], family_names=[]),
    "lizardman": dict(body="tensura:lizardman", skin_tones=["#4E7A4A", "#3E6A5A", "#6A8A3A", "#5A6A8A"],
                      hair_colors=["#2A3A1A", "#1B2B3B"], eye_colors=["#C9A227", "#E07A2A"],
                      male_names=["Ssark", "Kesh", "Vorak", "Thessk", "Raszk", "Ulgrim"],
                      female_names=["Soka", "Mika", "Tora", "Shiki", "Naga", "Riku"], family_names=[]),
    "ogre": dict(body="tensura:ogre", skin_tones=["#E0AC69", "#C68642", "#D98E70", "#B05A4A"],
                 hair_colors=["#B03A2E", "#1B1B1B", "#D7D7D7", "#C9A0DC", "#3B2416"], eye_colors=["#B03A2E", "#C9A227", "#7A2A5A"],
                 male_names=["Akira", "Daichi", "Haruto", "Kaito", "Renji", "Sora", "Takeru", "Yuto"],
                 female_names=["Akane", "Hana", "Kaede", "Mio", "Rin", "Sakura", "Tsubaki", "Yui"], family_names=[]),
    "otherworlder": dict(body="tensura:human", skin_tones=SKIN_LIGHT, hair_colors=HAIR, eye_colors=EYES,
                         male_names=["Haruki", "Sota", "Daniel", "Leo", "Minato", "Ethan", "Yuki", "Kai"],
                         female_names=["Hina", "Emma", "Aoi", "Sofia", "Mei", "Lily", "Nanami", "Chloe"],
                         family_names=["Sato", "Suzuki", "Tanaka", "Smith", "Muller", "Rossi", "Kim", "Garcia"]),
}

LANG = {
    "tensura_anotherworld.otherworlder.arrived": "The summoning was incomplete: %s, a child from another world, stands in the circle. Their magicules are unstable.",
    "tensura_anotherworld.otherworlder.lost": "%s's magicules have run wild one last time.",
    "tensura_anotherworld.otherworlder.saved": "A greater elemental of %2$s comes to dwell in %1$s. Their magicules are calm at last.",
    "tensura_anotherworld.otherworlder.grown": "%s, who came from another world, is grown. The unique skill %s wakes in them.",
    "tensura_anotherworld.otherworlder.stable": "Nothing unstable to calm.",
    "tensura_anotherworld.otherworlder.no_trial": "The spirits will only answer one who has passed the Colossus's trial.",
    "tensura_anotherworld.otherworlder.not_at_path": "Bring the child to the Labyrinth's Praying Path.",
}

# the people's own words are the nations framework's (its lang file); SlimePack adds its races and the otherworlders'
SCREEN = {
    "screen.tensura_anotherworld.people.unstable": "Their magicules are unstable (%s%%) - a spirit could calm them",
    "screen.tensura_anotherworld.people.gift": "Unique skill: %s",
    "screen.nations.people.action.spirit": "Ask a spirit",
}
for r, n in {"human": "Human", "elf": "Elf", "dwarf": "Dwarf", "beastfolk": "Beastfolk", "goblin": "Goblin", "orc": "Orc",
             "lizardman": "Lizardman", "ogre": "Ogre", "otherworlder": "Otherworlder"}.items():
    SCREEN["tensura_anotherworld.race." + r] = n
LANG.update(SCREEN)


def main():
    root = pathlib.Path("src/main/resources")
    out = root / "data/tensura_anotherworld/people/race"
    out.mkdir(parents=True, exist_ok=True)
    for name, data in RACES.items():
        data = {k: v for k, v in data.items() if v != []}
        (out / f"{name}.json").write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")
    lang = root / "assets/tensura_anotherworld/lang/en_us.json"
    lang.parent.mkdir(parents=True, exist_ok=True)
    # the lang file is shared by the whole mod: this script's keys are merged in, the rest kept
    merged = json.loads(lang.read_text(encoding="utf-8")) if lang.exists() else {}
    merged.update(LANG)
    lang.write_text(json.dumps(merged, indent=2, ensure_ascii=True) + "\n", encoding="utf-8", newline="\n")
    print(len(RACES), "races,", len(LANG), "lang keys")


if __name__ == "__main__":
    main()
