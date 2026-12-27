"""Build Mythica for Minecraft: Bedrock Edition as one .mcaddon file.

    python bedrock/build.py

The models, animations, textures and sounds come straight from the Java mod's resources, so both
editions stay in step. The story lives in bedrock/scripts/. Output: build/bedrock/.
"""
import json
import pathlib
import shutil
import uuid
import zipfile

from PIL import Image

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
JAVA = ROOT / "src/main/resources/assets/mythica"
OUT = ROOT / "build/bedrock"
BP, RP = OUT / "Mythica_BP", OUT / "Mythica_RP"

VERSION = [0, 1, 0]
MIN_ENGINE = [1, 26, 30]          # first release with stable custom dimensions
SERVER_API, UI_API = "2.8.0", "2.1.0"


def uid(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "https://github.com/dasunsucharith/mythica-mod/bedrock/" + name))


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(data if isinstance(data, str) else json.dumps(data, indent=1, ensure_ascii=False), encoding="utf-8")


def copy(src, dst):
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)


# ---------------------------------------------------------------- creatures

ELF_JOBS = ["baker", "lamplighter", "mechanic", "toymaker", "wrapper"]
ELF_TEXTURES = [f"elf/{job}_{sex}_{look}" for job in ELF_JOBS for sex in ("male", "female") for look in (0,)]


def job(i):
    return f"math.floor(query.variant / 2) == {i}"


MALE, FEMALE = "math.mod(query.variant, 2) == 0", "math.mod(query.variant, 2) == 1"
NPC, FOE, BOSS = "npc", "foe", "boss"

# name: kind, (width, height), health, speed, damage, poses that can be held, parts shown only when...
CREATURES = {
    "pip": dict(name="Pip", kind=NPC, box=(0.6, 1.25), hp=20, speed=0.3, textures=["pip"], follow=True,
                poses=["talk", "tinker", "hurt_idle"], parts={"hand_hammer": "query.property('mythica:pose') == 'tinker'",
                                                             "belt_hammer": "query.property('mythica:pose') != 'tinker'"}),
    "pug": dict(name="Chico", kind=NPC, box=(0.6, 0.85), hp=30, speed=0.32, textures=["pug/red"], follow=True,
                poses=["sit", "sleep"], parts={"santa_hat": "1.0"}),
    "elf": dict(name="Elf", kind=NPC, box=(0.6, 1.25), hp=20, speed=0.25, textures=ELF_TEXTURES, wander=True,
                poses=["talk", "work_hammer", "work_wrench", "work_wrap", "work_light"],
                parts={"outfit_m": MALE, "hair_m": MALE, "outfit_f": FEMALE, "hair_f": FEMALE, "braid_right": FEMALE,
                       "braid_left": FEMALE, "apron": job(0), "tray": "0.0", "goggles": job(2),
                       "tool_hammer": job(3), "tool_wrench": job(2), "tool_lantern": job(1), "tool_ribbon": job(4)}),
    "santa": dict(name="Santa Claus", kind=NPC, box=(0.8, 1.9), hp=100, speed=0.22, textures=["santa"],
                  poses=["captive", "cast"]),
    "reindeer": dict(name="Reindeer", kind=NPC, box=(1.2, 1.9), hp=30, speed=0.28, textures=["reindeer"],
                     poses=["injured", "airborne"], parts={"bandage": "query.property('mythica:pose') == 'injured'"}),
    "sleigh": dict(name="Santa's Sleigh", kind=NPC, box=(2.4, 1.6), hp=100, speed=0, textures=["sleigh"],
                   poses=["crashed", "ride"], still=True, seats=True),
    "krampling": dict(name="Krampling", kind=NPC, box=(0.6, 1.1), hp=20, speed=0.22, textures=["krampling"], wander=True,
                      poses=["tantrum", "sulk"]),
    "nutcracker": dict(name="Nutcracker Guard", kind="guard", box=(0.8, 2.2), hp=60, speed=0.28, damage=8,
                       textures=["nutcracker/male", "nutcracker/female"], poses=["dormant"],
                       parts={"beard": MALE, "moustache": MALE, "hair": FEMALE, "bow": FEMALE}),
    "deer": dict(name="Deer", kind="animal", box=(0.95, 1.6), hp=14, speed=0.25, textures=["deer"], poses=[]),
    "snow_fairy": dict(name="Snow Fairy", kind="flyer", box=(0.4, 0.7), hp=10, speed=0.12, textures=["snow_fairy"],
                       poses=[], blend=True, move="fly", always=["flutter"]),
    "aurora_wisp": dict(name="Aurora Wisp", kind="flyer", box=(0.5, 0.7), hp=4, speed=0.14, blend=True, move="fly",
                        textures=[f"aurora_wisp/{c}" for c in ("green", "teal", "violet", "rose")], poses=[]),
    "frost_goblin": dict(name="Frost Goblin", kind=FOE, box=(0.6, 1.35), hp=24, speed=0.3, damage=9, move="run",
                         textures=["frost_goblin"], poses=[]),
    "shadow_imp": dict(name="Shadow Imp", kind=FOE, box=(0.55, 1.05), hp=20, speed=0.32, damage=8, move="run",
                       textures=["shadow_imp"], poses=[], blend=True),
    "shadow_crow": dict(name="Shadow Crow", kind="crow", box=(0.9, 0.7), hp=2, speed=0.2, textures=["shadow_crow"],
                        poses=["dive"], idle="fly", move="fly"),
    "yeti": dict(name="Frost-Cursed Yeti", kind=BOSS, box=(1.7, 3.4), hp=200, speed=0.27, damage=22, reach=2.2,
                 textures=["yeti/female", "yeti/male", "yeti/cub"], poses=["stuck", "sit"],
                 parts={"horns": "query.variant == 1", "tuft": "query.variant == 0", "braid": "query.variant == 0",
                        "collar": "query.property('mythica:stage') > 0", "crystal_front": "query.property('mythica:stage') > 0",
                        "crystal_right": "query.property('mythica:stage') > 1", "crystal_left": "query.property('mythica:stage') > 2"}),
    "goblin_chief": dict(name="Chief Snaggletooth", kind=BOSS, box=(1.4, 2.6), hp=350, speed=0.26, damage=24, reach=1.8,
                         textures=["goblin_chief"], poses=["sulk"], parts={"held_bomb": "0.0"}),
    "krampus": dict(name="Krampus", kind=BOSS, box=(1.6, 4.0), hp=700, speed=0.29, damage=34, reach=2.2,
                    textures=["krampus"], poses=[]),
}


def creature(cid, c):
    full = f"mythica:{cid}"
    geo = json.loads((JAVA / f"geckolib/models/entity/{cid}.geo.json").read_text(encoding="utf-8"))
    desc = geo["minecraft:geometry"][0]["description"]
    desc["identifier"] = f"geometry.mythica.{cid}"
    # Generous culling boxes, so nothing vanishes at the edge of the screen mid-animation.
    desc["visible_bounds_width"] = max(6, desc["visible_bounds_width"] * 2)
    desc["visible_bounds_height"] = max(5, desc["visible_bounds_height"] * 1.5)
    bones = {b["name"] for b in geo["minecraft:geometry"][0]["bones"]}
    write(RP / f"models/entity/{cid}.geo.json", geo)

    src = json.loads((JAVA / f"geckolib/animations/entity/{cid}.animation.json").read_text(encoding="utf-8"))["animations"]
    anims = {f"animation.mythica.{cid}.{k}": v for k, v in src.items()}
    head = "h_head" if "h_head" in bones else "head"
    if head in bones:
        anims[f"animation.mythica.{cid}.look"] = {"loop": True, "bones": {head: {
            "rotation": ["query.target_x_rotation", "query.target_y_rotation", 0]}}}
    write(RP / f"animations/{cid}.animation.json", {"format_version": "1.8.0", "animations": anims})

    idle, move = c.get("idle", "idle"), c.get("move", "walk")
    if move not in src:
        move = idle
    for pose in c["poses"] + [idle, move]:
        assert pose in src, (cid, pose)
    for part in c.get("parts", {}):
        assert part in bones, (cid, part)
    posed = c["poses"]
    pose_query = "query.property('mythica:pose')"
    moving = "query.ground_speed > 0.3" if c["kind"] not in ("flyer", "crow") else "query.modified_move_speed > 0.05"
    states = {
        "idle": {"animations": ["idle"], "transitions": [{p: f"{pose_query} == '{p}'"} for p in posed] + [{"moving": moving}],
                 "blend_transition": 0.2},
        "moving": {"animations": ["move"], "transitions": [{p: f"{pose_query} == '{p}'"} for p in posed] + [{"idle": f"!({moving})"}],
                   "blend_transition": 0.2},
    }
    for p in posed:
        states[p] = {"animations": [p], "transitions": [{"idle": f"{pose_query} != '{p}'"}], "blend_transition": 0.2}
    control = f"controller.animation.mythica.{cid}"
    write(RP / f"animation_controllers/{cid}.animation_controllers.json",
          {"format_version": "1.10.0", "animation_controllers": {control: {"initial_state": "idle", "states": states}}})

    short = {k: f"animation.mythica.{cid}.{k}" for k in src}
    short.update(idle=f"animation.mythica.{cid}.{idle}", move=f"animation.mythica.{cid}.{move}", ctrl=control)
    animate = ["ctrl"] + [a for a in ("blink",) if a in src] + c.get("always", [])
    if head in bones:
        short["look"] = f"animation.mythica.{cid}.look"
        animate.append({"look": f"{pose_query} == 'none'"})

    textures = {}
    for i, t in enumerate(c["textures"]):
        copy(JAVA / f"textures/entity/{t}.png", RP / f"textures/mythica/entity/{t}.png")
        textures["default" if i == 0 else f"t{i}"] = f"textures/mythica/entity/{t}"
    render = f"controller.render.mythica.{cid}"
    controller = {"geometry": "Geometry.default", "materials": [{"*": "Material.default"}]}
    if len(textures) > 1:
        controller["arrays"] = {"textures": {"Array.skins": [f"Texture.{k}" for k in textures]}}
        controller["textures"] = ["Array.skins[query.variant]"]
    else:
        controller["textures"] = ["Texture.default"]
    if c.get("parts"):
        controller["part_visibility"] = [{"*": True}] + [{k: v} for k, v in c["parts"].items()]
    write(RP / f"render_controllers/{cid}.render_controllers.json",
          {"format_version": "1.10.0", "render_controllers": {render: controller}})

    client = {
        "identifier": full,
        "materials": {"default": "entity_alphablend" if c.get("blend") else "entity_alphatest"},
        "textures": textures,
        "geometry": {"default": f"geometry.mythica.{cid}"},
        "animations": short,
        "scripts": {"animate": animate},
        "render_controllers": [render],
    }
    egg = JAVA / f"textures/item/{cid}_spawn_egg.png"
    if egg.exists():
        copy(egg, RP / f"textures/mythica/item/{cid}_spawn_egg.png")
        ITEM_TEXTURES[f"mythica_{cid}_egg"] = f"textures/mythica/item/{cid}_spawn_egg"
        client["spawn_egg"] = {"texture": f"mythica_{cid}_egg", "texture_index": 0}
    write(RP / f"entity/{cid}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": client}})
    write(BP / f"entities/{cid}.json", behaviour(cid, c, egg.exists()))
    LANG[f"entity.{full}.name"] = c["name"]
    LANG[f"item.spawn_egg.entity.{full}.name"] = f"{c['name']} Spawn Egg"


def behaviour(cid, c, has_egg):
    kind = c["kind"]
    w, h = c["box"]
    no_damage = {"triggers": [{"cause": "all", "deals_damage": "no"}]}
    comp = {
        "minecraft:type_family": {"family": ["mythica", cid] + {
            FOE: ["mythica_foe", "monster", "mob"], BOSS: ["mythica_foe", "monster", "mob"], "crow": ["mythica_foe", "mob"],
            "guard": ["mythica_friend", "mob"], "animal": ["mob", "animal"], "flyer": ["mythica_friend", "mob"],
        }.get(kind, ["mythica_friend", "mob"])},
        "minecraft:collision_box": {"width": w, "height": h},
        "minecraft:health": {"value": c["hp"], "max": c["hp"]},
        "minecraft:movement": {"value": c["speed"]},
        "minecraft:physics": {},
        "minecraft:pushable": {"is_pushable": kind in (FOE, "animal"), "is_pushable_by_piston": False},
        "minecraft:nameable": {"always_show": False, "allow_name_tag_renaming": False},
        "minecraft:breathable": {"total_supply": 15, "suffocate_time": 0, "breathes_water": True},
        "minecraft:persistent": {},
        "minecraft:variant": {"value": 0},
        "minecraft:conditional_bandwidth_optimization": {},
    }
    groups = {f"mythica:variant_{i}": {"minecraft:variant": {"value": i}} for i in range(1, len(c["textures"]))}
    events = {f"mythica:variant_{i}": {"add": {"component_groups": [f"mythica:variant_{i}"]}} for i in range(1, len(c["textures"]))}
    events["mythica:noop"] = {}
    walk = {
        "minecraft:movement.basic": {},
        "minecraft:jump.static": {},
        "minecraft:navigation.walk": {"can_path_over_water": True, "avoid_damage_blocks": True, "can_open_doors": True,
                                      "can_pass_doors": True, "avoid_water": True},
        "minecraft:behavior.float": {"priority": 0},
    }
    look = {"minecraft:behavior.look_at_player": {"priority": 8, "look_distance": 10, "probability": 0.05},
            "minecraft:behavior.random_look_around": {"priority": 9}}
    talk = {"minecraft:interact": {"interactions": [{"interact_text": "action.interact.mythica", "swing": True,
                                                    "on_interact": {"event": "mythica:noop", "target": "self"}}]}}

    def fight(speed_up=1.15):
        return {
            "minecraft:attack": {"damage": c["damage"]},
            "minecraft:follow_range": {"value": 64, "max": 64},
            "minecraft:behavior.melee_box_attack": {"priority": 3, "speed_multiplier": speed_up, "track_target": True,
                                                    "horizontal_reach": c.get("reach", 0.8)},
            "minecraft:behavior.random_stroll": {"priority": 7, "speed_multiplier": 0.8},
        }

    def hunt(family, extra=()):
        return {
            "minecraft:behavior.hurt_by_target": {"priority": 1, "entity_types": [{"filters": {
                "test": "is_family", "subject": "other", "value": family}}]},
            "minecraft:behavior.nearest_attackable_target": {"priority": 2, "must_see": False, "reselect_targets": True,
                "within_radius": 48, "entity_types": [{"filters": {"test": "is_family", "subject": "other", "value": f},
                                                       "max_dist": d} for f, d in ((family, 48),) + tuple(extra)]},
        }

    if kind == NPC:
        comp["minecraft:damage_sensor"] = no_damage
        comp["minecraft:knockback_resistance"] = {"value": 1.0}
        comp.update(talk)
        if c.get("still"):
            comp["minecraft:movement.basic"] = {}
        else:
            comp.update(walk)
            comp.update(look)
        if c.get("follow"):
            comp["minecraft:tameable"] = {"probability": 1.0, "tame_items": "barrier", "tame_event": {"event": "mythica:tamed", "target": "self"}}
            groups["mythica:tamed"] = {"minecraft:is_tamed": {}, "minecraft:behavior.follow_owner": {
                "priority": 4, "speed_multiplier": 1.3, "start_distance": 6, "stop_distance": 3, "can_teleport": True}}
            groups["mythica:stay"] = {"minecraft:movement": {"value": 0.0}}
            events["mythica:tamed"] = {"add": {"component_groups": ["mythica:tamed"]}}
            events["mythica:stay"] = {"add": {"component_groups": ["mythica:stay"]}}
            events["mythica:go"] = {"remove": {"component_groups": ["mythica:stay"]}}
        if c.get("wander"):
            groups["mythica:wander"] = {"minecraft:behavior.random_stroll": {"priority": 7, "speed_multiplier": 0.8, "xz_dist": 6},
                                        "minecraft:home": {"restriction_type": "random_movement", "restriction_radius": 14}}
            events["mythica:wander"] = {"add": {"component_groups": ["mythica:wander"]}}
        if c.get("seats"):
            groups["mythica:seats"] = {"minecraft:rideable": {
                "seat_count": 4, "family_types": ["player"], "interact_text": "action.interact.ride.horse",
                "seats": [{"position": [x, 0.75, z], "min_rider_count": 0, "max_rider_count": 4}
                          for x, z in ((0.4, 0.1), (-0.4, 0.1), (0.4, -0.7), (-0.4, -0.7))]}}
            events["mythica:seats"] = {"add": {"component_groups": ["mythica:seats"]}}
    elif kind in (FOE, BOSS):
        comp.update(walk)
        comp.update(look)
        comp["minecraft:experience_reward"] = {"on_death": 5 if kind == FOE else 100}
        war = fight() | hunt("player", (("nutcracker", 10),))
        if kind == FOE:
            comp.update(war)
        else:
            comp["minecraft:knockback_resistance"] = {"value": 1.0}
            comp["minecraft:variable_max_auto_step"] = {"base_value": 1.0625, "jump_prevented_value": 0.5625}
            groups["mythica:fight"] = war | {"minecraft:boss": {"should_darken_sky": cid == "krampus", "hud_range": 60, "name": c["name"]}}
            groups["mythica:calm"] = {"minecraft:damage_sensor": no_damage} | talk
            groups["mythica:hold"] = {"minecraft:movement": {"value": 0.0}}
            events["mythica:fight"] = {"add": {"component_groups": ["mythica:fight"]}}
            events["mythica:calm"] = {"remove": {"component_groups": ["mythica:fight"]}, "add": {"component_groups": ["mythica:calm"]}}
            events["mythica:hold"] = {"add": {"component_groups": ["mythica:hold"]}}
            events["mythica:go"] = {"remove": {"component_groups": ["mythica:hold"]}}
            # A spawn egg gives you a fight straight away; the story spawns its bosses calm first.
            events["minecraft:entity_spawned"] = {"add": {"component_groups": ["mythica:fight"]}}
            events["mythica:story"] = {}
        if cid == "yeti":
            comp["minecraft:scale"] = {"value": 1.0}
            groups["mythica:variant_2"]["minecraft:scale"] = {"value": 0.45}
    elif kind == "guard":
        comp.update(walk)
        comp.update(look)
        comp.update(talk)
        comp["minecraft:damage_sensor"] = no_damage
        comp["minecraft:knockback_resistance"] = {"value": 1.0}
        groups["mythica:wound"] = fight() | hunt("mythica_foe")
        events["mythica:wound"] = {"add": {"component_groups": ["mythica:wound"]}}
        events["mythica:rest"] = {"remove": {"component_groups": ["mythica:wound"]}}
    elif kind == "animal":
        comp.update(walk)
        comp.update(look)
        comp["minecraft:behavior.panic"] = {"priority": 1, "speed_multiplier": 1.4}
        comp["minecraft:behavior.random_stroll"] = {"priority": 6, "speed_multiplier": 0.8}
        comp["minecraft:leashable"] = {}
    elif kind == "flyer":
        comp.update({
            "minecraft:can_fly": {}, "minecraft:flying_speed": {"value": 0.08},
            "minecraft:physics": {"has_gravity": False},
            "minecraft:movement.hover": {}, "minecraft:jump.static": {},
            "minecraft:navigation.hover": {"can_path_over_water": True, "can_path_from_air": True},
            "minecraft:behavior.random_hover": {"priority": 5, "xz_dist": 8, "y_dist": 4, "y_offset": -1, "interval": 1,
                                                "hover_height": [2, 6]},
            "minecraft:damage_sensor": {"triggers": [{"cause": "fall", "deals_damage": "no"}]},
        }, **look)
    elif kind == "crow":          # flown by the story script
        comp["minecraft:physics"] = {"has_gravity": False, "has_collision": False}
        comp["minecraft:can_fly"] = {}
        comp["minecraft:movement.basic"] = {}

    entity = {
        "description": {
            "identifier": f"mythica:{cid}", "is_spawnable": has_egg and kind != "crow", "is_summonable": True,
            "properties": {
                "mythica:pose": {"type": "enum", "values": ["none"] + c["poses"] if c["poses"] else ["none", "still"],
                                 "default": "none", "client_sync": True},
                "mythica:stage": {"type": "int", "range": [0, 10], "default": 0, "client_sync": True},
            },
        },
        "component_groups": groups, "components": comp, "events": events,
    }
    return {"format_version": "1.21.0", "minecraft:entity": entity}


# ---------------------------------------------------------------- items

ITEM_TEXTURES, LANG, TERRAIN, BLOCK_SOUNDS = {}, {}, {}, {}

ARMOUR = {   # piece: (icon suffixes, slot, geometry, layer variable, texture folder)
    "helmet": ("slot.armor.head", "helmet", "helmet_layer_visible", "humanoid"),
    "chestplate": ("slot.armor.chest", "chestplate", "chest_layer_visible", "humanoid"),
    "leggings": ("slot.armor.legs", "leggings", "leg_layer_visible", "humanoid_leggings"),
    "boots": ("slot.armor.feet", "boots", "boot_layer_visible", "humanoid"),
}
ELF_NAMES = {"helmet": ("elf_hat", "Elf-Forged Hat"), "chestplate": ("elf_tunic", "Elf-Forged Tunic"),
             "leggings": ("elf_leggings", "Elf-Forged Leggings"), "boots": ("elf_boots", "Elf-Forged Boots")}
PROTECTION = {"elf": (3, 7, 5, 2), "starlight": (3, 8, 6, 3)}
ENCHANT_SLOT = {"helmet": "armor_head", "chestplate": "armor_torso", "leggings": "armor_legs", "boots": "armor_feet"}


def item(iid, label, components, category="items", icon=None):
    icon = icon or iid
    copy(JAVA / f"textures/item/{icon}.png", RP / f"textures/mythica/item/{icon}.png")
    ITEM_TEXTURES[f"mythica_{iid}"] = f"textures/mythica/item/{icon}"
    LANG[f"item.mythica:{iid}"] = label
    write(BP / f"items/{iid}.json", {"format_version": "1.21.50", "minecraft:item": {
        "description": {"identifier": f"mythica:{iid}", "menu_category": {"category": category}},
        "components": {"minecraft:icon": f"mythica_{iid}", "minecraft:display_name": {"value": f"item.mythica:{iid}"}} | components}})


def items():
    one = {"minecraft:max_stack_size": 1}
    glow = {"minecraft:glint": True}
    item("sleigh_bell", "Sleigh Bell", one | glow)
    item("star_fragment", "Star Fragment", {"minecraft:max_stack_size": 16} | glow)
    item("candy_cane_sword", "Candy Cane Sword", one | {
        "minecraft:hand_equipped": True, "minecraft:damage": 13, "minecraft:can_destroy_in_creative": False,
        "minecraft:enchantable": {"slot": "sword", "value": 22}, "minecraft:tags": {"tags": ["minecraft:is_sword"]}}, "equipment")
    for family, names in (("elf", ELF_NAMES),
                          ("starlight", {p: (f"starlight_{p}", f"Starlight {p.title()}") for p in ARMOUR})):
        for sub in ("humanoid", "humanoid_leggings"):
            copy(JAVA / f"textures/entity/equipment/{sub}/{family}.png", RP / f"textures/mythica/armor/{family}_{sub}.png")
        for (piece, (slot, geo, layer, sheet)), protection in zip(ARMOUR.items(), PROTECTION[family]):
            iid, label = names[piece]
            item(iid, label, one | {"minecraft:wearable": {"slot": slot, "protection": protection},
                                    "minecraft:enchantable": {"slot": ENCHANT_SLOT[piece], "value": 22}}, "equipment")
            write(RP / f"attachables/{iid}.json", {"format_version": "1.8.0", "minecraft:attachable": {"description": {
                "identifier": f"mythica:{iid}",
                "materials": {"default": "armor", "enchanted": "armor_enchanted"},
                "textures": {"default": f"textures/mythica/armor/{family}_{sheet}", "enchanted": "textures/misc/enchanted_item_glint"},
                "geometry": {"default": f"geometry.humanoid.armor.{geo}"},
                "scripts": {"parent_setup": f"variable.{layer} = 0.0;"},
                "render_controllers": ["controller.render.armor"]}}})


# ---------------------------------------------------------------- blocks

def block(bid, label, faces, sound="wood", light=0, hardness=1.0, states=None, permutations=None):
    """faces: texture for every side, or a dict of face -> texture ('*' for the rest)."""
    faces = faces if isinstance(faces, dict) else {"*": faces}

    def texture(name):
        copy(JAVA / f"textures/block/{name}.png", RP / f"textures/mythica/block/{name}.png")
        TERRAIN[f"mythica_{name}"] = {"textures": f"textures/mythica/block/{name}"}
        return f"mythica_{name}"

    def materials(f):
        return {"minecraft:material_instances": {k: {"texture": texture(v), "render_method": "alpha_test" if "leaves" in v or "lights" in v else "opaque"} for k, v in f.items()}}
    components = {"minecraft:geometry": "minecraft:geometry.full_block", "minecraft:light_emission": light,
                  "minecraft:destructible_by_mining": {"seconds_to_destroy": hardness},
                  "minecraft:destructible_by_explosion": {"explosion_resistance": 20}} | materials(faces)
    description = {"identifier": f"mythica:{bid}", "menu_category": {"category": "construction"}}
    data = {"description": description, "components": components}
    if states:
        description["states"] = states
        data["permutations"] = [{"condition": q, "components": materials(f)} for q, f in permutations]
    write(BP / f"blocks/{bid}.json", {"format_version": "1.21.50", "minecraft:block": data})
    BLOCK_SOUNDS[f"mythica:{bid}"] = {"sound": sound}
    LANG[f"tile.mythica:{bid}.name"] = label


def blocks():
    def log(t):
        return {"*": t, "up": t + "_top", "down": t + "_top"}
    block("frosted_pine_log", "Frosted Pine Log", log("frosted_pine_log"))
    block("candy_cane_log", "Candy Cane Log", log("candy_cane_log"))
    block("frosted_pine_leaves", "Frosted Pine Leaves", "frosted_pine_leaves", "grass", hardness=0.2)
    block("frosted_pine_lights", "Frosted Pine Lights", "frosted_pine_lights", "grass", light=12, hardness=0.2)
    block("peppermint_leaves", "Peppermint Leaves", "peppermint_leaves", "grass", hardness=0.2)
    block("gingerbread_block", "Gingerbread Block", "gingerbread_block", "stone")
    block("gingerbread_bricks", "Gingerbread Bricks", "gingerbread_bricks", "stone")
    block("icing_block", "Icing Block", "icing_block", "snow")
    for colour in ("red", "green", "blue", "gold"):
        block(f"present_{colour}", f"{colour.title()} Present", {"*": f"present_{colour}", "up": f"present_{colour}_top"}, "cloth", hardness=0.4)

    def calendar(n):
        return {"*": f"advent_calendar_front_{n}", "up": "advent_calendar_top", "down": "advent_calendar_side"}
    block("advent_calendar", "Advent Calendar", calendar(0), light=8, hardness=3,
          states={"mythica:stars": [0, 1, 2, 3, 4, 5]},
          permutations=[(f"query.block_state('mythica:stars') == {n}", calendar(n)) for n in range(1, 6)])


# ---------------------------------------------------------------- sounds, particles, text

def sounds():
    definitions = {}
    for name, entry in json.loads((JAVA / "sounds.json").read_text(encoding="utf-8")).items():
        own = [s if isinstance(s, str) else s["name"] for s in entry["sounds"]]
        volumes = [1.0 if isinstance(s, str) else s.get("volume", 1.0) for s in entry["sounds"]]
        if not all(s.startswith("mythica:") for s in own):
            continue          # built from Java's vanilla sounds; the script uses Bedrock's own instead
        music = name.startswith("music.")
        files = []
        for s, v in zip(own, volumes):
            path = s.split(":")[1]
            copy(JAVA / f"sounds/{path}.ogg", RP / f"sounds/mythica/{path}.ogg")
            files.append({"name": f"sounds/mythica/{path}", "volume": v} | ({"stream": True} if music else {"load_on_low_memory": True}))
        definitions["mythica." + name.removeprefix("entity.")] = {"category": "music" if music else "neutral", "sounds": files} | (
            {} if music else {"max_distance": 48.0})
    write(RP / "sounds/sound_definitions.json", {"format_version": "1.20.20", "sound_definitions": definitions})


def particle(pid, components, texture="textures/particle/particles", material="particles_alpha"):
    write(RP / f"particles/{pid}.particle.json", {"format_version": "1.10.0", "particle_effect": {
        "description": {"identifier": f"mythica:{pid}", "basic_render_parameters": {"material": material, "texture": texture}},
        "components": components}})


def particles():
    flake = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for x in range(8):
        for y in range(8):
            d = ((x - 3.5) ** 2 + (y - 3.5) ** 2) ** 0.5
            if d < 4:
                flake.putpixel((x, y), (255, 255, 255, int(255 * min(1, (4 - d) / 2))))
    (RP / "textures/mythica/particle").mkdir(parents=True, exist_ok=True)
    flake.save(RP / "textures/mythica/particle/flake.png")

    def soft(size, colour):
        return {"minecraft:particle_appearance_billboard": {"size": [size, size], "facing_camera_mode": "rotate_xyz",
                                                            "uv": {"texture_width": 8, "texture_height": 8, "uv": [0, 0], "uv_size": [8, 8]}},
                "minecraft:particle_appearance_tinting": {"color": colour}}
    tex = "textures/mythica/particle/flake"
    # Falling snow round one player for two seconds.
    particle("snowfall", {
        "minecraft:emitter_rate_steady": {"spawn_rate": 60, "max_particles": 260},
        "minecraft:emitter_lifetime_once": {"active_time": 2},
        "minecraft:emitter_shape_box": {"offset": [0, 9, 0], "half_dimensions": [16, 3, 16], "direction": [0, -1, 0]},
        "minecraft:particle_lifetime_expression": {"max_lifetime": 4.5},
        "minecraft:particle_initial_speed": 2.6,
        "minecraft:particle_motion_dynamic": {"linear_acceleration": ["math.sin(variable.particle_age * 120 + variable.particle_random_1 * 360) * 1.2", 0,
                                                                      "math.cos(variable.particle_age * 100 + variable.particle_random_2 * 360) * 1.2"]},
    } | soft("0.05 + variable.particle_random_3 * 0.05", [1, 1, 1, 0.9]), tex, "particles_blend")
    # Air rushing past the sleigh.
    particle("rush", {
        "minecraft:emitter_rate_steady": {"spawn_rate": 90, "max_particles": 300},
        "minecraft:emitter_lifetime_once": {"active_time": 1},
        "minecraft:emitter_shape_box": {"offset": [0, 2, 26], "half_dimensions": [16, 9, 4], "direction": [0, 0, -1]},
        "minecraft:particle_lifetime_expression": {"max_lifetime": 2.2},
        "minecraft:particle_initial_speed": 26, "minecraft:particle_motion_dynamic": {},
    } | soft("0.06 + variable.particle_random_1 * 0.08", [0.85, 0.95, 1, 0.8]), tex, "particles_blend")
    for pid, colour in (("spark", [1, 0.86, 0.35, 1]), ("frost", [0.6, 0.9, 1, 1]), ("ember", [1, 0.3, 0.12, 1]), ("aurora", [0.35, 1, 0.75, 0.9])):
        particle(pid, {
            "minecraft:emitter_rate_instant": {"num_particles": 14},
            "minecraft:emitter_lifetime_once": {"active_time": 0.1},
            "minecraft:emitter_shape_sphere": {"radius": 0.5, "direction": "outwards"},
            "minecraft:particle_lifetime_expression": {"max_lifetime": "0.6 + math.random(0, 0.8)"},
            "minecraft:particle_initial_speed": "1 + math.random(0, 2)",
            "minecraft:particle_motion_dynamic": {"linear_acceleration": [0, 0.5, 0], "linear_drag_coefficient": 1.5},
        } | soft("0.09 * (1 - variable.particle_age / variable.particle_lifetime)", colour), tex, "particles_blend")


def fog():
    write(RP / "fogs/north_pole.json", {"format_version": "1.16.100", "minecraft:fog_settings": {
        "description": {"identifier": "mythica:north_pole"},
        "distance": {"air": {"fog_start": 0.5, "fog_end": 1.0, "fog_color": "#9FB8D9", "render_distance_type": "render"}}}})


def manifests():
    engine = {"min_engine_version": MIN_ENGINE}
    info = "Krampus stole Christmas! A story adventure at the North Pole."
    write(RP / "manifest.json", {"format_version": 2, "header": {
        "name": "Mythica Christmas Adventure (Resources)", "description": info, "uuid": uid("rp"), "version": VERSION} | engine,
        "modules": [{"type": "resources", "uuid": uid("rp-module"), "version": VERSION}]})
    write(BP / "manifest.json", {"format_version": 2, "header": {
        "name": "Mythica Christmas Adventure", "description": info, "uuid": uid("bp"), "version": VERSION} | engine,
        "modules": [{"type": "data", "uuid": uid("bp-data"), "version": VERSION},
                    {"type": "script", "language": "javascript", "entry": "scripts/main.js", "uuid": uid("bp-script"), "version": VERSION}],
        "dependencies": [{"uuid": uid("rp"), "version": VERSION},
                         {"module_name": "@minecraft/server", "version": SERVER_API},
                         {"module_name": "@minecraft/server-ui", "version": UI_API}]})
    icon = Image.open(JAVA / "icon.png").convert("RGBA").resize((256, 256), Image.NEAREST)
    for pack in (BP, RP):
        icon.save(pack / "pack_icon.png")


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    manifests()
    for cid, c in CREATURES.items():
        creature(cid, c)
    items()
    blocks()
    sounds()
    particles()
    fog()
    for face in (JAVA / "textures/gui/portrait").glob("*.png"):
        copy(face, RP / f"textures/mythica/portrait/{face.name}")
    LANG["action.interact.mythica"] = "Interact"
    write(RP / "textures/item_texture.json", {"resource_pack_name": "mythica", "texture_name": "atlas.items",
                                              "texture_data": {k: {"textures": v} for k, v in ITEM_TEXTURES.items()}})
    write(RP / "textures/terrain_texture.json", {"resource_pack_name": "mythica", "texture_name": "atlas.terrain",
                                                 "padding": 8, "num_mip_levels": 4, "texture_data": TERRAIN})
    write(RP / "blocks.json", {"format_version": "1.21.40"} | BLOCK_SOUNDS)
    text = "\n".join(f"{k}={v}" for k, v in LANG.items()) + "\n"
    for pack in (BP, RP):
        write(pack / "texts/en_US.lang", text)
        write(pack / "texts/languages.json", ["en_US"])
    shutil.copytree(HERE / "scripts", BP / "scripts")

    out = OUT / f"Mythica-Christmas-Adventure-Bedrock-{'.'.join(map(str, VERSION))}.mcaddon"
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for pack in (BP, RP):
            for f in sorted(pack.rglob("*")):
                if f.is_file():
                    z.write(f, f.relative_to(OUT).as_posix())
    print(f"Wrote {out} ({out.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
