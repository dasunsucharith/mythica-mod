package com.mythica.northpole.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mojang.serialization.MapCodec;
import com.mythica.block.ModBlocks;
import com.mythica.entity.ElfEntity;
import com.mythica.entity.ModEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * An Elf Village: a snowy square round a great decorated Christmas tree with lamp posts and
 * benches, and four cottages facing it, each home to two elves. Between them the village has
 * every job (toymaker, baker, gift wrapper, lamplighter, sleigh mechanic), and a couple of snow
 * golems keep watch. Elves work near home by day, gather at the tree at dusk and go home at night.
 *
 * <p>Placed late (after the trees) so the plot can be cleared of them; it fits in the 3x3 chunks
 * a feature may touch (radius 15 round the origin).
 */
public record ElfVillage() implements Feature {
	public static final MapCodec<ElfVillage> CODEC = MapCodec.unit(ElfVillage::new);
	private static final int R = 15;
	/** The four houses: offset from the centre and the turn that makes their door face it. */
	private static final int[][] HOUSES = {{0, -11}, {11, 0}, {0, 11}, {-11, 0}};
	private static final Rotation[] FACING = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
	private static final Block[][] ROOFS = {
			{Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICKS, Blocks.RED_NETHER_BRICK_SLAB},
			{Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB},
			{Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB},
			{Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB},
			{Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICKS, Blocks.MUD_BRICK_SLAB}};

	@Override
	public MapCodec<ElfVillage> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		Site s = new Site(level, origin, random, Rotation.NONE);
		if (s.unevenness(-R, -R, R, R) > 5 || s.wet(-R, -R, R, R)) return false;
		BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState();
		s.prepareDisc(R, 24, snow, snow);
		square(s, random);

		// households: every job at least once, then a few more; each house a pair of elves
		List<Integer> jobs = new ArrayList<>(List.of(0, 1, 2, 3, 4));
		for (int i = 0; i < 3; i++) jobs.add(random.nextInt(5));
		Collections.shuffle(jobs, new java.util.Random(random.nextLong()));
		List<Block[]> roofs = new ArrayList<>(List.of(ROOFS));
		Collections.shuffle(roofs, new java.util.Random(random.nextLong()));
		for (int h = 0; h < 4; h++) {
			BlockPos at = origin.offset(HOUSES[h][0], 0, HOUSES[h][1]);
			Site house = new Site(level, at, random, FACING[h]);
			int jobA = jobs.get(h * 2), jobB = jobs.get(h * 2 + 1);
			cottage(house, roofs.get(h), jobA, random);
			// a path from the square to the door
			for (int k = 4; k <= 7; k++) for (int w = -1; w <= 1; w++) house.set(w, 0, k, Blocks.SPRUCE_PLANKS.defaultBlockState());
			boolean pairFemale = random.nextBoolean();
			spawnElf(level, house, 0, 1, 1, pairFemale, jobA, origin, random);
			spawnElf(level, house, 1, 1, -1, !pairFemale, jobB, origin, random);
		}
		for (int i = 0; i < 2; i++) {
			SnowGolem golem = net.minecraft.world.entity.EntityTypes.SNOW_GOLEM.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (golem == null) continue;
			int x = i == 0 ? 7 : -7, z = i == 0 ? -7 : 7;
			golem.snapTo(origin.getX() + x + 0.5, origin.getY() + 1, origin.getZ() + z + 0.5, random.nextFloat() * 360, 0);
			golem.setPersistenceRequired();
			level.addFreshEntity(golem);
		}
		return true;
	}

	private static void spawnElf(WorldGenLevel level, Site house, int x, int y, int z, boolean female, int job, BlockPos square,
			RandomSource random) {
		ElfEntity elf = ModEntities.ELF.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (elf == null) return;
		BlockPos p = house.at(x, y, z);
		elf.setup(female, job, random);
		elf.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, random.nextFloat() * 360, 0);
		elf.setHomes(house.at(0, 1, 0), square.above());
		elf.setPersistenceRequired();
		level.addFreshEntity(elf);
	}

	// ------------------------------------------------------------------ the square

	private static void square(Site s, RandomSource random) {
		BlockState brick = Blocks.STONE_BRICKS.defaultBlockState(), snowBrick = Blocks.SNOW_BLOCK.defaultBlockState();
		for (int x = -7; x <= 7; x++) {
			for (int z = -7; z <= 7; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d <= 7.2) s.set(x, 0, z, d > 6 ? brick : (x + z) % 2 == 0 ? snowBrick : Blocks.POLISHED_DIORITE.defaultBlockState());
			}
		}
		// the great tree: trunk, tiers of frosted pine strung with lights, a glowing star on top
		BlockState log = ModBlocks.FROSTED_PINE_LOG.defaultBlockState();
		BlockState leaves = Landmarks.persistent(ModBlocks.FROSTED_PINE_LEAVES), lights = Landmarks.persistent(ModBlocks.FROSTED_PINE_LIGHTS);
		for (int y = 1; y <= 11; y++) s.set(0, y, 0, log);
		// spruce-like layers: wide skirts with narrower bands between, rounded, tapering to the top
		int[][] tiers = {{2, 4}, {3, 3}, {4, 2}, {5, 3}, {6, 2}, {7, 1}, {8, 2}, {9, 1}, {10, 1}, {11, 0}};
		for (int[] t : tiers) {
			int y = t[0], r = t[1];
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (x == 0 && z == 0 && y < 11) continue;
					if (x * x + z * z > r * r + (r > 2 ? 1 : 0)) continue;
					boolean rim = x * x + z * z >= (r - 1) * (r - 1) + 1;
					s.set(x, y, z, rim && random.nextInt(3) == 0 ? lights : (random.nextInt(6) == 0 ? lights : leaves));
				}
			}
		}
		for (int y : new int[] {3, 5, 7}) {
			for (Direction d : Direction.Plane.HORIZONTAL) {
				int r = y == 3 ? 4 : y == 5 ? 4 : 3;
				if (random.nextBoolean()) s.set(d.getStepX() * r, y - 1, d.getStepZ() * r, Landmarks.b(NorthPoleFeatures.randomOrnament(random)));
			}
		}
		s.set(0, 12, 0, Blocks.GLOWSTONE.defaultBlockState());
		s.set(0, 13, 0, Blocks.END_ROD.defaultBlockState());
		for (Direction d : Direction.Plane.HORIZONTAL) s.set(d.getStepX(), 12, d.getStepZ(), Blocks.GOLD_BLOCK.defaultBlockState());
		// presents piled under the tree
		for (int i = 0; i < 6; i++) {
			int x = random.nextInt(9) - 4, z = random.nextInt(9) - 4;
			int d2 = x * x + z * z;
			if (d2 >= 10 && d2 <= 18) s.set(x, 1, z, Landmarks.present(random));
		}
		// benches facing the tree and lamp posts on the diagonals
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int bx = d.getStepX() * 5, bz = d.getStepZ() * 5;
			Direction side = d.getClockWise();
			for (int k = -1; k <= 1; k += 2) {
				s.set(bx + side.getStepX() * k * 2, 1, bz + side.getStepZ() * k * 2,
						Landmarks.stairs(Blocks.SPRUCE_STAIRS, d));
			}
		}
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				for (int y = 1; y <= 3; y++) s.set(sx * 5, y, sz * 5, Blocks.SPRUCE_FENCE.defaultBlockState());
				s.set(sx * 5, 4, sz * 5, Blocks.LANTERN.defaultBlockState());
			}
		}
	}

	// ------------------------------------------------------------------ a cottage (door at +z)

	private static void cottage(Site s, Block[] roof, int job, RandomSource random) {
		BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState(), post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		s.fill(-3, 0, -3, 3, 0, 3, Blocks.STONE_BRICKS.defaultBlockState());
		s.fill(-2, 0, -2, 2, 0, 2, planks);
		for (int y = 1; y <= 3; y++) {
			for (int k = -3; k <= 3; k++) {
				boolean corner = Math.abs(k) == 3;
				s.set(k, y, -3, corner ? post : planks);
				s.set(k, y, 3, corner ? post : planks);
				s.set(-3, y, k, corner ? post : planks);
				s.set(3, y, k, corner ? post : planks);
			}
		}
		s.fill(-2, 1, -2, 2, 6, 2, air);
		s.set(-3, 2, 0, Landmarks.pane(false));
		s.set(3, 2, 0, Landmarks.pane(false));
		s.set(-1, 2, -3, Landmarks.pane(true));
		s.set(1, 2, -3, Landmarks.pane(true));
		s.set(-2, 2, 3, Landmarks.pane(true));
		s.set(2, 2, 3, Landmarks.pane(true));
		BlockState door = Landmarks.facing(Blocks.SPRUCE_DOOR, Direction.NORTH);
		s.set(0, 1, 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		s.set(0, 2, 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		// gable roof along x
		for (int k = 0; k <= 3; k++) {
			for (int x = -4; x <= 4; x++) {
				s.set(x, 4 + k, 4 - k, Landmarks.stairs(roof[0], Direction.NORTH));
				s.set(x, 4 + k, -4 + k, Landmarks.stairs(roof[0], Direction.SOUTH));
			}
		}
		for (int x = -4; x <= 4; x++) {
			s.set(x, 7, 0, roof[1].defaultBlockState());
			s.set(x, 8, 0, roof[2].defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
		}
		for (int k = 1; k <= 2; k++) {
			for (int z = -3 + k; z <= 3 - k; z++) {
				s.set(-3, 3 + k, z, planks);
				s.set(3, 3 + k, z, planks);
			}
		}
		// ornaments under the front eave, a wreath-ish lantern pair by the door, a chimney
		for (int x = -4; x <= 4; x += 2) s.set(x, 3, 4, Landmarks.b(NorthPoleFeatures.randomOrnament(random)));
		for (int x : new int[] {-1, 1}) s.set(x, 3, 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		if (random.nextInt(3) > 0) {
			for (int y = 1; y <= 9; y++) s.set(2, y, -4, Blocks.BRICKS.defaultBlockState());
			s.set(2, 10, -4, Blocks.CAMPFIRE.defaultBlockState());
		}
		// inside: two beds, a job bench, a chest, a lantern, a rug
		bed(s, -2, -2, Blocks.BED.red());
		bed(s, 2, -2, Blocks.BED.green());
		Block bench = switch (job) {
			case ElfEntity.BAKER -> Blocks.SMOKER;
			case ElfEntity.WRAPPER -> Blocks.LOOM;
			case ElfEntity.LAMPLIGHTER -> Blocks.CARTOGRAPHY_TABLE;
			case ElfEntity.MECHANIC -> Blocks.SMITHING_TABLE;
			default -> Blocks.CRAFTING_TABLE;
		};
		BlockState benchState = bench.defaultBlockState();
		if (benchState.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)) {
			benchState = benchState.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.EAST);
		}
		s.set(-2, 1, 1, benchState);
		s.chest(2, 1, 1, Direction.WEST, "elf_house");
		s.set(0, 6, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		for (int z = -1; z <= 2; z++) s.set(0, 1, z, Blocks.CARPET.red().defaultBlockState());
		s.set(0, 1, -2, Landmarks.candle(Blocks.DYED_CANDLE.red(), 3));
		s.set(0, 1, -2, Blocks.SPRUCE_FENCE.defaultBlockState());
		s.set(0, 2, -2, Landmarks.candle(Blocks.DYED_CANDLE.white(), 2));
		// a present on the doorstep, sometimes
		if (random.nextBoolean()) s.set(random.nextBoolean() ? -2 : 2, 1, 4, Landmarks.present(random));
	}

	private static void bed(Site s, int x, int z, Block bed) {
		// head against the back wall
		BlockState b = bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
		s.set(x, 1, z, b.setValue(BedBlock.PART, BedPart.HEAD));
		s.set(x, 1, z + 1, b.setValue(BedBlock.PART, BedPart.FOOT));
	}

	@SuppressWarnings("unused")
	private static BlockState upsideDown(Block stairs, Direction d) {
		return Landmarks.stairs(stairs, d).setValue(StairBlock.HALF, Half.TOP);
	}
}
