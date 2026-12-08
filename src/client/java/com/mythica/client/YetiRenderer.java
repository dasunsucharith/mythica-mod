package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.YetiEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Draws a Yeti from geckolib/models/entity/yeti.geo.json: horns on males, tuft and braid on
 * females, neither on cubs (drawn small with a big head). A cursed Yeti wears the Frost Collar,
 * minus the crystals already broken. Fur fringes are cut-out, so it uses a cutout render type.
 */
public class YetiRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<YetiEntity, R> {
	static final DataTicket<Integer> KIND = DataTicket.create("mythica_yeti_kind", Integer.class);
	static final DataTicket<Boolean> CURSED = DataTicket.create("mythica_yeti_cursed", Boolean.class);
	static final DataTicket<Integer> CRYSTALS = DataTicket.create("mythica_yeti_crystals", Integer.class);
	private static final Identifier[] TEXTURES = {Mythica.id("textures/entity/yeti/female.png"),
			Mythica.id("textures/entity/yeti/male.png"), Mythica.id("textures/entity/yeti/cub.png")};
	private static final String[] CRYSTAL_BONES = {"crystal_left", "crystal_right", "crystal_front"};

	public YetiRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		this.shadowRadius = 1.1f;
	}

	@Override
	public RenderType getRenderType(R renderState, Identifier texture) {
		return RenderTypes.entityCutout(texture);
	}

	@Override
	public void addRenderData(YetiEntity yeti, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(yeti, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(KIND, yeti.getKind());
		renderState.addGeckolibData(CURSED, yeti.isCursed());
		renderState.addGeckolibData(CRYSTALS, yeti.getCrystals());
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		int kind = state.getOrDefaultGeckolibData(KIND, YetiEntity.FEMALE);
		boolean cursed = state.getOrDefaultGeckolibData(CURSED, false);
		int crystals = state.getOrDefaultGeckolibData(CRYSTALS, 3);
		snapshots.ifPresent("horns", b -> b.skipRender(kind != YetiEntity.MALE));
		snapshots.ifPresent("tuft", b -> b.skipRender(kind != YetiEntity.FEMALE));
		snapshots.ifPresent("braid", b -> b.skipRender(kind != YetiEntity.FEMALE));
		snapshots.ifPresent("collar", b -> b.skipRender(!cursed));
		for (int k = 0; k < CRYSTAL_BONES.length; k++) {
			boolean gone = k >= crystals;          // break left, then right, then the front gem
			snapshots.ifPresent(CRYSTAL_BONES[k], b -> b.skipRender(!cursed || gone));
		}
		float pitch = Mth.clamp(state.xRot, -25f, 25f) * Mth.DEG_TO_RAD;
		float yaw = Mth.clamp(state.yRot, -45f, 45f) * Mth.DEG_TO_RAD;
		snapshots.ifPresent("head", head -> {
			head.setRotX(head.getRotX() - pitch);
			head.setRotY(head.getRotY() - yaw);
			if (kind == YetiEntity.CUB) {
				head.setScaleX(1.4f);
				head.setScaleY(1.4f);
				head.setScaleZ(1.4f);
			}
		});
	}

	@Override
	public void scaleModelForRender(RenderPassInfo<R> info, float widthScale, float heightScale) {
		float s = info.renderState().getOrDefaultGeckolibData(KIND, 0) == YetiEntity.CUB ? 0.42f : 1.0f;
		super.scaleModelForRender(info, widthScale * s, heightScale * s);
	}

	private static final class Model extends DefaultedEntityGeoModel<YetiEntity> {
		Model() {
			super(Mythica.id("yeti"));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			int kind = Math.floorMod(state.getOrDefaultGeckolibData(KIND, 0), 3);
			return TEXTURES[kind];
		}
	}
}
