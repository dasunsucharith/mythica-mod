package com.mythica.client;

import java.util.Set;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mythica.Mythica;
import com.mythica.entity.ElfEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Draws an elf from geckolib/models/entity/elf.geo.json. The model holds every elf's parts; this
 * shows the ones for the elf's sex (hair, outfit, braids) and job (tool, apron and tray,
 * goggles) and picks its texture: textures/entity/elf/&lt;job&gt;_&lt;sex&gt;_&lt;look&gt;.png.
 */
public class ElfRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<ElfEntity, R> {
	static final DataTicket<Boolean> FEMALE = DataTicket.create("mythica_elf_female", Boolean.class);
	static final DataTicket<Integer> JOB = DataTicket.create("mythica_elf_job", Integer.class);
	static final DataTicket<Integer> LOOK = DataTicket.create("mythica_elf_look", Integer.class);

	private static final Identifier[][][] TEXTURES = new Identifier[ElfEntity.JOBS.length][2][3];
	private static final String[][] JOB_PARTS = {{"tool_hammer"}, {"apron", "tray"}, {"tool_ribbon"}, {"tool_lantern"},
			{"tool_wrench", "goggles"}};
	private static final Set<String> MALE_PARTS = Set.of("outfit_m", "hair_m");
	private static final Set<String> FEMALE_PARTS = Set.of("outfit_f", "hair_f");

	static {
		for (int j = 0; j < ElfEntity.JOBS.length; j++) {
			for (int s = 0; s < 2; s++) {
				for (int k = 0; k < 3; k++) {
					TEXTURES[j][s][k] = Mythica.id("textures/entity/elf/" + ElfEntity.JOBS[j] + "_" + (s == 1 ? "female" : "male") + "_" + k + ".png");
				}
			}
		}
	}

	public ElfRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		this.shadowRadius = 0.35f;
	}

	@Override
	public void addRenderData(ElfEntity elf, Void relatedObject, R renderState, float partialTick) {
		super.addRenderData(elf, relatedObject, renderState, partialTick);
		renderState.addGeckolibData(FEMALE, elf.isFemale());
		renderState.addGeckolibData(JOB, elf.getJob());
		renderState.addGeckolibData(LOOK, elf.getLook());
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(info, snapshots);
		R state = info.renderState();
		boolean female = state.getOrDefaultGeckolibData(FEMALE, false);
		int job = state.getOrDefaultGeckolibData(JOB, 0);
		for (String b : MALE_PARTS) snapshots.ifPresent(b, s -> s.skipRender(female));
		for (String b : FEMALE_PARTS) snapshots.ifPresent(b, s -> s.skipRender(!female));
		for (int j = 0; j < JOB_PARTS.length; j++) {
			boolean show = j == job;
			for (String b : JOB_PARTS[j]) snapshots.ifPresent(b, s -> s.skipRender(!show));
		}
		float pitch = Mth.clamp(state.xRot, -30f, 30f) * Mth.DEG_TO_RAD;
		float yaw = Mth.clamp(state.yRot, -50f, 50f) * Mth.DEG_TO_RAD;
		snapshots.ifPresent("head", head -> {
			head.setRotX(head.getRotX() - pitch);
			head.setRotY(head.getRotY() - yaw);
		});
	}

	@Override
	public void scaleModelForRender(RenderPassInfo<R> info, float widthScale, float heightScale) {
		super.scaleModelForRender(info, widthScale * 0.6f, heightScale * 0.6f);
	}

	private static final class Model extends DefaultedEntityGeoModel<ElfEntity> {
		Model() {
			super(Mythica.id("elf"));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			int job = Math.floorMod(state.getOrDefaultGeckolibData(JOB, 0), ElfEntity.JOBS.length);
			int sex = state.getOrDefaultGeckolibData(FEMALE, false) ? 1 : 0;
			int look = Math.floorMod(state.getOrDefaultGeckolibData(LOOK, 0), 3);
			return TEXTURES[job][sex][look];
		}
	}
}
