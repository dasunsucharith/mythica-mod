package com.mythica.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.christmas.Christmas;
import com.mythica.entity.PugEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

/**
 * Draws the pug from geckolib/models/entity/pug.geo.json. The texture is picked by collar
 * colour (textures/entity/pug/&lt;dye&gt;.png), the head follows where the pug is looking, the
 * Santa hat shows in Christmas Mode and at the North Pole and puppies are drawn smaller.
 */
public class PugRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<PugEntity, R> {
	static final DataTicket<DyeColor> COLLAR = DataTicket.create("mythica_pug_collar", DyeColor.class);
	static final DataTicket<Boolean> FREE_HEAD = DataTicket.create("mythica_pug_free_head", Boolean.class);
	static final DataTicket<Boolean> SANTA_HAT = DataTicket.create("mythica_pug_santa_hat", Boolean.class);

	public PugRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		this.shadowRadius = 0.35f;
	}

	@Override
	public void addRenderData(PugEntity pug, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(pug, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(COLLAR, pug.getCollarColor());
		renderState.addGeckolibData(FREE_HEAD, !pug.isSleeping());
		// The hat is on in Christmas Mode, and always at the North Pole.
		renderState.addGeckolibData(SANTA_HAT, Christmas.isActive() || com.mythica.northpole.NorthPole.is(pug.level()));
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		snapshots.ifPresent("santa_hat", hat -> hat.skipRender(!state.getOrDefaultGeckolibData(SANTA_HAT, false)));
		if (state.getOrDefaultGeckolibData(FREE_HEAD, true)) {
			// GeckoLib bones use Bedrock's flipped X/Y rotation, hence the minus signs.
			float pitch = Mth.clamp(state.xRot, -40f, 40f) * Mth.DEG_TO_RAD;
			float yaw = Mth.clamp(state.yRot, -55f, 55f) * Mth.DEG_TO_RAD;
			snapshots.ifPresent("head", head -> {
				head.setRotX(head.getRotX() - pitch);
				head.setRotY(head.getRotY() - yaw);
			});
		}
	}

	@Override
	public void scaleModelForRender(RenderPassInfo<R> info, float widthScale, float heightScale) {
		float baby = info.renderState().isBaby ? 0.6f : 1f;
		super.scaleModelForRender(info, widthScale * baby, heightScale * baby);
	}

	private static final class Model extends DefaultedEntityGeoModel<PugEntity> {
		Model() {
			super(Mythica.id("pug"));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			DyeColor collar = state.getOrDefaultGeckolibData(COLLAR, DyeColor.RED);
			return Mythica.id("textures/entity/pug/" + collar.getSerializedName() + ".png");
		}
	}
}
