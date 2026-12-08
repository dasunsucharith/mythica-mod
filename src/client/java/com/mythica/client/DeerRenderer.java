package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.DeerEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Draws a wild deer from geckolib/models/entity/deer.geo.json. Antlers only on grown bucks;
 * fawns are drawn smaller with the spotted coat (textures/entity/deer_fawn.png).
 */
public class DeerRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<DeerEntity, R> {
	static final DataTicket<Boolean> BUCK = DataTicket.create("mythica_deer_buck", Boolean.class);
	private static final Identifier ADULT = Mythica.id("textures/entity/deer.png");
	private static final Identifier FAWN = Mythica.id("textures/entity/deer_fawn.png");

	public DeerRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		this.shadowRadius = 0.6f;
	}

	@Override
	public void addRenderData(DeerEntity deer, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(deer, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(BUCK, deer.isBuck());
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		boolean antlers = state.getOrDefaultGeckolibData(BUCK, false) && !state.isBaby;
		snapshots.ifPresent("antlers", a -> a.skipRender(!antlers));
		float pitch = Mth.clamp(state.xRot, -25f, 25f) * Mth.DEG_TO_RAD;
		float yaw = Mth.clamp(state.yRot, -45f, 45f) * Mth.DEG_TO_RAD;
		snapshots.ifPresent("head", head -> {
			head.setRotX(head.getRotX() - pitch);
			head.setRotY(head.getRotY() - yaw);
		});
	}

	@Override
	public void scaleModelForRender(RenderPassInfo<R> info, float widthScale, float heightScale) {
		float s = info.renderState().isBaby ? 0.55f : 0.95f;
		super.scaleModelForRender(info, widthScale * s, heightScale * s);
	}

	private static final class Model extends DefaultedEntityGeoModel<DeerEntity> {
		Model() {
			super(Mythica.id("deer"));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			return state instanceof LivingEntityRenderState living && living.isBaby ? FAWN : ADULT;
		}
	}
}
