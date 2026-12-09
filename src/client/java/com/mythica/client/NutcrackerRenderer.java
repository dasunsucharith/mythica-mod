package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.NutcrackerEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Draws a Nutcracker Guard: beard and moustache on males, yarn hair and a bow on females. */
public class NutcrackerRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<NutcrackerEntity, R> {
	static final DataTicket<Integer> KIND = DataTicket.create("mythica_nutcracker_kind", Integer.class);
	static final DataTicket<Boolean> WOUND = DataTicket.create("mythica_nutcracker_wound", Boolean.class);
	private static final Identifier[] TEXTURES = {Mythica.id("textures/entity/nutcracker/male.png"),
			Mythica.id("textures/entity/nutcracker/female.png")};

	public NutcrackerRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		this.shadowRadius = 0.5f;
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityCutout(texture);
	}

	@Override
	public void addRenderData(NutcrackerEntity entity, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(entity, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(KIND, entity.getKind());
		renderState.addGeckolibData(WOUND, entity.isWound());
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		boolean female = state.getOrDefaultGeckolibData(KIND, 0) == NutcrackerEntity.FEMALE;
		snapshots.ifPresent("beard", b -> b.skipRender(female));
		snapshots.ifPresent("moustache", b -> b.skipRender(female));
		snapshots.ifPresent("hair", b -> b.skipRender(!female));
		snapshots.ifPresent("bow", b -> b.skipRender(!female));
		if (state.getOrDefaultGeckolibData(WOUND, false)) {
			float pitch = Mth.clamp(state.xRot, -20f, 20f) * Mth.DEG_TO_RAD;
			float yaw = Mth.clamp(state.yRot, -40f, 40f) * Mth.DEG_TO_RAD;
			snapshots.ifPresent("head", head -> {
				head.setRotX(head.getRotX() - pitch);
				head.setRotY(head.getRotY() - yaw);
			});
		}
	}

	private static final class Model extends DefaultedEntityGeoModel<NutcrackerEntity> {
		Model() {
			super(Mythica.id("nutcracker"));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			return TEXTURES[state.getOrDefaultGeckolibData(KIND, 0) == NutcrackerEntity.FEMALE ? 1 : 0];
		}
	}
}
