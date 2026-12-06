package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mythica.Mythica;
import com.mythica.entity.ReindeerEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/**
 * Draws Juniper from geckolib/models/entity/reindeer.geo.json at 0.9 scale (back about 1.2
 * blocks up, antler tips about 2.5). textures/entity/reindeer_glowmask.png makes the antler
 * crystals glow. The bandaged leg only shows while she's hurt; her head follows where she's
 * looking unless someone is riding her.
 */
public class ReindeerRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<ReindeerEntity, R> {
	private static final float SCALE = 0.9f;
	static final DataTicket<Boolean> INJURED = DataTicket.create("mythica_reindeer_injured", Boolean.class);
	static final DataTicket<Boolean> RIDDEN = DataTicket.create("mythica_reindeer_ridden", Boolean.class);

	public ReindeerRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("reindeer")));
		this.shadowRadius = 0.7f;
		this.withRenderLayer(AutoGlowingGeoLayer::new);
	}

	@Override
	public void addRenderData(ReindeerEntity reindeer, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(reindeer, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(INJURED, reindeer.isInjured());
		renderState.addGeckolibData(RIDDEN, reindeer.isVehicle());
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		boolean injured = state.getOrDefaultGeckolibData(INJURED, false);
		snapshots.ifPresent("bandage", b -> b.skipRender(!injured));
		if (injured || state.getOrDefaultGeckolibData(RIDDEN, false)) return;
		// GeckoLib bones use Bedrock's flipped X/Y rotation, hence the minus signs.
		float pitch = Mth.clamp(state.xRot, -25f, 25f) * Mth.DEG_TO_RAD;
		float yaw = Mth.clamp(state.yRot, -45f, 45f) * Mth.DEG_TO_RAD;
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
