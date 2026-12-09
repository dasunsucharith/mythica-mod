package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.GoblinChiefEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Draws the Goblin Chief; the snow bomb shows in his fist only while he's throwing one. */
public class GoblinChiefRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<GoblinChiefEntity, R> {
	static final DataTicket<Integer> ACTION = DataTicket.create("mythica_chief_action", Integer.class);
	static final DataTicket<Boolean> DEFEATED = DataTicket.create("mythica_chief_defeated", Boolean.class);

	public GoblinChiefRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(Mythica.id("goblin_chief")));
		this.shadowRadius = 1.0f;
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityCutout(texture);
	}

	@Override
	public void addRenderData(GoblinChiefEntity entity, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(entity, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(ACTION, entity.getAction());
		renderState.addGeckolibData(DEFEATED, entity.isDefeated());
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		boolean throwing = state.getOrDefaultGeckolibData(ACTION, 0) == GoblinChiefEntity.THROW;
		snapshots.ifPresent("held_bomb", b -> b.skipRender(!throwing));
		if (!state.getOrDefaultGeckolibData(DEFEATED, false)) {
			float pitch = Mth.clamp(state.xRot, -20f, 20f) * Mth.DEG_TO_RAD;
			float yaw = Mth.clamp(state.yRot, -40f, 40f) * Mth.DEG_TO_RAD;
			snapshots.ifPresent("head", head -> {
				head.setRotX(head.getRotX() - pitch);
				head.setRotY(head.getRotY() - yaw);
			});
		}
	}
}
