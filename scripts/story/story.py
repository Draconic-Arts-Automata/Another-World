#!/usr/bin/env python3
"""Turns the readable story in story/*.txt into data/tensura_anotherworld/story/*.json. Run: python scripts/story/story.py"""
import json, pathlib, re, sys
HERE = pathlib.Path(__file__).resolve().parent
OUT = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else HERE.parents[1] / "src/main/resources/data/tensura_anotherworld/story"
WHO = {"wick", "dunmara", "oszra", "tamsin", "sedge", "avarel", "avarel_named", "voice", "wick_lost"}

def rows(name):
    for n, raw in enumerate((HERE / name).read_text(encoding="utf-8").splitlines(), 1):
        if raw.strip() and not raw.startswith("//"):
            yield n, raw

def scenes():
    out, stack = {}, None
    for n, raw in rows("scenes.txt"):
        depth, text = (len(raw) - len(raw.lstrip(" "))) // 4, raw.strip()
        if raw.startswith("# "):
            stack = [out.setdefault(text[2:], [])]
            continue
        del stack[depth + 1:]
        assert len(stack) == depth + 1, f"scenes.txt:{n}: indented too far"
        here = stack[-1]
        if text.startswith("* "):
            m = re.fullmatch(r"\* (.*?)(?: \[(?:do:(\w+)|(\w+))\])?", text)
            reply = {"text": m[1], "lines": []} | ({"do": m[2]} if m[2] else {}) | ({"flag": m[3]} if m[3] else {})
            if not here or "replies" not in here[-1]:
                here.append({"replies": []})
            here[-1]["replies"].append(reply)
            stack.append(reply["lines"])
        elif text.startswith("? "):
            here.append({"if": text[2:], "lines": []})
            stack.append(here[-1]["lines"])
        else:
            who, _, words = text.partition(": ")
            assert who == "-" or who in WHO, f"scenes.txt:{n}: who is {who}?"
            here.append({"text": words} | ({} if who == "-" else {"who": who}))
    return out

def goal(text):
    what, _, title = text.partition(" | ")
    parts = what.removeprefix("any ").split(", ")
    return {"title": title, "any": [dict(zip(("kind", "id"), p.split(" "))) for p in parts]}

def beats(known):
    chapters, out = {}, []
    for n, raw in rows("beats.txt"):
        if raw.startswith("chapter "):
            k, t = raw[8:].split(" | "); chapters[int(k)] = t
        elif raw.startswith("= "):
            f = raw[2:].split(" | ")
            out.append({"id": f[0], "chapter": int(f[1]), "chapter_title": chapters[int(f[1])], "title": f[2], "who": f[3],
                        "when": f[4] if len(f) > 4 else "come", "goals": []})
            assert f[0] in known, f"beats.txt:{n}: no scene {f[0]}"
        else:
            k, v = raw.split(": ", 1)
            if k == "goal": out[-1]["goals"].append(goal(v))
            else:
                assert k in ("journal", "recap", "hint", "hint_who", "hint_scene", "give"), f"beats.txt:{n}: {k}?"
                out[-1][k] = v
    return out

def idle(order):
    out = []
    for n, raw in rows("idle.txt"):
        who, since, until, text = raw.split(" | ", 3)
        assert who in WHO and since in order and (until == "-" or until in order), f"idle.txt:{n}"
        row = {"who": who, "from": since} | ({} if until == "-" else {"until": until})
        if text.startswith("?"):
            flag, text = text[1:].split(" ", 1); row["if"] = flag
        out.append(row | {"text": text})
    return out

s = scenes(); b = beats(s); i = idle({x["id"] for x in b})
OUT.mkdir(parents=True, exist_ok=True)
(OUT / "story.json").write_text(json.dumps({"beats": b, "idle": i, "scenes": s}, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
print(len(s), "scenes", len(b), "beats", len(i), "idle lines")
