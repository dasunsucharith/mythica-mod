package com.mythica.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mythica.Mythica;
import com.mythica.entity.ShadowCrowEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws a Shadow Crow; its eyes and ember wing tips glow (shadow_crow_glowmask.png). */
public class ShadowCrowRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<ShadowCrowEntity, R> {
	public ShadowCrowRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("shadow_crow")));
		this.shadowRadius = 0.3f;
		this.withRenderLayer(AutoGlowingGeoLayer::new);
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityCutout(texture);
	}
}
