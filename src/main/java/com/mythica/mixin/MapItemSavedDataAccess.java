package com.mythica.mixin;

import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets Pip's Map put named markers on a map (and move them as the story goes on). */
@Mixin(MapItemSavedData.class)
public interface MapItemSavedDataAccess {
	@Accessor("decorations")
	Map<String, MapDecoration> mythica$decorations();

	@Invoker("removeDecoration")
	void mythica$removeDecoration(String id);

	@Invoker("addDecoration")
	void mythica$addDecoration(Holder<MapDecorationType> type, LevelAccessor level, String id, double x, double z, double rotation, Component name);
}
