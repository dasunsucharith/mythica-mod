"""Build the Mythica modpack (.mrpack) for the Modrinth App and other launchers.

    python tools/build_modpack.py

Every file is linked, not bundled: the libraries, zoom mod and shader from Modrinth, and Mythica
from its GitHub release. Each download is fetched and checked before the pack is written to
build/modpack/. To update the pack, change the versions below.
"""
import hashlib
import json
import pathlib
import re
import urllib.request
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PROPS = dict(
    line.split("=", 1)
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
    if "=" in line and not line.startswith("#")
)
MOD_VERSION = PROPS["version"].strip()
MINECRAFT = PROPS["minecraft_version"].strip()
LOADER = PROPS["loader_version"].strip()

NAME = "Mythica Christmas Adventure"
SUMMARY = "Krampus stole Christmas. Cross the North Pole, save the reindeer and bring Santa home."
SHADER = "ComplementaryUnbound_r5.10.1.zip"

# (Modrinth project, version number, folder, also needed on a server)
MODRINTH = [
    ("fabric-api", "0.170.0+26.3", "mods", True),
    ("geckolib", "5.5.7", "mods", True),
    ("sodium", "mc26.3-0.9.4-fabric", "mods", False),
    ("iris", "1.12.3+26.3-fabric", "mods", False),
    ("fabric-language-kotlin", "1.14.4+kotlin.2.5.0", "mods", False),
    ("yacl", "3.9.12+26.3-fabric", "mods", False),
    ("zoomify", "2.17.2+mc26.3", "mods", False),
    ("complementary-unbound", "r5.10.1", "shaderpacks", False),
]

# First-launch settings, for players only.
CLIENT_FILES = {
    "config/iris.properties": f"enableShaders=true\nmaxShadowRenderDistance=32\nshaderPack={SHADER}\n",
    # Iris toggles shaders with K by default, which is Mythica's admin panel key.
    # The version line stops Minecraft treating this as a very old options file.
    "options.txt": "version:{data_version}\nkey_iris.keybind.toggleShaders:key.keyboard.f7\n",
}


def get(url):
    request = urllib.request.Request(url, headers={"User-Agent": "mythica-modpack-builder"})
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def entry(folder, filename, url, server, expected_sha512=None):
    data = get(url)
    sha512 = hashlib.sha512(data).hexdigest()
    if expected_sha512 and sha512 != expected_sha512:
        raise SystemExit(f"{filename}: the download does not match its published hash")
    print(f"  ok  {folder}/{filename}  ({len(data):,} bytes)")
    return {
        "path": f"{folder}/{filename}",
        "hashes": {"sha1": hashlib.sha1(data).hexdigest(), "sha512": sha512},
        "env": {"client": "required", "server": "required" if server else "unsupported"},
        "downloads": [url],
        "fileSize": len(data),
    }, data


def modrinth(project, number, folder, server):
    versions = json.loads(get(f"https://api.modrinth.com/v2/project/{project}/version"))
    matches = [
        v for v in versions
        if v["version_number"] == number
        and (folder != "mods" or ("fabric" in v["loaders"] and MINECRAFT in v["game_versions"]))
    ]
    if len(matches) != 1:
        raise SystemExit(f"{project} {number}: expected one version, found {len(matches)}")
    files = matches[0]["files"]
    file = next((f for f in files if f["primary"]), files[0])
    return entry(folder, file["filename"], file["url"], server, file["hashes"]["sha512"])[0]


def main():
    print("Checking downloads")
    jar = f"mythica-{MOD_VERSION}.jar"
    url = f"https://github.com/dasunsucharith/mythica-mod/releases/download/v{MOD_VERSION}/{jar}"
    mythica, _ = entry("mods", jar, url, True)
    files = [mythica] + [modrinth(*item) for item in MODRINTH]
    if f"shaderpacks/{SHADER}" not in [f["path"] for f in files]:
        raise SystemExit("SHADER does not match the shader file in the pack")

    manifest = json.loads(get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
    meta = json.loads(get(next(v["url"] for v in manifest["versions"] if v["id"] == MINECRAFT)))
    client = ROOT / "build" / "modpack" / f"minecraft-{MINECRAFT}.jar"
    client.parent.mkdir(parents=True, exist_ok=True)
    if not client.exists():
        client.write_bytes(get(meta["downloads"]["client"]["url"]))
    with zipfile.ZipFile(client) as z:
        data_version = json.loads(z.read("version.json"))["world_version"]

    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": MOD_VERSION,
        "name": NAME,
        "summary": SUMMARY,
        "files": files,
        "dependencies": {"minecraft": MINECRAFT, "fabric-loader": LOADER},
    }
    out = client.parent / f"{re.sub(r'[^A-Za-z0-9]+', '-', NAME)}-{MOD_VERSION}.mrpack"
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2))
        for path, text in CLIENT_FILES.items():
            z.writestr(f"client-overrides/{path}", text.replace("{data_version}", str(data_version)))
    print(f"Wrote {out} ({out.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
