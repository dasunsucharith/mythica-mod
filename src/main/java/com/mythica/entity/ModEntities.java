package com.mythica.entity;

import com.mythica.Mythica;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ModEntities {
	private static final ResourceKey<EntityType<?>> KRAMPUS_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("krampus"));

	/** 1.6 x 4.0 blocks, matching the hitbox cube in krampus.bbmodel. */
	public static final EntityType<KrampusEntity> KRAMPUS = Registry.register(BuiltInRegistries.ENTITY_TYPE, KRAMPUS_KEY,
			EntityType.Builder.of(KrampusEntity::new, MobCategory.MONSTER)
					.sized(1.6f, 4.0f)
					.eyeHeight(3.4f)
					.fireImmune()
					.clientTrackingRange(10)
					.build(KRAMPUS_KEY));

	private static final ResourceKey<EntityType<?>> PUG_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("pug"));

	/** A small companion dog, a little over half a block wide. */
	public static final EntityType<PugEntity> PUG = Registry.register(BuiltInRegistries.ENTITY_TYPE, PUG_KEY,
			EntityType.Builder.of(PugEntity::new, MobCategory.CREATURE)
					.sized(0.6f, 0.85f)
					.eyeHeight(0.7f)
					.clientTrackingRange(10)
					.build(PUG_KEY));

	private static final ResourceKey<EntityType<?>> PIP_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("pip"));

	/** Pip the elf, about as tall as a villager child. */
	public static final EntityType<PipEntity> PIP = Registry.register(BuiltInRegistries.ENTITY_TYPE, PIP_KEY,
			EntityType.Builder.of(PipEntity::new, MobCategory.CREATURE)
					.sized(0.5f, 1.25f)
					.eyeHeight(1.0f)
					.clientTrackingRange(10)
					.build(PIP_KEY));

	private static final ResourceKey<EntityType<?>> ELF_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("elf"));

	/** The North Pole's elves (village folk), Pip's size. */
	public static final EntityType<ElfEntity> ELF = Registry.register(BuiltInRegistries.ENTITY_TYPE, ELF_KEY,
			EntityType.Builder.of(ElfEntity::new, MobCategory.CREATURE)
					.sized(0.5f, 1.25f)
					.eyeHeight(1.0f)
					.clientTrackingRange(10)
					.build(ELF_KEY));

	private static final ResourceKey<EntityType<?>> FROST_GOBLIN_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("frost_goblin"));

	/** Krampus's sneaky item thief, a little shorter than a player. */
	public static final EntityType<FrostGoblinEntity> FROST_GOBLIN = Registry.register(BuiltInRegistries.ENTITY_TYPE, FROST_GOBLIN_KEY,
			EntityType.Builder.of(FrostGoblinEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.35f)
					.eyeHeight(1.15f)
					.clientTrackingRange(10)
					.build(FROST_GOBLIN_KEY));

	private static final ResourceKey<EntityType<?>> SNOW_FAIRY_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("snow_fairy"));

	/** A tiny glowing flyer, about the size of an allay. */
	public static final EntityType<SnowFairyEntity> SNOW_FAIRY = Registry.register(BuiltInRegistries.ENTITY_TYPE, SNOW_FAIRY_KEY,
			EntityType.Builder.of(SnowFairyEntity::new, MobCategory.AMBIENT)
					.sized(0.4f, 0.7f)
					.eyeHeight(0.55f)
					.clientTrackingRange(10)
					.build(SNOW_FAIRY_KEY));

	private static final ResourceKey<EntityType<?>> REINDEER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("reindeer"));

	/** Juniper the sleigh reindeer: about horse-sized, antlers reach ~2.5 blocks; the rider sits on her blanket. */
	public static final EntityType<ReindeerEntity> REINDEER = Registry.register(BuiltInRegistries.ENTITY_TYPE, REINDEER_KEY,
			EntityType.Builder.of(ReindeerEntity::new, MobCategory.CREATURE)
					.sized(1.2f, 1.9f)
					.eyeHeight(1.75f)
					.passengerAttachments(1.2f)
					.clientTrackingRange(10)
					.updateInterval(1)          // smooth when the story flies the sleigh team
					.build(REINDEER_KEY));

	private static final ResourceKey<EntityType<?>> SHADOW_IMP_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("shadow_imp"));

	/** A small shadow creature, about a block tall with its hat. */
	public static final EntityType<ShadowImpEntity> SHADOW_IMP = Registry.register(BuiltInRegistries.ENTITY_TYPE, SHADOW_IMP_KEY,
			EntityType.Builder.of(ShadowImpEntity::new, MobCategory.MONSTER)
					.sized(0.55f, 1.05f)
					.eyeHeight(0.8f)
					.clientTrackingRange(10)
					.build(SHADOW_IMP_KEY));

	private static final ResourceKey<EntityType<?>> SLEIGH_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("sleigh"));

	/** Santa's sleigh (Prologue): flies across the sky, then lies wrecked at the crash site. Seen from far away. */
	public static final EntityType<SleighEntity> SLEIGH = Registry.register(BuiltInRegistries.ENTITY_TYPE, SLEIGH_KEY,
			EntityType.Builder.<SleighEntity>of(SleighEntity::new, MobCategory.MISC)
					.sized(2.4f, 1.6f)
					.clientTrackingRange(20)
					.updateInterval(1)
					.build(SLEIGH_KEY));

	private static final ResourceKey<EntityType<?>> DEER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("deer"));

	/** A wild North Pole deer, a bit smaller than Juniper. */
	public static final EntityType<DeerEntity> DEER = Registry.register(BuiltInRegistries.ENTITY_TYPE, DEER_KEY,
			EntityType.Builder.of(DeerEntity::new, MobCategory.CREATURE)
					.sized(0.95f, 1.6f)
					.eyeHeight(1.45f)
					.clientTrackingRange(10)
					.build(DEER_KEY));

	private static final ResourceKey<EntityType<?>> YETI_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("yeti"));

	/** The Yeti of the Glacier Peaks, about 3.5 blocks tall (cubs are scaled down in YetiEntity). */
	public static final EntityType<YetiEntity> YETI = Registry.register(BuiltInRegistries.ENTITY_TYPE, YETI_KEY,
			EntityType.Builder.of(YetiEntity::new, MobCategory.CREATURE)
					.sized(1.7f, 3.4f)
					.eyeHeight(3.0f)
					.clientTrackingRange(12)
					.build(YETI_KEY));

	private static final ResourceKey<EntityType<?>> YETI_BOULDER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("yeti_boulder"));

	/** A chunk of packed ice a Yeti throws. */
	public static final EntityType<YetiBoulderEntity> YETI_BOULDER = Registry.register(BuiltInRegistries.ENTITY_TYPE, YETI_BOULDER_KEY,
			EntityType.Builder.<YetiBoulderEntity>of(YetiBoulderEntity::new, MobCategory.MISC)
					.sized(0.9f, 0.9f)
					.clientTrackingRange(8)
					.updateInterval(10)
					.build(YETI_BOULDER_KEY));

	private static final ResourceKey<EntityType<?>> NUTCRACKER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("nutcracker"));

	/** Nutcracker Guard: a wind-up toy soldier ally, about 2.3 blocks tall. */
	public static final EntityType<NutcrackerEntity> NUTCRACKER = Registry.register(BuiltInRegistries.ENTITY_TYPE, NUTCRACKER_KEY,
			EntityType.Builder.of(NutcrackerEntity::new, MobCategory.MISC)
					.sized(0.8f, 2.6f)
					.eyeHeight(2.2f)
					.clientTrackingRange(10)
					.build(NUTCRACKER_KEY));

	private static final ResourceKey<EntityType<?>> GOBLIN_CHIEF_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("goblin_chief"));

	/** The Goblin Chief, Chapter 3's mini-boss. */
	public static final EntityType<GoblinChiefEntity> GOBLIN_CHIEF = Registry.register(BuiltInRegistries.ENTITY_TYPE, GOBLIN_CHIEF_KEY,
			EntityType.Builder.of(GoblinChiefEntity::new, MobCategory.MONSTER)
					.sized(1.6f, 2.6f)
					.eyeHeight(2.2f)
					.clientTrackingRange(12)
					.build(GOBLIN_CHIEF_KEY));

	private static final ResourceKey<EntityType<?>> SNOW_BOMB_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("snow_bomb"));

	/** A fizzing snow bomb the Goblin Chief lobs. */
	public static final EntityType<SnowBombEntity> SNOW_BOMB = Registry.register(BuiltInRegistries.ENTITY_TYPE, SNOW_BOMB_KEY,
			EntityType.Builder.<SnowBombEntity>of(SnowBombEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.clientTrackingRange(8)
					.updateInterval(10)
					.build(SNOW_BOMB_KEY));

	private static final ResourceKey<EntityType<?>> AURORA_WISP_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("aurora_wisp"));

	/** Aurora Wisp: a little glowing spirit of the northern lights. */
	public static final EntityType<AuroraWispEntity> AURORA_WISP = Registry.register(BuiltInRegistries.ENTITY_TYPE, AURORA_WISP_KEY,
			EntityType.Builder.of(AuroraWispEntity::new, MobCategory.AMBIENT)
					.sized(0.5f, 0.6f)
					.eyeHeight(0.35f)
					.clientTrackingRange(10)
					.build(AURORA_WISP_KEY));

	private static final ResourceKey<EntityType<?>> SHADOW_CROW_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("shadow_crow"));

	/** Shadow Crow: one of Krampus's crows. */
	public static final EntityType<ShadowCrowEntity> SHADOW_CROW = Registry.register(BuiltInRegistries.ENTITY_TYPE, SHADOW_CROW_KEY,
			EntityType.Builder.of(ShadowCrowEntity::new, MobCategory.MONSTER)
					.sized(0.7f, 0.6f)
					.eyeHeight(0.45f)
					.clientTrackingRange(10)
					.updateInterval(1)
					.build(SHADOW_CROW_KEY));

	private static final ResourceKey<EntityType<?>> KRAMPLING_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("krampling"));

	/** The Krampling: what's left of Krampus after the Finale. */
	public static final EntityType<KramplingEntity> KRAMPLING = Registry.register(BuiltInRegistries.ENTITY_TYPE, KRAMPLING_KEY,
			EntityType.Builder.of(KramplingEntity::new, MobCategory.CREATURE)
					.sized(0.55f, 0.95f)
					.eyeHeight(0.75f)
					.clientTrackingRange(10)
					.build(KRAMPLING_KEY));

	private static final ResourceKey<EntityType<?>> SANTA_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Mythica.id("santa"));

	/** Santa Claus (v1.1.0 ending): rescued from Krampus's fortress, lives in Tinsel Hollow after. */
	public static final EntityType<SantaEntity> SANTA = Registry.register(BuiltInRegistries.ENTITY_TYPE, SANTA_KEY,
			EntityType.Builder.of(SantaEntity::new, MobCategory.CREATURE)
					.sized(0.9f, 2.25f)
					.eyeHeight(1.7f)
					.clientTrackingRange(10)
					.build(SANTA_KEY));

	private ModEntities() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(KRAMPUS, KrampusEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PUG, PugEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PIP, PipEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ELF, ElfEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(FROST_GOBLIN, FrostGoblinEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(REINDEER, ReindeerEntity.createAttributes());

		// Shadow Imps and Frost Goblins only appear in story places (the Overworld stays vanilla).
		FabricDefaultAttributeRegistry.register(SHADOW_IMP, ShadowImpEntity.createAttributes());
		SpawnPlacements.register(SHADOW_IMP, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				ShadowImpEntity::checkSpawnRules);

		SpawnPlacements.register(FROST_GOBLIN, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				FrostGoblinEntity::checkSpawnRules);

		// Wild deer roam the North Pole's snowfields and forests.
		FabricDefaultAttributeRegistry.register(DEER, DeerEntity.createAttributes());
		SpawnPlacements.register(DEER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				DeerEntity::checkSpawnRules);

		// Yeti families live up on the Glacier Peaks.
		FabricDefaultAttributeRegistry.register(YETI, YetiEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(NUTCRACKER, NutcrackerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(GOBLIN_CHIEF, GoblinChiefEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SHADOW_CROW, ShadowCrowEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(KRAMPLING, KramplingEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SANTA, SantaEntity.createAttributes());
		// Aurora Wisps drift about the North Pole at night (its biomes list them).
		FabricDefaultAttributeRegistry.register(AURORA_WISP, AuroraWispEntity.createAttributes());
		SpawnPlacements.register(AURORA_WISP, SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				AuroraWispEntity::checkSpawnRules);
		SpawnPlacements.register(YETI, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				YetiEntity::checkSpawnRules);

		// Snow Fairies flutter about the North Pole (its biomes list them; see SnowFairyEntity.checkSpawnRules).
		FabricDefaultAttributeRegistry.register(SNOW_FAIRY, SnowFairyEntity.createAttributes());
		SpawnPlacements.register(SNOW_FAIRY, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				SnowFairyEntity::checkSpawnRules);
	}
}
