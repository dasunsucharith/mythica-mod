package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.PipEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/**
 * Draws Pip from geckolib/models/entity/pip.geo.json. The model is 33 px tall with the hat,
 * so it is scaled to 0.62 to stand about as tall as a villager child; the head follows
 * where Pip is looking. The hammer shows in Pip's hand only while tinkering.
 */
public class PipRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<PipEntity, R> {
	private static final float SCALE = 0.62f;
	static final DataTicket<Boolean> TINKERING = DataTicket.create("mythica_pip_tinkering", Boolean.class);

	public PipRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("pip")));
		this.shadowRadius = 0.3f;
	}

	@Override
	public void addRenderData(PipEntity pip, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(pip, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(TINKERING, pip.getActivity() == PipEntity.ACT_TINKER);
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		// The tiny hammer moves from Pip's belt to Pip's hand while tinkering.
		boolean tinkering = state.getOrDefaultGeckolibData(TINKERING, false);
		snapshots.ifPresent("hand_hammer", b -> b.skipRender(!tinkering));
		snapshots.ifPresent("belt_hammer", b -> b.skipRender(tinkering));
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
