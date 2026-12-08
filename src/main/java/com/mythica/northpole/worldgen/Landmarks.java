package com.mythica.northpole.worldgen;

import com.mojang.serialization.MapCodec;
import com.mythica.block.ModBlocks;
import com.mythica.block.PresentBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * The North Pole's landmarks, placed as rare world-generation features (before the trees, so
 * trees grow around them):
 * <ul>
 * <li>{@code elf_workshop}: a snug spruce cottage with a smoking chimney, ornaments under the
 * eaves, toy-making benches, presents, a little decorated tree and a chest</li>
 * <li>{@code gingerbread_ruins}: a crumbling gingerbread house with icing trim, a candy-cane door
 * frame, gumdrop candles and a chest in the rubble</li>
 * <li>{@code ice_spire}: a tall twisting ice tower with glowing crystal windows and spikes, a
 * spiral stair inside and a chest in the chamber near the top</li>
 * </ul>
 */
public final class Landmarks {
	private Landmarks() {
	}

	static BlockState b(Block block) {
		return block.defaultBlockState();
	}

	static BlockState persistent(Block leaves) {
		return leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	static BlockState facing(Block block, Direction dir) {
		return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, dir);
	}

	static BlockState stairs(Block block, Direction dir) {
		return block.defaultBlockState().setValue(StairBlock.FACING, dir);
	}

	static BlockState pane(boolean alongX) {
		BlockState s = b(Blocks.GLASS_PANE);
		return alongX ? s.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true)
				: s.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
	}

	static BlockState candle(Block candle, int count) {
		return candle.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true);
	}

	static BlockState present(RandomSource random) {
		return ModBlocks.PRESENT.defaultBlockState().setValue(PresentBlock.COLOR, random.nextInt(4));
	}

	// ================================================================== elf workshop

	public record ElfWorkshop() implements Feature {
		public static final MapCodec<ElfWorkshop> CODEC = MapCodec.unit(ElfWorkshop::new);

		@Override
		public MapCodec<ElfWorkshop> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			Site s = new Site(level, origin, random);
			if (s.unevenness(-2, -2, 12, 11) > 4 || s.wet(-2, -2, 12, 11)) return false;
			BlockState snow = b(Blocks.SNOW_BLOCK);
			s.prepare(-2, -2, 12, 11, 12, snow, snow);

			BlockState planks = b(Blocks.SPRUCE_PLANKS), post = b(Blocks.STRIPPED_DARK_OAK_LOG);
			// floor on a stone-brick footing
			s.fill(0, 0, 0, 10, 0, 8, b(Blocks.STONE_BRICKS));
			s.fill(1, 0, 1, 9, 0, 7, planks);
			// walls with dark posts at the corners and the middle
			for (int y = 1; y <= 4; y++) {
				for (int x = 0; x <= 10; x++) {
					BlockState w = (x == 0 || x == 5 || x == 10) ? post : planks;
					s.set(x, y, 0, w);
					s.set(x, y, 8, w);
				}
				for (int z = 1; z <= 7; z++) {
					s.set(0, y, z, z == 4 ? post : planks);
					s.set(10, y, z, z == 4 ? post : planks);
				}
			}
			// windows
			for (int y = 2; y <= 3; y++) {
				for (int x : new int[] {2, 3, 7, 8}) {
					s.set(x, y, 8, pane(true));
					s.set(x, y, 0, pane(true));
				}
				for (int z : new int[] {2, 3, 5, 6}) {
					s.set(0, y, z, pane(false));
					s.set(10, y, z, pane(false));
				}
			}
			// front door
			BlockState door = facing(Blocks.SPRUCE_DOOR, Direction.NORTH);
			s.set(5, 1, 8, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			s.set(5, 2, 8, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));

			// gable roof of dark oak, ridge along x
			Block roof = Blocks.DARK_OAK_STAIRS;
			for (int k = 0; k <= 3; k++) {
				for (int x = -1; x <= 11; x++) {
					s.set(x, 4 + k, 9 - k, stairs(roof, Direction.NORTH));
					s.set(x, 4 + k, -1 + k, stairs(roof, Direction.SOUTH));
				}
			}
			for (int x = -1; x <= 11; x++) {
				s.set(x, 8, 4, b(Blocks.DARK_OAK_PLANKS));
				s.set(x, 8, 3, stairs(roof, Direction.SOUTH));
				s.set(x, 8, 5, stairs(roof, Direction.NORTH));
				s.set(x, 9, 4, b(Blocks.DARK_OAK_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM));
			}
			for (int k = 1; k <= 3; k++) {
				for (int z = k; z <= 8 - k; z++) {
					s.set(0, 4 + k, z, planks);
					s.set(10, 4 + k, z, planks);
				}
			}
			s.set(0, 6, 4, pane(false));
			s.set(10, 6, 4, pane(false));
			// ornaments strung under both eaves
			for (int x = -1; x <= 11; x += 2) {
				s.set(x, 3, 9, b(NorthPoleFeatures.randomOrnament(random)));
				s.set(x, 3, -1, b(NorthPoleFeatures.randomOrnament(random)));
			}
			// chimney with a smoking campfire on top
			for (int y = 1; y <= 9; y++) s.set(9, y, 1, b(Blocks.BRICKS));
			s.set(9, 10, 1, b(Blocks.CAMPFIRE));

			// inside: workbenches along the back, presents, a little tree, a red runner
			s.set(1, 1, 1, b(Blocks.BARREL).setValue(BlockStateProperties.FACING, Direction.UP));
			s.set(2, 1, 1, b(Blocks.CRAFTING_TABLE));
			s.set(2, 2, 1, candle(Blocks.DYED_CANDLE.red(), 2));
			s.set(3, 1, 1, facing(Blocks.LOOM, Direction.SOUTH));
			s.chest(4, 1, 1, Direction.SOUTH, "elf_workshop");
			s.set(6, 1, 1, b(Blocks.CARTOGRAPHY_TABLE));
			s.set(6, 2, 1, candle(Blocks.DYED_CANDLE.green(), 3));
			s.set(7, 1, 1, facing(Blocks.LECTERN, Direction.SOUTH));
			s.set(8, 1, 1, b(Blocks.BARREL).setValue(BlockStateProperties.FACING, Direction.UP));
			s.set(1, 1, 6, present(random));
			s.set(1, 1, 7, present(random));
			s.set(2, 1, 7, present(random));
			s.set(1, 2, 7, present(random));
			BlockState leaves = persistent(ModBlocks.FROSTED_PINE_LEAVES), lights = persistent(ModBlocks.FROSTED_PINE_LIGHTS);
			for (int x = 7; x <= 9; x++) for (int z = 5; z <= 7; z++) s.set(x, 1, z, (x + z) % 2 == 0 ? lights : leaves);
			s.set(8, 1, 6, b(ModBlocks.FROSTED_PINE_LOG));
			s.set(8, 2, 6, leaves);
			s.set(7, 2, 6, lights);
			s.set(9, 2, 6, leaves);
			s.set(8, 2, 5, leaves);
			s.set(8, 2, 7, lights);
			s.set(8, 3, 6, lights);
			for (int z = 2; z <= 7; z++) s.set(5, 1, z, b(Blocks.CARPET.red()));
			BlockState hanging = b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true);
			s.set(3, 7, 4, hanging);
			s.set(7, 7, 4, hanging);

			// outside: candy canes by the door, lamp posts, presents
			s.set(4, 1, 9, facing(ModBlocks.CANDY_CANE, Direction.SOUTH));
			s.set(6, 1, 9, facing(ModBlocks.CANDY_CANE, Direction.SOUTH));
			for (int x : new int[] {1, 9}) {
				for (int y = 1; y <= 3; y++) s.set(x, y, 11, b(Blocks.SPRUCE_FENCE));
				s.set(x, 4, 11, b(Blocks.LANTERN));
			}
			s.set(2, 1, 10, present(random));
			if (s.chance(0.6F)) s.set(8, 1, 10, present(random));
			return true;
		}
	}

	// ================================================================== gingerbread ruins

	public record GingerbreadRuins() implements Feature {
		public static final MapCodec<GingerbreadRuins> CODEC = MapCodec.unit(GingerbreadRuins::new);
		private static final Block[] GUMDROPS = {Blocks.DYED_CANDLE.red(), Blocks.DYED_CANDLE.lime(), Blocks.DYED_CANDLE.pink(), Blocks.DYED_CANDLE.orange(),
				Blocks.DYED_CANDLE.purple(), Blocks.DYED_CANDLE.yellow()};

		@Override
		public MapCodec<GingerbreadRuins> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			Site s = new Site(level, origin, random);
			if (s.unevenness(-2, -2, 12, 10) > 4 || s.wet(-2, -2, 12, 10)) return false;
			BlockState snow = b(Blocks.SNOW_BLOCK);
			s.prepare(-2, -2, 12, 10, 9, snow, snow);
			BlockState bread = b(ModBlocks.GINGERBREAD_BLOCK), bricks = b(ModBlocks.GINGERBREAD_BRICKS), icing = b(ModBlocks.ICING_BLOCK);

			for (int x = 0; x <= 10; x++) for (int z = 0; z <= 8; z++) s.set(x, 0, z, s.chance(0.2F) ? snow : bread);

			// walls broken to uneven heights (a random walk around the outline), corners standing tallest
			java.util.List<int[]> ring = new java.util.ArrayList<>();
			for (int x = 0; x <= 10; x++) ring.add(new int[] {x, 0});
			for (int z = 1; z <= 8; z++) ring.add(new int[] {10, z});
			for (int x = 9; x >= 0; x--) ring.add(new int[] {x, 8});
			for (int z = 7; z >= 1; z--) ring.add(new int[] {0, z});
			int h = 3;
			for (int[] p : ring) {
				h = Mth.clamp(h + random.nextInt(3) - 1, 0, 5);
				boolean corner = (p[0] == 0 || p[0] == 10) && (p[1] == 0 || p[1] == 8);
				int height = corner ? 5 : h;
				for (int y = 1; y <= height; y++) s.set(p[0], y, p[1], bricks);
				if (height >= 2 && (corner || s.chance(0.7F))) {
					s.set(p[0], height + 1, p[1], icing);
					if (s.chance(0.3F)) s.set(p[0], height + 2, p[1], candle(GUMDROPS[random.nextInt(GUMDROPS.length)], 1 + random.nextInt(3)));
				}
			}
			// the doorway: candy-cane posts and lintel
			for (int y = 1; y <= 3; y++) for (int x = 4; x <= 6; x++) s.set(x, y, 8, b(Blocks.AIR));
			BlockState cane = b(ModBlocks.CANDY_CANE_LOG);
			for (int y = 1; y <= 4; y++) {
				s.set(3, y, 8, cane);
				s.set(7, y, 8, cane);
			}
			for (int x = 3; x <= 7; x++) s.set(x, 4, 8, cane.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
			s.set(5, 5, 8, icing);
			// window holes
			for (int y = 2; y <= 3; y++) {
				if (!s.get(0, y, 4).isAir()) s.set(0, y, 4, b(Blocks.AIR));
				if (!s.get(10, y, 4).isAir()) s.set(10, y, 4, b(Blocks.AIR));
			}
			// what's left of the roof over the back corner
			for (int x = 0; x <= 3; x++) for (int z = 0; z <= 1; z++) s.set(x, 6, z, icing);
			s.set(4, 6, 0, icing);
			// rubble
			for (int i = 0; i < 14; i++) {
				int x = 1 + random.nextInt(9), z = 1 + random.nextInt(7);
				if (x == 5 && z >= 5) continue;     // keep the way in clear
				BlockState r = switch (random.nextInt(3)) {
					case 0 -> bread;
					case 1 -> bricks;
					default -> icing;
				};
				s.set(x, 1, z, r);
				if (s.chance(0.3F)) s.set(x, 2, z, bread);
			}
			// the chest, half buried in crumbs
			s.chest(8, 1, 2, Direction.WEST, "gingerbread_ruins");
			s.set(9, 1, 2, bread);
			s.set(8, 1, 1, bricks);
			s.set(8, 2, 1, bread);
			// candy canes and a squashed present outside
			for (int i = 0; i < 3; i++) {
				int x = -1 + random.nextInt(13), z = 9 + random.nextInt(2);
				s.set(x, 1, z, facing(ModBlocks.CANDY_CANE, Direction.from2DDataValue(random.nextInt(4))));
			}
			s.set(11, 1, 3, present(random));
			return true;
		}
	}

	// ================================================================== ice spire

	public record IceSpire() implements Feature {
		public static final MapCodec<IceSpire> CODEC = MapCodec.unit(IceSpire::new);

		@Override
		public MapCodec<IceSpire> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			Site s = new Site(level, origin, random);
			if (s.unevenness(-6, -6, 6, 6) > 8 || s.wet(-6, -6, 6, 6)) return false;
			int height = 26 + random.nextInt(9);
			int top = (int) (height * 0.45F);          // the chamber's floor, low enough to be roomy
			BlockState packed = b(Blocks.PACKED_ICE), blue = b(Blocks.BLUE_ICE), crystal = persistent(ModBlocks.ICE_CRYSTAL);
			BlockState air = b(Blocks.AIR);
			float twistPhase = random.nextFloat() * Mth.TWO_PI;

			for (int y = -1; y <= height + 2; y++) {
				float t = Math.max(0, y) / (float) height;
				float radius = 0.6F + 5.6F * (float) Math.pow(1 - Math.min(t, 1F), 0.85);
				float twist = y * 0.18F + twistPhase;
				boolean hollow = y >= 1 && (y < top || (y > top && y <= top + 3));
				for (int x = -7; x <= 7; x++) {
					for (int z = -7; z <= 7; z++) {
						float d = Mth.sqrt(x * x + z * z);
						float ang = (float) Math.atan2(z, x);
						float shape = radius * (1 + 0.16F * Mth.cos(4 * (ang - twist)));
						if (y > height || d > shape) {
							if (y >= 1 && d <= 7) s.set(x, y, z, air);
							continue;
						}
						if (hollow && d <= shape - 1.3F) {
							s.set(x, y, z, air);
							continue;
						}
						float band = Mth.positiveModulo(ang - y * 0.25F, Mth.TWO_PI);
						BlockState block = band < 0.7F ? blue : packed;
						// crystal windows climbing round the tower, a ring of them in the chamber
						boolean window = y >= 2 && d > shape - 1.3F && ((y % 6 == 3 && Math.floorMod((int) ((ang + Mth.PI) / (Mth.HALF_PI)) + y / 6, 4) == 0)
								|| (y == top + 2 && Math.abs(x) + Math.abs(z) > 1 && (x == 0 || z == 0)));
						s.set(x, y, z, window ? crystal : block);
					}
				}
			}
			// foundation down to the ground
			for (int x = -6; x <= 6; x++) {
				for (int z = -6; z <= 6; z++) {
					if (x * x + z * z > 38) continue;
					for (int y = -2; y >= -12; y--) {
						BlockState g = s.get(x, y, z);
						if (!g.isAir() && !g.canBeReplaced() && !g.liquid()) break;
						s.set(x, y, z, packed);
					}
				}
			}
			// doorway at the front
			for (int y = 1; y <= 3; y++) for (int x = -1; x <= 1; x++) for (int z = 2; z <= 7; z++) s.set(x, y, z, air);
			// spiral stair up the inside wall, with a hole in the chamber floor where it arrives
			float a0 = -Mth.HALF_PI;
			int[] last = null, before = null;
			for (int y = 1; y <= top; y++) {
				float t = y / (float) height;
				float inner = 0.6F + 5.6F * (float) Math.pow(1 - t, 0.85) - 2.2F;
				float rr = Math.max(1.5F, inner);
				for (float off : new float[] {0F, 0.3F}) {
					float a = a0 + y * (Mth.TWO_PI / 12F) + off;
					int x = Math.round(Mth.cos(a) * rr), z = Math.round(Mth.sin(a) * rr);
					s.set(x, y, z, blue);
					if (off == 0F) {
						before = last;
						last = new int[] {x, z};
					}
				}
			}
			if (last != null) {
				s.set(last[0], top, last[1], blue);
				for (int[] p : new int[][] {last, before}) {
					if (p == null) continue;
					s.set(p[0], top + 1, p[1], air);
				}
				// clear head room over the last steps through the floor
				int[] p = before != null ? before : last;
				s.set(p[0], top, p[1], air);
			}
			// the chamber: a chest and a lantern
			s.chest(0, top + 1, 0, Direction.SOUTH, "ice_spire");
			s.set(1, top + 1, -1, b(Blocks.SOUL_LANTERN));
			// glowing crystal spikes jutting out and up
			int spikes = 4 + random.nextInt(3);
			for (int i = 0; i < spikes; i++) {
				int y0 = 3 + random.nextInt(Math.max(1, (int) (height * 0.7F)));
				float a = random.nextFloat() * Mth.TWO_PI;
				float t = y0 / (float) height;
				float r0 = 0.6F + 5.6F * (float) Math.pow(1 - t, 0.85);
				int len = 3 + random.nextInt(4);
				for (int k = 0; k < len; k++) {
					float r = r0 + k * 0.8F;
					int x = Math.round(Mth.cos(a) * r), z = Math.round(Mth.sin(a) * r);
					s.set(x, y0 + Math.round(k * 0.6F), z, crystal);
				}
			}
			return true;
		}
	}
}
