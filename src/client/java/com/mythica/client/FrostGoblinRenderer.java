package com.mythica.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.FrostGoblinEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/**
 * Draws the Frost Goblin from geckolib/models/entity/frost_goblin.geo.json at 0.75 scale
 * (about 1.35 blocks tall with its hair). The head follows its target; the death animation
 * topples it over, so the vanilla sideways death flip is turned off.
 */
public class FrostGoblinRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<FrostGoblinEntity, R> {
	private static final float SCALE = 0.75f;

	public FrostGoblinRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("frost_goblin")));
		this.shadowRadius = 0.4f;
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		if (state.deathTime > 0) return;
		// GeckoLib bones use Bedrock's flipped X/Y rotation, hence the minus signs.
		float pitch = Mth.clamp(state.xRot, -30f, 30f) * Mth.DEG_TO_RAD;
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

	@Override
	protected float getDeathMaxRotation(GeoRenderState renderState) {
		return 0f;
	}
}
