package com.mythica.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mythica.Mythica;
import com.mythica.entity.SleighEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/**
 * Draws Santa's sleigh from geckolib/models/entity/sleigh.geo.json (about 3 blocks long).
 * textures/entity/sleigh_glowmask.png lights the lantern, the Star and the crate's cracks.
 */
public class SleighRenderer<R extends EntityRenderState & GeoRenderState> extends GeoEntityRenderer<SleighEntity, R> {
	public SleighRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("sleigh")));
		this.shadowRadius = 1.2f;
		this.withRenderLayer(AutoGlowingGeoLayer::new);
	}
}
