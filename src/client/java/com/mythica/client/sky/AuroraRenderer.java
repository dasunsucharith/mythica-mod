package com.mythica.client.sky;

import java.util.Optional;
import java.util.OptionalDouble;

import org.joml.Matrix4f;
import org.joml.Vector4f;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mythica.Mythica;
import com.mythica.northpole.NorthPole;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.dimension.DimensionType.Skybox;

/**
 * Northern lights over the North Pole at night: a few glowing curtains drawn right after the
 * vanilla sky (so terrain covers them, and fog doesn't). The waving is a loop of pre-built
 * frames, cross-faded, so nothing is rebuilt per frame.
 */
public final class AuroraRenderer {
	private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withLocation(Mythica.id("pipeline/aurora"))
			.withVertexShader("core/position_color")
			.withFragmentShader("core/position_color")
			.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.build();

	private static final int FRAMES = 24;
	private static final float SECONDS_PER_FRAME = 1.6F;
	private static final int SEGMENTS = 72;

	/** One curtain: where it sits (z), how far it reaches (x), how high, and its sway. */
	private record Curtain(float z, float halfLength, float bottom, float height, float sway, int waves, float yaw, float strength) {}

	private static final Curtain[] CURTAINS = {
		new Curtain(-120, 230, 34, 70, 30, 2, 8, 1.0F),
		new Curtain(-60, 190, 58, 50, 22, 3, -14, 0.7F),
		new Curtain(70, 210, 40, 60, 28, 2, 22, 0.75F),
		new Curtain(140, 200, 30, 55, 26, 3, -30, 0.55F),
	};

	private static GpuBuffer[] frames;
	private static int indexCount;
	private static float brightness;

	private AuroraRenderer() {}

	private static com.mythica.story.StoryBeat lastBeat;
	private static float flare;

	/**
	 * Chapter 4: Krampus stole the aurora's fragment, so it burns low until the sleigh catches it
	 * back, then flares bright for a few seconds.
	 */
	private static float storyStrength() {
		com.mythica.story.StoryBeat beat = com.mythica.client.story.StoryClient.beat();
		boolean dim = beat.ordinal() >= com.mythica.story.StoryBeat.SLEIGH_HERD.ordinal()
				&& beat.ordinal() < com.mythica.story.StoryBeat.SLEIGH_CRASH.ordinal();
		if (lastBeat == com.mythica.story.StoryBeat.SLEIGH_AURORA && beat == com.mythica.story.StoryBeat.SLEIGH_CRASH) flare = 1.0F;
		lastBeat = beat;
		flare = Math.max(0.0F, flare - 0.0025F);
		if (lastBeat == com.mythica.story.StoryBeat.STAR_FLIGHT || lastBeat == com.mythica.story.StoryBeat.STAR_LIGHTING) flare = Math.max(flare, 0.8F);
		return dim ? 0.22F : 1.0F + flare * 1.2F;
	}

	public static void render(RenderTarget target, SkyRenderState state) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.level.dimension() != NorthPole.LEVEL || state.skybox != Skybox.OVERWORLD) return;

		// Fade with the stars (night), a little dimmer through heavy snow.
		float night = Mth.clamp(state.starBrightness * 2.2F, 0.0F, 1.0F);
		float target01 = night * (0.6F + 0.4F * state.rainBrightness) * storyStrength();
		brightness += (target01 - brightness) * 0.05F;
		if (brightness < 0.01F) return;

		if (frames == null) build();

		double seconds = Util.getMillis() / 1000.0;
		double pos = seconds / SECONDS_PER_FRAME;
		int a = (int) Math.floor(pos) % FRAMES;
		int b = (a + 1) % FRAMES;
		float blend = (float) (pos - Math.floor(pos));
		float shimmer = 0.85F + 0.15F * Mth.sin((float) (seconds * 0.7)) * Mth.sin((float) (seconds * 0.23 + 1.0));
		float alpha = brightness * shimmer;

		Matrix4f modelView = RenderSystem.getModelViewMatrixCopy();
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		GpuBuffer indices = quads.getBuffer(indexCount);

		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				() -> "Mythica aurora", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
			pass.setIndexBuffer(indices, quads.type());
			draw(pass, modelView, frames[a], alpha * (1.0F - blend));
			draw(pass, modelView, frames[b], alpha * blend);
		}
	}

	private static void draw(RenderPass pass, Matrix4f modelView, GpuBuffer buffer, float alpha) {
		if (alpha < 0.003F) return;
		GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(1.0F, 1.0F, 1.0F, alpha));
		pass.setUniform("DynamicTransforms", transforms);
		pass.setVertexBuffer(0, buffer.slice());
		pass.drawIndexed(indexCount, 1, 0, 0, 0);
	}

	private static void build() {
		int quadsPerFrame = CURTAINS.length * SEGMENTS * 3;
		indexCount = quadsPerFrame * 6;
		frames = new GpuBuffer[FRAMES];
		int size = quadsPerFrame * 4 * DefaultVertexFormat.POSITION_COLOR.getVertexSize();
		for (int f = 0; f < FRAMES; f++) {
			try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(size)) {
				BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
				float phase = (float) (Math.PI * 2 * f / FRAMES);
				for (int c = 0; c < CURTAINS.length; c++) curtain(builder, CURTAINS[c], phase, c);
				try (MeshData mesh = builder.buildOrThrow()) {
					int frame = f;
					frames[f] = RenderSystem.getDevice().createBuffer(() -> "Mythica aurora " + frame, 32, mesh.vertexBuffer());
				}
			}
		}
	}

	/** The curtain's centre line and ray brightness at step i of this frame. */
	private static void curtain(BufferBuilder builder, Curtain c, float phase, int seed) {
		float cos = Mth.cos(c.yaw * Mth.DEG_TO_RAD);
		float sin = Mth.sin(c.yaw * Mth.DEG_TO_RAD);
		float[] xs = new float[SEGMENTS + 1];
		float[] zs = new float[SEGMENTS + 1];
		float[] rays = new float[SEGMENTS + 1];
		for (int i = 0; i <= SEGMENTS; i++) {
			float t = (float) i / SEGMENTS;
			float x = (t * 2 - 1) * c.halfLength;
			float u = t * Mth.TWO_PI;
			float z = c.z
					+ c.sway * Mth.sin(u * c.waves + phase + seed * 1.7F)
					+ c.sway * 0.4F * Mth.sin(u * (c.waves + 3) - phase * 2 + seed);
			xs[i] = x * cos - z * sin;
			zs[i] = x * sin + z * cos;
			// Bright vertical rays that drift along the curtain.
			float ray = 0.55F
					+ 0.25F * Mth.sin(u * 17 + phase * 3 + seed * 2.3F)
					+ 0.20F * Mth.sin(u * 29 - phase * 2 + seed);
			float ends = Mth.clamp(Math.min(t, 1 - t) * 6.0F, 0.0F, 1.0F);
			rays[i] = Mth.clamp(ray, 0.0F, 1.0F) * ends * ends * c.strength;
		}
		// Bands up the curtain: soft lower edge, bright green, teal, fading violet top.
		float[] heights = {0.0F, 0.12F, 0.45F, 1.0F};
		float[][] colors = {
			{0.25F, 1.0F, 0.55F, 0.0F},
			{0.35F, 1.0F, 0.6F, 1.0F},
			{0.25F, 0.9F, 0.85F, 0.55F},
			{0.55F, 0.30F, 0.95F, 0.0F},
		};
		for (int band = 0; band < 3; band++) {
			float y0 = c.bottom + heights[band] * c.height;
			float y1 = c.bottom + heights[band + 1] * c.height;
			float[] c0 = colors[band];
			float[] c1 = colors[band + 1];
			for (int i = 0; i < SEGMENTS; i++) {
				// Curtains hang a bit lower where they're brighter.
				float d0 = rays[i] * 4.0F * (band == 0 ? 1 : 0);
				float d1 = rays[i + 1] * 4.0F * (band == 0 ? 1 : 0);
				builder.addVertex(xs[i], y0 - d0, zs[i]).setColor(c0[0], c0[1], c0[2], c0[3] * rays[i]);
				builder.addVertex(xs[i + 1], y0 - d1, zs[i + 1]).setColor(c0[0], c0[1], c0[2], c0[3] * rays[i + 1]);
				builder.addVertex(xs[i + 1], y1, zs[i + 1]).setColor(c1[0], c1[1], c1[2], c1[3] * rays[i + 1]);
				builder.addVertex(xs[i], y1, zs[i]).setColor(c1[0], c1[1], c1[2], c1[3] * rays[i]);
			}
		}
	}
}
