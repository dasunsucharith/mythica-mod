package com.mythica.sound;

import com.mythica.Mythica;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Mythica sound events. Each one is defined in assets/mythica/sounds.json, which mostly
 * points at vanilla wolf, panda and fox sounds pitched up to sound like a small pug.
 */
public final class ModSounds {
	public static final SoundEvent PUG_BARK = register("entity.pug.bark");
	public static final SoundEvent PUG_YIP = register("entity.pug.yip");
	public static final SoundEvent PUG_PANT = register("entity.pug.pant");
	public static final SoundEvent PUG_WHINE = register("entity.pug.whine");
	public static final SoundEvent PUG_SNORT = register("entity.pug.snort");
	public static final SoundEvent PUG_SNEEZE = register("entity.pug.sneeze");
	public static final SoundEvent PUG_SNORE = register("entity.pug.snore");
	public static final SoundEvent PUG_HURT = register("entity.pug.hurt");
	public static final SoundEvent PUG_DEATH = register("entity.pug.death");
	public static final SoundEvent PUG_STEP = register("entity.pug.step");
	public static final SoundEvent PUG_SHAKE = register("entity.pug.shake");
	public static final SoundEvent PUG_JINGLE = register("entity.pug.jingle");

	// Pip's voice is high-pitched villager/allay; the jingle, tink, sparkle and pop are
	// synthesized by art/pip/synth_sounds.py (assets/mythica/sounds/pip).
	public static final SoundEvent PIP_AMBIENT = register("entity.pip.ambient");
	public static final SoundEvent PIP_GREET = register("entity.pip.greet");
	public static final SoundEvent PIP_TALK = register("entity.pip.talk");
	public static final SoundEvent PIP_CHEER = register("entity.pip.cheer");
	public static final SoundEvent PIP_DAZED = register("entity.pip.dazed");
	public static final SoundEvent PIP_HURT = register("entity.pip.hurt");
	public static final SoundEvent PIP_DEATH = register("entity.pip.death");
	public static final SoundEvent PIP_JINGLE = register("entity.pip.jingle");
	public static final SoundEvent PIP_TINK = register("entity.pip.tink");
	public static final SoundEvent PIP_SPARKLE = register("entity.pip.sparkle");
	public static final SoundEvent PIP_POP = register("entity.pip.pop");

	// Frost Goblin: witch/vex/piglin voices pitched up; bell, shatter, whoosh and crackle are
	// synthesized by art/goblin/synth_sounds.py (assets/mythica/sounds/goblin).
	public static final SoundEvent GOBLIN_AMBIENT = register("entity.frost_goblin.ambient");
	public static final SoundEvent GOBLIN_CACKLE = register("entity.frost_goblin.cackle");
	public static final SoundEvent GOBLIN_HURT = register("entity.frost_goblin.hurt");
	public static final SoundEvent GOBLIN_DEATH = register("entity.frost_goblin.death");
	public static final SoundEvent GOBLIN_STEP = register("entity.frost_goblin.step");
	public static final SoundEvent GOBLIN_BELL = register("entity.frost_goblin.bell");
	public static final SoundEvent GOBLIN_SHATTER = register("entity.frost_goblin.shatter");
	public static final SoundEvent GOBLIN_WHOOSH = register("entity.frost_goblin.whoosh");
	public static final SoundEvent GOBLIN_CRACKLE = register("entity.frost_goblin.crackle");

	// Snow Fairy: allay voice pitched up; chimes, flutter, found and poof are synthesized by
	// art/fairy/synth_sounds.py (assets/mythica/sounds/fairy).
	public static final SoundEvent FAIRY_VOICE = register("entity.snow_fairy.voice");
	public static final SoundEvent FAIRY_CHIME = register("entity.snow_fairy.chime");
	public static final SoundEvent FAIRY_FLUTTER = register("entity.snow_fairy.flutter");
	public static final SoundEvent FAIRY_FOUND = register("entity.snow_fairy.found");
	public static final SoundEvent FAIRY_POOF = register("entity.snow_fairy.poof");
	public static final SoundEvent FAIRY_HURT = register("entity.snow_fairy.hurt");

	// Juniper the reindeer: horse/goat voices pitched; bells, leap, land and heal are synthesized
	// by art/reindeer/synth_sounds.py (assets/mythica/sounds/reindeer).
	public static final SoundEvent REINDEER_AMBIENT = register("entity.reindeer.ambient");
	public static final SoundEvent REINDEER_HURT = register("entity.reindeer.hurt");
	public static final SoundEvent REINDEER_HAPPY = register("entity.reindeer.happy");
	public static final SoundEvent REINDEER_EAT = register("entity.reindeer.eat");
	public static final SoundEvent REINDEER_JINGLE = register("entity.reindeer.jingle");
	public static final SoundEvent REINDEER_LEAP = register("entity.reindeer.leap");
	public static final SoundEvent REINDEER_LAND = register("entity.reindeer.land");
	public static final SoundEvent REINDEER_HEAL = register("entity.reindeer.heal");

	public static final SoundEvent SLEIGH_FLYBY = register("entity.sleigh.flyby");
	public static final SoundEvent SLEIGH_SPUTTER = register("entity.sleigh.sputter");
	public static final SoundEvent SLEIGH_CRASH_FAR = register("entity.sleigh.crash_far");
	public static final SoundEvent SLEIGH_SMOLDER = register("entity.sleigh.smolder");

	// Shadow Imp: witch giggles and vex voice pitched; blink poofs, scare sting, hiss and light
	// crackle are synthesized by art/imp/synth_sounds.py (assets/mythica/sounds/imp).
	public static final SoundEvent IMP_GIGGLE = register("entity.shadow_imp.giggle");
	public static final SoundEvent IMP_HURT = register("entity.shadow_imp.hurt");
	public static final SoundEvent IMP_DEATH = register("entity.shadow_imp.death");
	public static final SoundEvent IMP_ATTACK = register("entity.shadow_imp.attack");
	public static final SoundEvent IMP_POOF_OUT = register("entity.shadow_imp.poof_out");
	public static final SoundEvent IMP_POOF_IN = register("entity.shadow_imp.poof_in");
	public static final SoundEvent IMP_STING = register("entity.shadow_imp.sting");
	public static final SoundEvent IMP_HISS = register("entity.shadow_imp.hiss");
	public static final SoundEvent IMP_CRACKLE = register("entity.shadow_imp.crackle");

	private ModSounds() {
	}

	// Music (client/java/com/mythica/client/music/MythicaMusic.java picks the track; files in sounds/music)
	public static final SoundEvent MUSIC_FROST = register("music.frost");
	public static final SoundEvent MUSIC_HOLLOW = register("music.hollow");
	public static final SoundEvent MUSIC_PERIL = register("music.peril");
	public static final SoundEvent MUSIC_KRAMPUS = register("music.krampus");
	public static final SoundEvent MUSIC_FLIGHT = register("music.flight");
	public static final SoundEvent MUSIC_CELEBRATION = register("music.celebration");

	private static SoundEvent register(String name) {
		Identifier id = Mythica.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Called from Mythica.onInitialize so the class loads and the sounds get registered. */
	public static void register() {
	}
}
