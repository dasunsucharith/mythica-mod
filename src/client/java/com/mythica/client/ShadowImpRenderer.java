package com.mythica.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mythica.Mythica;
import com.mythica.entity.ShadowImpEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Draws the Shadow Imp from geckolib/models/entity/shadow_imp.geo.json at 0.6 scale (about a
 * block tall with the hat). Drawn translucent so the smoky fringes and puffs are see-through;
 * textures/entity/shadow_imp_glowmask.png makes its eyes, grin, cracks and the two lit
 * bulbs glow in the dark. No vanilla death flip: it bursts into smoke instead.
 */
public class ShadowImpRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<ShadowImpEntity, R> {
	private static final float SCALE = 0.6f;

	public ShadowImpRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("shadow_imp")));
		this.shadowRadius = 0.3f;
		this.withRenderLayer(AutoGlowingGeoLayer::new);
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityTranslucent(texture);
	}

	@Override
	protected float getDeathMaxRotation(GeoRenderState renderState) {
		return 0;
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
}
