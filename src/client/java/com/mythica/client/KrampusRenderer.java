package com.mythica.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.mythica.Mythica;
import com.mythica.entity.KrampusEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/**
 * Draws Krampus from assets/mythica/geckolib/models/entity/krampus.geo.json,
 * textures/entity/krampus.png and geckolib/animations/entity/krampus.animation.json.
 */
public class KrampusRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<KrampusEntity, R> {
	public KrampusRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("krampus")));
		this.shadowRadius = 1.2f;
	}

	/** The death animation handles the fall, so skip vanilla's sideways tip-over. */
	@Override
	protected float getDeathMaxRotation(GeoRenderState renderState) {
		return 0f;
	}
}
