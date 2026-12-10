package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.AuroraWispEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Draws an Aurora Wisp: translucent, always fully lit, in its colour (textures/entity/aurora_wisp/). */
public class AuroraWispRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<AuroraWispEntity, R> {
	static final DataTicket<Integer> COLOUR = DataTicket.create("mythica_wisp_colour", Integer.class);
	private static final float SCALE = 0.75f;
	private static final Identifier[] TEXTURES = new Identifier[AuroraWispEntity.COLOURS.length];

	static {
		for (int i = 0; i < TEXTURES.length; i++) TEXTURES[i] = Mythica.id("textures/entity/aurora_wisp/" + AuroraWispEntity.COLOURS[i] + ".png");
	}

	public AuroraWispRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		this.shadowRadius = 0.0f;
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityTranslucentEmissive(texture);
	}

	@Override
	protected int getBlockLightLevel(AuroraWispEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public void addRenderData(AuroraWispEntity entity, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(entity, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(COLOUR, entity.getColour());
	}

	@Override
	public void scaleModelForRender(RenderPassInfo<R> info, float widthScale, float heightScale) {
		super.scaleModelForRender(info, widthScale * SCALE, heightScale * SCALE);
	}

	private static final class Model extends DefaultedEntityGeoModel<AuroraWispEntity> {
		Model() {
			super(Mythica.id("aurora_wisp"));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			return TEXTURES[Math.floorMod(state.getOrDefaultGeckolibData(COLOUR, 0), TEXTURES.length)];
		}
	}
}
