package com.mythica.northpole.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.mythica.entity.ElfEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;

/**
 * Tinsel Hollow, Pip's home village (Chapter 3), built by the story: the great tree in a snowy
 * square, four cottages facing it (the Mayor's hall north, Holly's bakery east, Grandpa
 * Tinker's workshop south, a family house west), and a snow wall round it all with four gates on
 * the diagonals.
 *
 * <p>Ready for the siege, but not ready enough: the goblins have
 * <ul>
 * <li>knocked three gaps in the wall ({@link #gaps}),</li>
 * <li>snuffed the candles on the eight lamp posts ({@link #lamps}),</li>
 * <li>and Tinker's four Nutcracker Guards stand unwound in front of his workshop ({@link #guardSpots}).</li>
 * </ul>
 * The village alarm bell ({@link #bell}) stands by the Mayor's door.
 *
 * <p>Positions are worked out from the centre, so the story can rebuild them without saving
 * anything but the centre.
 */
public final class TinselHollow {
	public static final int WALL_R = 24;
	public static final int RADIUS = 31;
	public static final int HEIGHT = 24;
	/** Cottage offsets from the centre, the turn that faces their door to the square, and their job. */
	private static final int[][] HOUSES = {{0, -15}, {15, 0}, {0, 15}, {-15, 0}};
	private static final Rotation[] FACING = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
	public static final int MAYOR = 0, BAKERY = 1, WORKSHOP = 2, FAMILY = 3;
	private static final int[] JOBS = {ElfEntity.WRAPPER, ElfEntity.BAKER, ElfEntity.TOYMAKER, ElfEntity.MECHANIC};
	/** Gaps knocked in the wall, by angle (north, east, west). */
	private static final double[] GAP_ANGLES = {-90, 0, 180};
	private static final double[] GATE_ANGLES = {-45, 45, 135, -135};

	public final BlockPos center;

	public TinselHollow(BlockPos center) {
		this.center = center.immutable();
	}

	// ================================================================== positions

	private BlockPos off(double x, int y, double z) {
		return this.center.offset((int) Math.floor(x + 0.5), y, (int) Math.floor(z + 0.5));
	}

	private Vec3 polar(double deg, double r, double y) {
		double a = Math.toRadians(deg);
		return Vec3.atBottomCenterOf(this.center).add(Math.cos(a) * r, y, Math.sin(a) * r);
	}

	/** Where a house's elves stand (just outside the door). */
	public Vec3 doorstep(int house) {
		int[] h = HOUSES[house];
		double dx = -Math.signum(h[0]) * 4.5, dz = -Math.signum(h[1]) * 4.5;
		return Vec3.atBottomCenterOf(this.center).add(h[0] + dx, 1, h[1] + dz);
	}

	/** Inside a house (where its elves hide during the siege). */
	public Vec3 inside(int house) {
		int[] h = HOUSES[house];
		return Vec3.atBottomCenterOf(this.center).add(h[0], 1, h[1]);
	}

	public BlockPos bell() {
		return this.off(3, 1, -10);
	}

	public Vec3 square() {
		return Vec3.atBottomCenterOf(this.center).add(0, 1, -6);
	}

	/** Candle on top of each of the eight lamp posts. */
	public List<BlockPos> lamps() {
		List<BlockPos> out = new ArrayList<>();
		for (int k = 0; k < 8; k++) {
			Vec3 p = this.polar(-67.5 + 45 * k, 19.5, 0);
			out.add(BlockPos.containing(p.x, this.center.getY() + 4, p.z));
		}
		return out;
	}

	/** The blocks missing from each gap in the wall (two high, three wide). */
	public List<List<BlockPos>> gaps() {
		List<List<BlockPos>> out = new ArrayList<>();
		for (double g : GAP_ANGLES) {
			List<BlockPos> cells = new ArrayList<>();
			for (BlockPos c : this.ringCells()) {
				double ang = Math.toDegrees(Math.atan2(c.getZ() - this.center.getZ(), c.getX() - this.center.getX()));
				if (angleDiff(ang, g) * Math.PI / 180 * WALL_R <= 1.6) {
					cells.add(c.above());
					cells.add(c.above(2));
				}
			}
			out.add(cells);
		}
		return out;
	}

	/** Where each of Tinker's Nutcrackers stands, flanking the workshop path (facing north). */
	public List<Vec3> guardSpots() {
		List<Vec3> out = new ArrayList<>();
		for (double x : new double[] {-6, -4.5, 4.5, 6}) out.add(Vec3.atBottomCenterOf(this.center).add(x, 1, 9.5));
		return out;
	}

	/** Outside each gate, where attackers gather. */
	public List<Vec3> gateOutside() {
		List<Vec3> out = new ArrayList<>();
		for (double g : GATE_ANGLES) out.add(this.polar(g, RADIUS + 3, 1));
		return out;
	}

	public Vec3 gateInside(int k) {
		return this.polar(GATE_ANGLES[k], WALL_R - 3, 1);
	}

	/** The way in for an arriving hero: just inside the south-west gate. */
	public Vec3 arrival() {
		return this.polar(135, WALL_R + 4, 1);
	}

	public boolean inVillage(Vec3 p) {
		double dx = p.x - this.center.getX() - 0.5, dz = p.z - this.center.getZ() - 0.5;
		return dx * dx + dz * dz < (WALL_R + 1) * (WALL_R + 1);
	}

	private List<BlockPos> ringCells() {
		List<BlockPos> out = new ArrayList<>();
		for (int x = -WALL_R - 1; x <= WALL_R + 1; x++) {
			for (int z = -WALL_R - 1; z <= WALL_R + 1; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d >= WALL_R - 0.5 && d < WALL_R + 0.5) out.add(this.center.offset(x, 0, z));
			}
		}
		return out;
	}

	private static double angleDiff(double a, double b) {
		double d = Math.abs(a - b) % 360;
		return d > 180 ? 360 - d : d;
	}

	private boolean near(BlockPos c, double[] angles, double halfWidth) {
		double ang = Math.toDegrees(Math.atan2(c.getZ() - this.center.getZ(), c.getX() - this.center.getX()));
		for (double g : angles) {
			if (angleDiff(ang, g) * Math.PI / 180 * WALL_R <= halfWidth) return true;
		}
		return false;
	}

	// ================================================================== building

	/** The whole Hollow, ground and all: the old walled village and its outskirts (v1.1.0). */
	public void build(ServerLevel level, RandomSource random) {
		Site s = new Site(level, this.center, random, Rotation.NONE);
		BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState();
		s.prepareDisc(RADIUS, HEIGHT, snow, snow);
		this.structures(level, random);
		HollowOutskirts.build(level, this, random);
	}

	/** The old walled village above the ground (also rebuilt, bright and new, when the curse lifts). */
	void structures(ServerLevel level, RandomSource random) {
		Site s = new Site(level, this.center, random, Rotation.NONE);
		ElfVillage.square(s, random);

		for (int h = 0; h < 4; h++) {
			BlockPos at = this.center.offset(HOUSES[h][0], 0, HOUSES[h][1]);
			Site house = new Site(level, at, random, FACING[h]);
			ElfVillage.cottage(house, ElfVillage.ROOFS[h], JOBS[h], random);
			for (int k = 4; k <= 8; k++) for (int w = -1; w <= 1; w++) house.set(w, 0, k, Blocks.SPRUCE_PLANKS.defaultBlockState());
		}

		// paths from the square out through the four gates
		for (double g : GATE_ANGLES) {
			double a = Math.toRadians(g);
			for (double r = 7; r <= RADIUS; r += 0.5) {
				for (double w = -1.2; w <= 1.2; w += 0.6) {
					double x = Math.cos(a) * r - Math.sin(a) * w, z = Math.sin(a) * r + Math.cos(a) * w;
					BlockPos p = this.off(x, 0, z);
					level.setBlock(p, (r > WALL_R - 1 && r < WALL_R + 1) ? Blocks.STONE_BRICKS.defaultBlockState()
							: Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
				}
			}
		}

		// the wall: packed snow with a spruce rail, gates on the diagonals, three goblin-made gaps
		BlockState wall = Blocks.SNOW_BLOCK.defaultBlockState(), cap = Blocks.SPRUCE_FENCE.defaultBlockState();
		for (BlockPos c : this.ringCells()) {
			if (this.near(c, GATE_ANGLES, 2.6)) continue;
			boolean gap = this.near(c, GAP_ANGLES, 1.6);
			if (gap) {
				level.setBlock(c, Blocks.GRAVEL.defaultBlockState(), 2);
				level.setBlock(c.above(), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(c.above(2), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(c.above(3), Blocks.AIR.defaultBlockState(), 2);
				continue;
			}
			level.setBlock(c.above(), wall, 2);
			level.setBlock(c.above(2), wall, 2);
			level.setBlock(c.above(3), cap, 3);
		}
		// gate posts with lanterns, and rubble round each gap
		for (double g : GATE_ANGLES) {
			for (double side : new double[] {-3.2, 3.2}) {
				double a = Math.toRadians(g);
				double x = Math.cos(a) * WALL_R - Math.sin(a) * side, z = Math.sin(a) * WALL_R + Math.cos(a) * side;
				BlockPos p = this.off(x, 1, z);
				for (int y = 0; y < 4; y++) level.setBlock(p.above(y), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 2);
				level.setBlock(p.above(4), Blocks.LANTERN.defaultBlockState(), 2);
			}
		}
		for (List<BlockPos> gap : this.gaps()) {
			for (BlockPos c : gap) {
				if (random.nextInt(4) == 0) {
					BlockPos g = c.below().relative(Direction.Plane.HORIZONTAL.getRandomDirection(random), 2);
					if (level.getBlockState(g.above()).isAir()) level.setBlock(g.above(), Blocks.SNOW.defaultBlockState(), 2);
				}
			}
		}

		// eight lamp posts, their candles snuffed out
		Block candle = Blocks.DYED_CANDLE.red();
		for (BlockPos top : this.lamps()) {
			for (int y = 1; y <= 3; y++) level.setBlock(top.below(4 - y), Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
			level.setBlock(top, candle.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, false), 2);
		}

		// the alarm bell by the Mayor's hall
		level.setBlock(this.bell().below(), Blocks.STONE_BRICKS.defaultBlockState(), 2);
		level.setBlock(this.bell(), Blocks.BELL.defaultBlockState().setValue(BellBlock.FACING, Direction.EAST)
				.setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR), 3);

		// Tinker's yard: a workbench, crates of toy parts
		BlockPos ws = this.center.offset(0, 1, 15);
		level.setBlock(ws.offset(-3, 0, -5), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		level.setBlock(ws.offset(3, 0, -5), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(ws.offset(3, 1, -5), Landmarks.present(random), 2);
	}

	/** Lit lamps (all four candles burning). */
	public int litLamps(ServerLevel level) {
		int n = 0;
		for (BlockPos p : this.lamps()) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof CandleBlock && s.getValue(CandleBlock.LIT)) n++;
		}
		return n;
	}

	/** Gaps filled in with something solid (every missing block of the gap). */
	public int repairedGaps(ServerLevel level) {
		int n = 0;
		for (List<BlockPos> gap : this.gaps()) {
			boolean ok = true;
			for (BlockPos p : gap) {
				if (!level.getBlockState(p).isCollisionShapeFullBlock(level, p) && !level.getBlockState(p).is(net.minecraft.tags.BlockTags.FENCES)) {
					ok = false;
					break;
				}
			}
			if (ok) n++;
		}
		return n;
	}
}
