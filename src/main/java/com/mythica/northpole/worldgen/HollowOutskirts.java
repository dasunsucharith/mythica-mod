package com.mythica.northpole.worldgen;

import java.util.List;

import com.mythica.block.ModBlocks;
import com.mythica.entity.ElfEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/**
 * The rest of Tinsel Hollow (v1.1.0), outside the old snow wall: a ring road, Santa's Workshop
 * to the north, the market to the west, the skating pond to the east, seven more cottages, lamp
 * posts, little decorated trees and snowmen.
 *
 * <p>Under Krampus's curse (from Chapter 3 until the Star is lit) the whole Hollow is gloomy:
 * lights out, colours drained to grey, lanterns burning ghostly blue, windows broken, the
 * presents gone. {@link #restore} rebuilds it all bright and festive (and mends the wall).
 */
public final class HollowOutskirts {
	public static final int OUTER_R = 58;
	public static final int RING_R = 34;
	private static final double[] GATE_ANGLES = {-45, 45, 135, -135};
	/** Extra cottages: angle, distance. */
	private static final double[][] COTTAGES = {{70, 45}, {90, 45}, {110, 45}, {22, 47}, {-22, 47}, {158, 47}, {-158, 47}};
	private static final double[] LAMP_ANGLES = {15, 75, 105, 165, -15, -75, -105, -165};
	private static final double[] TREE_ANGLES = {60, 120, -60, -120};

	private HollowOutskirts() {
	}

	// ================================================================== positions

	static BlockPos off(TinselHollow h, double x, int y, double z) {
		return h.center.offset((int) Math.floor(x + 0.5), y, (int) Math.floor(z + 0.5));
	}

	static Vec3 polar(TinselHollow h, double deg, double r, double y) {
		double a = Math.toRadians(deg);
		return Vec3.atBottomCenterOf(h.center).add(Math.cos(a) * r, y, Math.sin(a) * r);
	}

	public static BlockPos workshop(TinselHollow h) {
		return h.center.offset(0, 0, -45);
	}

	/** In front of Santa's Workshop, where the portal home stands. */
	public static Vec3 workshopYard(TinselHollow h) {
		return Vec3.atBottomCenterOf(h.center).add(0, 1, -36);
	}

	/** The portal frame (the bottom middle of its opening, which runs along x). */
	public static BlockPos portalBase(TinselHollow h) {
		return h.center.offset(0, 1, -38);
	}

	public static Vec3 pond(TinselHollow h) {
		return Vec3.atBottomCenterOf(h.center).add(45, 1, 0);
	}

	public static Vec3 market(TinselHollow h) {
		return Vec3.atBottomCenterOf(h.center).add(-45, 1, 0);
	}

	private static Rotation facingCentre(double dx, double dz) {
		// local +z (the front) towards the centre
		if (Math.abs(dz) >= Math.abs(dx)) return dz < 0 ? Rotation.NONE : Rotation.CLOCKWISE_180;
		return dx < 0 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
	}

	// ================================================================== building

	/** Levels the ground round the old village and builds everything (festive; curse it after). */
	public static void build(ServerLevel level, TinselHollow h, RandomSource random) {
		BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState();
		Site s = new Site(level, h.center, random, Rotation.NONE);
		for (int x = -OUTER_R; x <= OUTER_R; x++) {
			for (int z = -OUTER_R; z <= OUTER_R; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d <= TinselHollow.RADIUS + 0.5 || d > OUTER_R + 0.5) continue;
				for (int y = 1; y <= TinselHollow.HEIGHT; y++) s.set(x, y, z, Blocks.AIR.defaultBlockState());
				if (d > OUTER_R - 1.5 && s.chance(0.5F)) {
					if (!s.get(x, 0, z).isAir()) s.set(x, 0, z, snow);
					continue;
				}
				s.set(x, 0, z, snow);
				for (int y = -1; y >= -10; y--) {
					BlockState b = s.get(x, y, z);
					if (!b.isAir() && !b.canBeReplaced() && !b.liquid()) break;
					s.set(x, y, z, snow);
				}
				for (int y = -2; y >= -16; y--) {
					BlockState b = s.get(x, y, z);
					if (b.isAir() || (b.canBeReplaced() && !b.liquid())) s.set(x, y, z, y > -4 ? snow : Blocks.STONE.defaultBlockState());
				}
			}
		}
		structures(level, h, random);
	}

	/** Everything above the ground (rebuilt as-is by {@link #restore}). */
	static void structures(ServerLevel level, TinselHollow h, RandomSource random) {
		BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState(), bricks = Blocks.STONE_BRICKS.defaultBlockState();
		// the ring road, and the gate roads carried on out to the edge
		for (int x = -RING_R - 2; x <= RING_R + 2; x++) {
			for (int z = -RING_R - 2; z <= RING_R + 2; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d >= RING_R - 1.2 && d <= RING_R + 1.2) level.setBlock(h.center.offset(x, 0, z), Math.abs(d - RING_R) > 0.9 ? bricks : planks, 2);
			}
		}
		for (double g : GATE_ANGLES) radialPath(level, h, g, TinselHollow.RADIUS, OUTER_R - 3);
		radialPath(level, h, -90, RING_R, 39);
		radialPath(level, h, 180, RING_R, 37);
		radialPath(level, h, 0, RING_R, 37);

		santasWorkshop(new Site(level, workshop(h), random, Rotation.NONE), random);
		pond(new Site(level, BlockPos.containing(pond(h)).below(), random, Rotation.NONE), random);
		market(new Site(level, BlockPos.containing(market(h)).below(), random, Rotation.NONE), random);

		int n = 0;
		int[] jobs = {ElfEntity.TOYMAKER, ElfEntity.BAKER, ElfEntity.WRAPPER, ElfEntity.LAMPLIGHTER, ElfEntity.MECHANIC, ElfEntity.TOYMAKER, ElfEntity.BAKER};
		for (double[] c : COTTAGES) {
			Vec3 p = polar(h, c[0], c[1], 0);
			BlockPos at = BlockPos.containing(p.x, h.center.getY(), p.z);
			Site house = new Site(level, at, random, facingCentre(h.center.getX() - at.getX(), h.center.getZ() - at.getZ()));
			ElfVillage.cottage(house, ElfVillage.ROOFS[n % ElfVillage.ROOFS.length], jobs[n], random);
			for (int k = 4; k <= 6; k++) for (int w = -1; w <= 1; w++) house.set(w, 0, k, planks);
			radialPath(level, h, c[0], RING_R, c[1] - 6);
			n++;
		}
		for (double a : LAMP_ANGLES) {
			Vec3 p = polar(h, a, RING_R + 2.2, 0);
			BlockPos b = BlockPos.containing(p.x, h.center.getY(), p.z);
			for (int y = 1; y <= 3; y++) level.setBlock(b.above(y), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
			level.setBlock(b.above(4), Blocks.LANTERN.defaultBlockState(), 3);
		}
		for (double a : TREE_ANGLES) {
			Vec3 p = polar(h, a, 53, 0);
			littleTree(level, BlockPos.containing(p.x, h.center.getY(), p.z), random);
		}
	}

	private static void radialPath(ServerLevel level, TinselHollow h, double deg, double r0, double r1) {
		double a = Math.toRadians(deg);
		for (double r = r0; r <= r1; r += 0.5) {
			for (double w = -1.2; w <= 1.2; w += 0.6) {
				double x = Math.cos(a) * r - Math.sin(a) * w, z = Math.sin(a) * r + Math.cos(a) * w;
				level.setBlock(off(h, x, 0, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
			}
		}
	}

	/** Santa's Workshop: a long red hall, white trim, a steep dark roof, the door facing the village (+z). */
	private static void santasWorkshop(Site s, RandomSource random) {
		BlockState air = Blocks.AIR.defaultBlockState(), red = Blocks.DYED_TERRACOTTA.red().defaultBlockState();
		BlockState trim = Blocks.CONCRETE.white().defaultBlockState(), post = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
		BlockState floor = Blocks.SPRUCE_PLANKS.defaultBlockState();
		Block roof = Blocks.DEEPSLATE_TILE_STAIRS;
		int X = 8, Z = 5, H = 7;
		s.fill(-X - 1, 0, -Z - 1, X + 1, 0, Z + 1, Blocks.STONE_BRICKS.defaultBlockState());
		s.fill(-X + 1, 0, -Z + 1, X - 1, 0, Z - 1, floor);
		for (int y = 1; y <= H; y++) {
			for (int x = -X; x <= X; x++) {
				for (int z = -Z; z <= Z; z++) {
					boolean edge = Math.abs(x) == X || Math.abs(z) == Z;
					if (!edge) {
						s.set(x, y, z, air);
						continue;
					}
					boolean isPost = (Math.abs(x) == X || x % 4 == 0) && (Math.abs(z) == Z || z == 0);
					s.set(x, y, z, isPost ? post : y == H ? trim : red);
				}
			}
		}
		// windows (two tall rows) along the long walls, and in the ends
		for (int x : new int[] {-6, -2, 2, 6}) {
			for (int y : new int[] {2, 3, 5}) {
				s.set(x, y, -Z, Landmarks.pane(true));
				if (Math.abs(x) > 1) s.set(x, y, Z, Landmarks.pane(true));
			}
		}
		for (int z : new int[] {-2, 2}) {
			for (int y : new int[] {2, 3, 5}) {
				s.set(-X, y, z, Landmarks.pane(false));
				s.set(X, y, z, Landmarks.pane(false));
			}
		}
		// the great door: an open arch, three wide and four high, a wreath and a golden star above
		s.fill(-1, 1, Z, 1, 4, Z, air);
		s.set(-1, 4, Z, Landmarks.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		s.set(1, 4, Z, Landmarks.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 5; dy <= 7; dy++) {
				if (dx == 0 && dy == 6) s.set(0, 6, Z + 1, Blocks.GOLD_BLOCK.defaultBlockState());
				else s.set(dx, dy, Z + 1, Landmarks.persistent(ModBlocks.FROSTED_PINE_LIGHTS));
			}
		}
		for (int x : new int[] {-3, 3}) s.set(x, 3, Z + 1, Blocks.LANTERN.defaultBlockState());
		for (int x : new int[] {-3, 3}) s.set(x, 2, Z + 1, Blocks.SPRUCE_FENCE.defaultBlockState());
		for (int x : new int[] {-3, 3}) s.set(x, 1, Z + 1, Blocks.SPRUCE_FENCE.defaultBlockState());
		// steep roof along x, gable ends filled
		for (int k = 0; k <= Z; k++) {
			for (int x = -X - 1; x <= X + 1; x++) {
				s.set(x, H + 1 + k, Z + 1 - k, Landmarks.stairs(roof, Direction.NORTH));
				s.set(x, H + 1 + k, -Z - 1 + k, Landmarks.stairs(roof, Direction.SOUTH));
			}
		}
		int top = H + Z + 2;
		for (int x = -X - 1; x <= X + 1; x++) {
			s.set(x, top, 0, Blocks.DEEPSLATE_TILES.defaultBlockState());
			s.set(x, top + 1, 0, Blocks.SNOW.defaultBlockState());
		}
		for (int y = H + 1; y <= top; y++) {
			for (int z = -(top - y); z <= top - y; z++) {
				s.set(-X, y, z, red);
				s.set(X, y, z, red);
			}
		}
		// a chimney up the back wall
		for (int y = 1; y <= H + 6; y++) s.set(5, y, -Z, Blocks.BRICKS.defaultBlockState());
		s.set(5, H + 7, -Z, Blocks.CAMPFIRE.defaultBlockState());

		// inside: Santa's big chair at the back, workbenches down both sides, presents everywhere
		s.set(0, 1, -Z + 1, Landmarks.stairs(Blocks.RED_NETHER_BRICK_STAIRS, Direction.SOUTH));
		for (int x : new int[] {-1, 1}) {
			s.set(x, 1, -Z + 1, Blocks.GOLD_BLOCK.defaultBlockState());
			s.set(x, 2, -Z + 1, Landmarks.candle(Blocks.DYED_CANDLE.red(), 3));
		}
		for (int z = -Z + 2; z <= Z - 1; z++) s.set(0, 1, z, Blocks.CARPET.red().defaultBlockState());
		Block[] benches = {Blocks.CRAFTING_TABLE, Blocks.LOOM, Blocks.SMITHING_TABLE, Blocks.CARTOGRAPHY_TABLE, Blocks.FLETCHING_TABLE};
		for (int x = -X + 2; x <= X - 2; x += 2) {
			if (Math.abs(x) <= 1) continue;
			s.set(x, 1, -2, benches[Math.floorMod(x, benches.length)].defaultBlockState());
			s.set(x, 1, 2, benches[Math.floorMod(x + 1, benches.length)].defaultBlockState());
			if (random.nextBoolean()) s.set(x, 2, -2, Landmarks.present(random));
			if (random.nextBoolean()) s.set(x, 2, 2, Landmarks.present(random));
		}
		for (int k = 0; k < 14; k++) {
			int x = random.nextInt(2 * X - 3) - X + 2, z = random.nextBoolean() ? -Z + 1 : Z - 1;
			if (Math.abs(x) <= 2) continue;
			s.set(x, 1, z, Landmarks.present(random));
			if (random.nextInt(3) == 0) s.set(x, 2, z, Landmarks.present(random));
		}
		for (int x = -X + 2; x <= X - 2; x += 4) {
			for (int y = H; y < top; y++) s.set(x, y, 0, Blocks.IRON_CHAIN.defaultBlockState());
			s.set(x, H - 1, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		s.chest(-X + 1, 1, -Z + 1, Direction.SOUTH, "elf_house");
	}

	/** The skating pond: an oval of ice in a snow bank, a fence with a way in on the village side, benches, two snowmen. */
	private static void pond(Site s, RandomSource random) {
		int rx = 9, rz = 7;
		for (int x = -rx - 2; x <= rx + 2; x++) {
			for (int z = -rz - 2; z <= rz + 2; z++) {
				double e = Math.sqrt((x * x) / (double) (rx * rx) + (z * z) / (double) (rz * rz));
				if (e <= 1.0) {
					s.set(x, 0, z, Blocks.PACKED_ICE.defaultBlockState());
					s.set(x, -1, z, Blocks.PACKED_ICE.defaultBlockState());
				} else if (e <= 1.22) {
					s.set(x, 0, z, Blocks.SNOW_BLOCK.defaultBlockState());
					if (x > -rx + 1 || Math.abs(z) > 1) s.set(x, 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
				}
			}
		}
		for (int x = -4; x <= 4; x += 4) {
			s.set(x, 1, -rz - 3, Landmarks.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
			s.set(x, 1, rz + 3, Landmarks.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH));
		}
		for (int z : new int[] {-rz - 3, rz + 3}) {
			for (int y = 1; y <= 3; y++) s.set(-rx - 3, y, z, Blocks.SPRUCE_FENCE.defaultBlockState());
			s.set(-rx - 3, 4, z, Blocks.LANTERN.defaultBlockState());
		}
		snowman(s, 0, -rz - 5);
		snowman(s, 0, rz + 5);
	}

	private static void snowman(Site s, int x, int z) {
		s.set(x, 1, z, Blocks.SNOW_BLOCK.defaultBlockState());
		s.set(x, 2, z, Blocks.SNOW_BLOCK.defaultBlockState());
		s.set(x, 3, z, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(net.minecraft.world.level.block.CarvedPumpkinBlock.FACING, Direction.WEST));
	}

	/** The Christmas market: a little square of stalls with striped canopies, two rows facing an aisle. */
	private static void market(Site s, RandomSource random) {
		for (int x = -9; x <= 9; x++) {
			for (int z = -9; z <= 9; z++) {
				if (x * x + z * z <= 9 * 9 + 2) s.set(x, 0, z, ((x + z) & 1) == 0 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
			}
		}
		Block[][] canopies = {{Blocks.WOOL.red(), Blocks.WOOL.white()}, {Blocks.WOOL.green(), Blocks.WOOL.white()}, {Blocks.WOOL.red(), Blocks.WOOL.green()}};
		int n = 0;
		for (int side : new int[] {-1, 1}) {
			for (int zc : new int[] {-5, 0, 5}) {
				int xc = side * 4;
				Block[] c = canopies[n++ % canopies.length];
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						boolean corner = dx != 0 && dz != 0;
						if (corner) for (int y = 1; y <= 2; y++) s.set(xc + dx, y, zc + dz, Blocks.SPRUCE_FENCE.defaultBlockState());
						s.set(xc + dx, 3, zc + dz, ((dz + 1) & 1) == 0 ? c[0].defaultBlockState() : c[1].defaultBlockState());
					}
				}
				// the counter faces the aisle
				int fx = xc - side;
				for (int dz = -1; dz <= 1; dz++) {
					if (dz != 0) continue;
					s.set(fx, 1, zc + dz, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
				}
				s.set(xc + side, 1, zc, Blocks.BARREL.defaultBlockState());
				BlockState ware = switch (random.nextInt(4)) {
					case 0 -> Blocks.CAKE.defaultBlockState();
					case 1 -> Landmarks.present(random);
					case 2 -> Landmarks.candle(Blocks.DYED_CANDLE.red(), 3);
					default -> Landmarks.b(NorthPoleFeatures.randomOrnament(random));
				};
				s.set(xc, 1, zc, ware);
			}
		}
		for (int z : new int[] {-8, 8}) {
			for (int y = 1; y <= 3; y++) s.set(0, y, z, Blocks.SPRUCE_FENCE.defaultBlockState());
			s.set(0, 4, z, Blocks.LANTERN.defaultBlockState());
		}
		snowman(s, 0, -11);
		snowman(s, 0, 11);
	}

	/** A little decorated pine: lights, a few ornaments, a glowing tip. */
	private static void littleTree(ServerLevel level, BlockPos base, RandomSource random) {
		BlockState log = ModBlocks.FROSTED_PINE_LOG.defaultBlockState();
		BlockState leaves = Landmarks.persistent(ModBlocks.FROSTED_PINE_LEAVES), lights = Landmarks.persistent(ModBlocks.FROSTED_PINE_LIGHTS);
		for (int y = 1; y <= 5; y++) level.setBlock(base.above(y), log, 2);
		int[][] tiers = {{2, 2}, {3, 2}, {4, 1}, {5, 1}, {6, 0}};
		for (int[] t : tiers) {
			int y = t[0], r = t[1];
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (x == 0 && z == 0 && y < 6) continue;
					if (x * x + z * z > r * r + 1) continue;
					level.setBlock(base.offset(x, y, z), random.nextInt(3) == 0 ? lights : leaves, 2);
				}
			}
		}
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (random.nextBoolean()) level.setBlock(base.offset(d.getStepX() * 2, 1, d.getStepZ() * 2), Landmarks.b(NorthPoleFeatures.randomOrnament(random)), 2);
		}
		level.setBlock(base.above(7), Blocks.GLOWSTONE.defaultBlockState(), 2);
	}

	// ================================================================== the curse, and lifting it

	/**
	 * Krampus's curse over the whole Hollow: the lights go out (the great tree's too), colours
	 * fade to grey, lanterns burn ghostly blue, windows and fences break and the presents vanish.
	 * The Chapter 3 bits (wall gaps, the lamp-post candles, the bell) are left alone.
	 */
	public static void curse(ServerLevel level, TinselHollow h, RandomSource random) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		List<BlockPos> lamps = h.lamps();
		for (int x = -OUTER_R; x <= OUTER_R; x++) {
			for (int z = -OUTER_R; z <= OUTER_R; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d > OUTER_R + 0.5) continue;
				boolean core = d < TinselHollow.WALL_R + 1.5;
				for (int y = -1; y <= TinselHollow.HEIGHT; y++) {
					p.set(h.center.getX() + x, h.center.getY() + y, h.center.getZ() + z);
					BlockState s = level.getBlockState(p);
					if (s.isAir()) continue;
					BlockState to = cursed(s, core, random);
					if (to != null && to != s && !lamps.contains(p)) level.setBlock(p, to, 2);
				}
			}
		}
	}

	private static BlockState cursed(BlockState s, boolean core, RandomSource random) {
		Block b = s.getBlock();
		if (b == ModBlocks.FROSTED_PINE_LIGHTS) return random.nextInt(4) == 0 ? Blocks.AIR.defaultBlockState() : Landmarks.persistent(ModBlocks.FROSTED_PINE_LEAVES);
		if (b == ModBlocks.FROSTED_PINE_LEAVES) return random.nextInt(5) == 0 ? Blocks.AIR.defaultBlockState() : null;
		if (b == ModBlocks.RED_ORNAMENT || b == ModBlocks.GOLD_ORNAMENT || b == ModBlocks.BLUE_ORNAMENT) return ModBlocks.SILVER_ORNAMENT.defaultBlockState();
		if (b == ModBlocks.PRESENT) return Blocks.AIR.defaultBlockState();
		if (b == Blocks.GLOWSTONE || b == Blocks.SEA_LANTERN || b == Blocks.SHROOMLIGHT) return Blocks.COAL_BLOCK.defaultBlockState();
		if (b == Blocks.END_ROD) return Blocks.AIR.defaultBlockState();
		if (b == Blocks.GOLD_BLOCK) return Blocks.RAW_IRON_BLOCK.defaultBlockState();
		if (b == Blocks.LANTERN) return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, s.getValue(LanternBlock.HANGING));
		if (b == Blocks.CAMPFIRE) return s.setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false);
		if (s.getBlock() instanceof CandleBlock && s.getValue(CandleBlock.LIT)) return s.setValue(CandleBlock.LIT, false);
		if (b == Blocks.DYED_TERRACOTTA.red()) return Blocks.DYED_TERRACOTTA.gray().defaultBlockState();
		if (b == Blocks.WOOL.red() || b == Blocks.WOOL.green()) return Blocks.WOOL.gray().defaultBlockState();
		if (b == Blocks.WOOL.white()) return Blocks.WOOL.lightGray().defaultBlockState();
		if (b == Blocks.CARPET.red()) return Blocks.CARPET.gray().defaultBlockState();
		if (b == Blocks.RED_NETHER_BRICKS) return Blocks.NETHER_BRICKS.defaultBlockState();
		if (b == Blocks.CONCRETE.white()) return Blocks.CONCRETE.lightGray().defaultBlockState();
		if (b == Blocks.CAKE) return Blocks.AIR.defaultBlockState();
		if (b == Blocks.GLASS_PANE && random.nextInt(3) == 0) return Blocks.AIR.defaultBlockState();
		if (!core && b == Blocks.SPRUCE_FENCE && random.nextInt(8) == 0) return Blocks.AIR.defaultBlockState();
		return null;
	}

	/**
	 * The curse lifts: everything rebuilt bright and new (the old village and the outskirts, but
	 * not the ground), the wall mended, every lamp lit. Builds the same plan with the same dice,
	 * so the Hollow looks the same as before the curse, only lovelier.
	 */
	public static void restore(ServerLevel level, TinselHollow h) {
		RandomSource random = RandomSource.create(h.center.asLong());
		h.structures(level, random);
		structures(level, h, random);
		BlockState wall = Blocks.SNOW_BLOCK.defaultBlockState();
		for (List<BlockPos> gap : h.gaps()) {
			for (BlockPos c : gap) level.setBlock(c, wall, 2);
			for (BlockPos c : gap) {
				if (!gap.contains(c.above())) level.setBlock(c.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
				level.setBlock(c.below(c.getY() - h.center.getY()), wall, 2);
			}
		}
		for (BlockPos lp : h.lamps()) {
			BlockState s = level.getBlockState(lp);
			if (s.getBlock() instanceof CandleBlock) level.setBlock(lp, s.setValue(CandleBlock.LIT, true), 3);
		}
	}
}
