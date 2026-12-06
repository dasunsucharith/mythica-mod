package com.mythica.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mythica.Mythica;
import com.mythica.entity.SnowFairyEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Draws the Snow Fairy from geckolib/models/entity/snow_fairy.geo.json at 0.42 scale (about
 * three quarters of a block tall). She is drawn translucent so her wings are see-through,
 * always fully lit, and textures/entity/snow_fairy_glowmask.png makes her crystals, eyes,
 * lantern and wing veins glow.
 */
public class SnowFairyRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<SnowFairyEntity, R> {
	private static final float SCALE = 0.42f;

	public SnowFairyRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("snow_fairy")));
		this.shadowRadius = 0.15f;
		this.withRenderLayer(AutoGlowingGeoLayer::new);
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityTranslucent(texture);
	}

	@Override
	protected int getBlockLightLevel(SnowFairyEntity entity, BlockPos pos) {
		return 15;
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		// GeckoLib bones use Bedrock's flipped X/Y rotation, hence the minus signs.
		float pitch = Mth.clamp(state.xRot, -35f, 35f) * Mth.DEG_TO_RAD;
		float yaw = Mth.clamp(state.yRot, -60f, 60f) * Mth.DEG_TO_RAD;
		snapshots.ifPresent("head", head -> {
			head.setRotX(head.getRotX() - pitch);
			head.setRotY(head.getRotY() - yaw);
		});
	}

	@Override
	public void scaleModelForRender(RenderPassInfo<R> info, float widthScale, float heightScale) {
		super.scaleModelForRender(info, widthScale * SCALE, heightScale * SCALE);
	}
}
