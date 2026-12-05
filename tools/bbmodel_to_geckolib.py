"""Convert a Blockbench .bbmodel into GeckoLib assets for the Mythica mod.

Usage:
    python tools/bbmodel_to_geckolib.py <model.bbmodel> <entity_name> [--skip-group hitbox]

Writes into src/main/resources/assets/mythica/:
    geckolib/models/entity/<name>.geo.json
    geckolib/animations/entity/<name>.animation.json
    textures/entity/<name>.png      (the model's first embedded texture)

Conversion follows Blockbench's own Bedrock exporter: X is mirrored for
pivots, cube origins and rotations; up/down face UVs are flipped; animation
keyframes are already stored in Bedrock convention and are copied as-is.
"""

import argparse
import base64
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "mythica")


def num(v):
    v = float(v)
    return int(v) if v.is_integer() else round(v, 4)


def bone_vec(v):
    return [num(-v[0]), num(v[1]), num(v[2])]


def rot_vec(r):
    return [num(-r[0]), num(-r[1]), num(r[2])]


def convert_cube(el, tex_w, tex_h, uv_w, uv_h):
    fr, to = el["from"], el["to"]
    inflate = el.get("inflate", 0)
    cube = {
        "origin": [num(-to[0]), num(fr[1]), num(fr[2])],
        "size": [num(to[i] - fr[i]) for i in range(3)],
    }
    rot = el.get("rotation") or [0, 0, 0]
    if any(rot):
        cube["pivot"] = bone_vec(el.get("origin", [0, 0, 0]))
        cube["rotation"] = rot_vec(rot)
    if inflate:
        cube["inflate"] = num(inflate)
    sx, sy = tex_w / uv_w, tex_h / uv_h
    faces = {}
    for name, face in el["faces"].items():
        if face.get("texture") is None:
            continue
        u1, v1, u2, v2 = face["uv"]
        u1, u2, v1, v2 = u1 * sx, u2 * sx, v1 * sy, v2 * sy
        if name in ("up", "down"):
            out = {"uv": [num(u2), num(v2)], "uv_size": [num(u1 - u2), num(v1 - v2)]}
        else:
            out = {"uv": [num(u1), num(v1)], "uv_size": [num(u2 - u1), num(v2 - v1)]}
        if face.get("rotation"):
            out["uv_rotation"] = face["rotation"]
        faces[name] = out
    cube["uv"] = faces
    if el.get("mirror_uv"):
        cube["mirror"] = True
    return cube


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("bbmodel")
    ap.add_argument("name")
    ap.add_argument("--skip-group", action="append", default=["hitbox"])
    args = ap.parse_args()

    with open(args.bbmodel, encoding="utf8") as f:
        model = json.load(f)

    elements = {e["uuid"]: e for e in model["elements"]}
    tex = model["textures"][0]
    tex_w, tex_h = tex.get("width", model["resolution"]["width"]), tex.get("height", model["resolution"]["height"])
    uv_w, uv_h = tex.get("uv_width", model["resolution"]["width"]), tex.get("uv_height", model["resolution"]["height"])

    bones = []
    bone_names = {}

    def walk(nodes, parent):
        for node in nodes:
            if isinstance(node, str):
                continue
            if node["name"] in args.skip_group:
                continue
            if node["name"] in bone_names.values():
                sys.exit(f"duplicate bone name: {node['name']}")
            bone_names[node["uuid"]] = node["name"]
            bone = {"name": node["name"], "pivot": bone_vec(node.get("origin", [0, 0, 0]))}
            if parent:
                bone["parent"] = parent
            rot = node.get("rotation") or [0, 0, 0]
            if any(rot):
                bone["rotation"] = rot_vec(rot)
            cubes = [
                convert_cube(elements[c], tex_w, tex_h, uv_w, uv_h)
                for c in node["children"]
                if isinstance(c, str) and c in elements and elements[c]["type"] == "cube"
                and elements[c].get("export", True) is not False
            ]
            if cubes:
                bone["cubes"] = cubes
            bones.append(bone)
            walk(node["children"], node["name"])

    walk(model["outliner"], None)

    all_cubes = [e for e in model["elements"] if e["type"] == "cube"]
    lo = [min(e["from"][i] for e in all_cubes) for i in range(3)]
    hi = [max(e["to"][i] for e in all_cubes) for i in range(3)]
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": f"geometry.{args.name}",
                "texture_width": tex_w,
                "texture_height": tex_h,
                "visible_bounds_width": num(max(hi[0] - lo[0], hi[2] - lo[2]) / 16 + 2),
                "visible_bounds_height": num((hi[1] - lo[1]) / 16 + 2),
                "visible_bounds_offset": [0, num((hi[1] + lo[1]) / 32), 0],
            },
            "bones": bones,
        }],
    }

    anims = {}
    for a in model.get("animations", []):
        loop = {"loop": True, "once": False, "hold": "hold_on_last_frame"}[a.get("loop", "once")]
        out_bones = {}
        for uuid, animator in a.get("animators", {}).items():
            name = bone_names.get(uuid)
            if name is None or animator.get("type", "bone") != "bone":
                continue
            channels = {}
            for kf in sorted(animator["keyframes"], key=lambda k: k["time"]):
                dp = kf["data_points"][0]
                vec = [num(dp[k]) for k in ("x", "y", "z")]
                key = f"{num(kf['time'])}" if isinstance(num(kf["time"]), int) else str(num(kf["time"]))
                key = f"{float(key):.4f}".rstrip("0").rstrip(".") if "." in key else f"{key}.0"
                entry = {"post": vec}
                interp = kf.get("interpolation", "linear")
                if interp == "catmullrom":
                    entry["lerp_mode"] = "catmullrom"
                elif interp == "step":
                    entry = {"pre": vec, "post": vec}
                channels.setdefault(kf["channel"], {})[key] = entry
            if channels:
                out_bones[name] = channels
        anims[a["name"]] = {"loop": loop, "animation_length": num(a["length"]), "bones": out_bones}

    paths = {
        "geo": os.path.join(ASSETS, "geckolib", "models", "entity", f"{args.name}.geo.json"),
        "anim": os.path.join(ASSETS, "geckolib", "animations", "entity", f"{args.name}.animation.json"),
        "tex": os.path.join(ASSETS, "textures", "entity", f"{args.name}.png"),
    }
    for p in paths.values():
        os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(paths["geo"], "w", encoding="utf8") as f:
        json.dump(geo, f, separators=(",", ":"))
    with open(paths["anim"], "w", encoding="utf8") as f:
        json.dump({"format_version": "1.8.0", "animations": anims}, f, indent=1)

    source = tex.get("source", "")
    if source.startswith("data:image/png;base64,"):
        with open(paths["tex"], "wb") as f:
            f.write(base64.b64decode(source.split(",", 1)[1]))
    else:
        side = os.path.join(os.path.dirname(args.bbmodel), tex["name"])
        with open(side, "rb") as src, open(paths["tex"], "wb") as dst:
            dst.write(src.read())

    print(f"{len(bones)} bones, {sum(len(b.get('cubes', [])) for b in bones)} cubes, "
          f"{len(anims)} animations: {', '.join(anims)}")
    for p in paths.values():
        print(" ", os.path.relpath(p, ROOT), os.path.getsize(p), "bytes")


if __name__ == "__main__":
    main()
