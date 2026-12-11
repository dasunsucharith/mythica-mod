package com.mythica.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.mythica.Mythica;
import com.mythica.entity.KramplingEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws the Krampling (the fur fringes have see-through gaps, so cutout). */
public class KramplingRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<KramplingEntity, R> {
	public KramplingRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("krampling")));
		this.shadowRadius = 0.3f;
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityCutout(texture);
	}
}
