"""Check the built packs for broken references: python bedrock/test/check_pack.py"""
import json, pathlib, re, sys
from PIL import Image
OUT = pathlib.Path(__file__).resolve().parents[2] / "build/bedrock"
BP, RP = OUT / "Mythica_BP", OUT / "Mythica_RP"
bad = []
data = {p: json.loads(p.read_text(encoding="utf-8")) for r in (BP, RP) for p in r.rglob("*.json")}
data = {p: d for p, d in data.items() if isinstance(d, dict)}
anims, ctrls, geos, renders = set(), set(), {}, set()
for p, d in data.items():
    if "animations" in d: anims |= set(d["animations"])
    if "animation_controllers" in d: ctrls |= set(d["animation_controllers"])
    if "render_controllers" in d: renders |= set(d["render_controllers"])
    for g in d.get("minecraft:geometry", []): geos[g["description"]["identifier"]] = {b["name"] for b in g["bones"]}
def tex(t, who):
    if not t.startswith("textures/misc") and not (RP / f"{t}.png").exists(): bad.append(f"{who}: no texture {t}")
items = data[RP / "textures/item_texture.json"]["texture_data"]; terrain = data[RP / "textures/terrain_texture.json"]["texture_data"]
for k, v in {**items, **terrain}.items(): tex(v["textures"], k)
for p, d in data.items():
    who = p.relative_to(OUT).as_posix()
    if "minecraft:client_entity" in d:
        c = d["minecraft:client_entity"]["description"]
        geo = geos.get(c["geometry"]["default"]) or bad.append(f"{who}: no geometry")
        for t in c["textures"].values(): tex(t, who)
        for a in c["animations"].values():
            if a not in anims | ctrls: bad.append(f"{who}: no animation {a}")
        for a in c["scripts"]["animate"]:
            if (a if isinstance(a, str) else next(iter(a))) not in c["animations"]: bad.append(f"{who}: animate {a}")
        for r in c["render_controllers"]:
            if r not in renders: bad.append(f"{who}: no render controller {r}")
        if "spawn_egg" in c and c["spawn_egg"]["texture"] not in items: bad.append(f"{who}: egg")
        short = c["identifier"].split(":")[1]
        for a in c["animations"].values():
            for b in next((x["animations"][a].get("bones", {}) for x in data.values() if a in x.get("animations", {})), {}):
                if b not in geo: bad.append(f"{who}: {a} moves missing bone {b}")
        ctl = data[RP / f"animation_controllers/{short}.animation_controllers.json"]["animation_controllers"][f"controller.animation.mythica.{short}"]["states"]
        for s in ctl.values():
            for a in s["animations"]:
                if a not in c["animations"]: bad.append(f"{who}: state plays {a}")
            for t in s["transitions"]:
                if next(iter(t)) not in ctl: bad.append(f"{who}: transition {t}")
        if not (BP / f"entities/{short}.json").exists(): bad.append(f"{who}: no behaviour")
    if "minecraft:entity" in d:
        e = d["minecraft:entity"]
        for n, ev in e["events"].items():
            for g in ev.get("add", {}).get("component_groups", []) + ev.get("remove", {}).get("component_groups", []):
                if g not in e["component_groups"]: bad.append(f"{who}: {n} uses missing group {g}")
    if "minecraft:item" in d and d["minecraft:item"]["components"]["minecraft:icon"] not in items: bad.append(f"{who}: icon")
    if "minecraft:attachable" in d:
        for t in d["minecraft:attachable"]["description"]["textures"].values(): tex(t, who)
    if "minecraft:block" in d:
        for t in re.findall(r'"texture": "([^"]+)"', json.dumps(d)):
            if t not in terrain: bad.append(f"{who}: {t}")
    if "sound_definitions" in d:
        for k, v in d["sound_definitions"].items():
            for s in v["sounds"]:
                if not (RP / f"{s['name']}.ogg").exists(): bad.append(f"{who}: {s['name']}")
ids = re.findall(r'"uuid": "([^"]+)"', json.dumps([data[BP / "manifest.json"]["header"], data[BP / "manifest.json"]["modules"], data[RP / "manifest.json"]]))
if len(ids) != len(set(ids)): bad.append("duplicate uuid")
for p in (RP / "textures").rglob("*.png"):
    w, h = Image.open(p).size
    if "block" in p.parts and w != h: bad.append(f"{p.name}: {w}x{h} block texture")
print(f"{len(data)} JSON files, {len(anims)} animations, {len(geos)} models checked")
print("\n".join(bad) if bad else "No broken references.")
sys.exit(bool(bad))
