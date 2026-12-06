package com.mythica.entity;

import com.mythica.Mythica;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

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

	private ModEntities() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(KRAMPUS, KrampusEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PUG, PugEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PIP, PipEntity.createAttributes());
	}
}
