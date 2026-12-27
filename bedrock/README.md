# Mythica: Christmas Adventure for Bedrock Edition

A separate add-on that retells the Java mod's story on phones, tablets, consoles and Windows. It reuses the Java
models, animations, textures, sounds and music; the world and story in `scripts/` are written for Bedrock.

- `python bedrock/build.py` writes the `.mcaddon` to `build/bedrock/` (needs Pillow).
- `python bedrock/test/check_pack.py` looks for broken references in the built packs.
- `node bedrock/test/playthrough.mjs [--reload]` plays the story against a stand-in for the script API.

Needs Minecraft 1.26.30 or newer. In game, operators can use `/mythica:chapter 1..5`, `/mythica:checkpoint` and `/mythica:bell`.
