package com.mythica.story;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mythica.block.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Chapter 2's Frozen Peak: a snowy mountain the story raises out of the ground, with a ledge
 * path spiralling up its side (snow layers make it a smooth ramp), three goblin lookouts
 * along the way, and a flat summit arena with the Yeti's den at the back, where the goblins
 * keep her cub in a cage.
 *
 * <p>Everything is worked out from the centre ({@link #base}) and the angle the path starts at
 * ({@link #startAngle}), so the same peak can be rebuilt exactly on a chapter restart.
 */
final class YetiPeak {
	static final int R = 30;           // cone radius at the foot
	static final int PLAT = 11;        // summit plateau radius
	static final int TOP = 26;         // summit height above the foot
	static final double TURNS = 1.1;   // how far the path winds round
	static final double[] LOOKOUTS = {0.3, 0.55, 0.8};

	final BlockPos base;
	final double startAngle;
	final List<BlockPos> cage = new ArrayList<>();
	private final Map<Long, Double> path = new HashMap<>();

	YetiPeak(BlockPos base, double startAngle) {
		this.base = base.immutable();
		this.startAngle = startAngle;
		this.planPath();
	}

	// ================================================================== geometry

	double pathAngle(double s) {
		return this.startAngle + s * TURNS * Math.PI * 2;
	}

	double pathHeight(double s) {
		return s * TOP;
	}

	double pathRadius(double s) {
		return R - (this.pathHeight(s) / TOP) * (R - PLAT) - 1.5;
	}

	/** A point on the path's centre line, standing height. */
	Vec3 pathPoint(double s, double outward) {
		double a = this.pathAngle(s), r = this.pathRadius(s) + outward;
		return new Vec3(this.base.getX() + 0.5 + Math.cos(a) * r, this.base.getY() + this.pathHeight(s) + 1.2,
				this.base.getZ() + 0.5 + Math.sin(a) * r);
	}

	/** The foot of the path, just outside the mountain. */
	Vec3 start() {
		double a = this.startAngle;
		return new Vec3(this.base.getX() + 0.5 + Math.cos(a) * (R + 3), this.base.getY() + 0.1, this.base.getZ() + 0.5 + Math.sin(a) * (R + 3));
	}

	/** Facing up the path from its foot. */
	float startYaw() {
		Vec3 from = this.start(), to = this.pathPoint(0.04, 0);
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90f;
	}

	/** Where the path reaches the summit. */
	Vec3 arrival() {
		double a = this.pathAngle(1.0);
		return new Vec3(this.base.getX() + 0.5 + Math.cos(a) * (PLAT - 2), this.top() + 0.1, this.base.getZ() + 0.5 + Math.sin(a) * (PLAT - 2));
	}

	int top() {
		return this.base.getY() + TOP + 1;
	}

	Vec3 summit() {
		return new Vec3(this.base.getX() + 0.5, this.top(), this.base.getZ() + 0.5);
	}

	/** The den sits on the far side of the summit from where the path arrives. */
	double denAngle() {
		return this.pathAngle(1.0) + Math.PI;
	}

	BlockPos denCenter() {
		double a = this.denAngle();
		return new BlockPos(Mth.floor(this.base.getX() + 0.5 + Math.cos(a) * 6), this.top(), Mth.floor(this.base.getZ() + 0.5 + Math.sin(a) * 6));
	}

	/** Just outside the den's entrance, towards the middle: where the Yeti comes out. */
	Vec3 denFront() {
		double a = this.denAngle();
		return new Vec3(this.base.getX() + 0.5 + Math.cos(a) * 1.5, this.top(), this.base.getZ() + 0.5 + Math.sin(a) * 1.5);
	}

	Vec3 lookout(int i) {
		return this.pathPoint(LOOKOUTS[i], 4.5);
	}

	boolean onSummit(Vec3 p) {
		double dx = p.x - this.base.getX() - 0.5, dz = p.z - this.base.getZ() - 0.5;
		return dx * dx + dz * dz <= (PLAT + 1) * (PLAT + 1) && p.y >= this.top() - 1.5;
	}

	boolean nearPeak(Vec3 p, double extra) {
		double dx = p.x - this.base.getX() - 0.5, dz = p.z - this.base.getZ() - 0.5;
		return dx * dx + dz * dz <= (R + extra) * (R + extra);
	}

	/** Away from the mountain's middle, flat: the way a gust shoves you. */
	Vec3 outward(Vec3 p) {
		Vec3 v = new Vec3(p.x - this.base.getX() - 0.5, 0, p.z - this.base.getZ() - 0.5);
		return v.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : v.normalize();
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xffffffffL);
	}

	/** Marks every column the path's ledge covers, with the path height there (lowest wins). */
	private void planPath() {
		for (int k = 0; k <= 1400; k++) {
			double s = k / 1400.0;
			double a = this.pathAngle(s), h = this.pathHeight(s);
			for (double w = -2.0; w <= 2.0; w += 0.5) {
				double r = this.pathRadius(s) + w;
				int x = Mth.floor(this.base.getX() + 0.5 + Math.cos(a) * r);
				int z = Mth.floor(this.base.getZ() + 0.5 + Math.sin(a) * r);
				this.path.merge(key(x, z), h, Math::min);
			}
		}
	}

	private double noise(int x, int z, int salt) {
		long h = x * 3129871L ^ z * 116129781L ^ salt * 0x9E3779B97F4A7C15L;
		h = h * h * 42317861L + h * 11L;
		return ((h >> 16) & 0xffff) / 65535.0;
	}

	private double coneHeight(int x, int z) {
		double dx = x - this.base.getX(), dz = z - this.base.getZ();
		double r = Math.sqrt(dx * dx + dz * dz);
		if (r <= PLAT) return TOP;
		if (r >= R + 2) return -99;
		double h = TOP * (R + 1 - r) / (R + 1 - PLAT);
		return h + (this.noise(x, z, 7) - 0.5) * 2.4;
	}

	// ================================================================== building

	private static void set(ServerLevel level, BlockPos p, BlockState state) {
		if (level.getBlockState(p).is(ModBlocks.GRAVESTONE)) return;
		level.setBlock(p, state, Block.UPDATE_CLIENTS);
	}

	void build(ServerLevel level) {
		RandomSource r = RandomSource.create(this.base.asLong());
		int y0 = this.base.getY();
		StoryWorld.remember(level, "yeti_peak", this.base.offset(-R - 8, -4, -R - 8), this.base.offset(R + 8, TOP + 16, R + 8));
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

		// The mountain: stone under a skin of snow and packed ice, with the ledge path cut in.
		for (int x = this.base.getX() - R - 3; x <= this.base.getX() + R + 3; x++) {
			for (int z = this.base.getZ() - R - 3; z <= this.base.getZ() + R + 3; z++) {
				double cone = this.coneHeight(x, z);
				Double pathH = this.path.get(key(x, z));
				int ground = Prologue.surface(level, x, z).getY();
				if (cone < 0 && pathH == null) continue;
				int h = (int) Math.floor(cone);
				int floorH = pathH != null ? (int) Math.floor(pathH) : h;
				int topY = y0 + (pathH != null ? floorH : h);
				int fillFrom = Math.min(ground, y0) - 3;
				for (int y = fillFrom; y <= topY; y++) {
					p.set(x, y, z);
					boolean surface = y >= topY - 1;
					BlockState s;
					if (pathH != null && y == topY) s = Blocks.SNOW_BLOCK.defaultBlockState();
					else if (surface) s = r.nextInt(5) == 0 ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState();
					else s = r.nextInt(9) == 0 ? Blocks.PACKED_ICE.defaultBlockState()
							: r.nextInt(4) == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
					set(level, p, s);
				}
				// clear above (trees, old snow, the inside wall of a higher loop's ledge)
				int clearTo = pathH != null ? topY + 6 : y0 + TOP + 14;
				for (int y = topY + 1; y <= clearTo; y++) {
					p.set(x, y, z);
					if (pathH == null && this.path.containsKey(key(x, z))) break;
					if (!level.getBlockState(p).isAir()) set(level, p, Blocks.AIR.defaultBlockState());
				}
				// a smooth ramp: snow layers make up the fraction of a block
				if (pathH != null) {
					int layers = (int) Math.round((pathH - floorH) * 8);
					if (layers > 0) set(level, p.set(x, topY + 1, z), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.min(7, layers)));
				} else if (r.nextInt(3) == 0) {
					set(level, p.set(x, topY + 1, z), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + r.nextInt(2)));
				}
			}
		}

		// A broken rail along the outer edge, lanterns now and then, and ice rocks to hide behind.
		for (int k = 0; k <= 140; k++) {
			double s = k / 140.0;
			if (s > 0.97) break;
			Vec3 edge = this.pathPoint(s, 2.6);
			BlockPos e = BlockPos.containing(edge.x, this.base.getY() + Math.floor(this.pathHeight(s)) + 1, edge.z);
			if (k % 9 == 4) {
				for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) set(level, e.offset(dx, dy, 0), Blocks.PACKED_ICE.defaultBlockState());
			} else if (r.nextInt(10) < 6) {
				set(level, e, Blocks.SPRUCE_FENCE.defaultBlockState());
				if (k % 6 == 0) set(level, e.above(), Blocks.LANTERN.defaultBlockState());
			}
		}

		// Goblin lookouts: little snow forts sticking out of the ledge.
		for (int i = 0; i < LOOKOUTS.length; i++) {
			double s = LOOKOUTS[i];
			int fy = this.base.getY() + (int) Math.floor(this.pathHeight(s));
			for (double w = 2.5; w <= 7.0; w += 0.5) {
				for (double t = -0.012; t <= 0.012; t += 0.003) {
					Vec3 q = this.pathPoint(s + t, w);
					BlockPos c = BlockPos.containing(q.x, fy, q.z);
					for (int y = fy - 6; y <= fy; y++) set(level, c.atY(y), y == fy ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState());
					for (int y = fy + 1; y <= fy + 4; y++) set(level, c.atY(y), Blocks.AIR.defaultBlockState());
					boolean wall = w >= 6.5 || Math.abs(t) >= 0.011;
					if (wall && r.nextInt(5) > 0) set(level, c.atY(fy + 1), Blocks.SNOW_BLOCK.defaultBlockState());
				}
			}
			Vec3 flag = this.pathPoint(s, 6.0);
			BlockPos f = BlockPos.containing(flag.x, fy + 1, flag.z);
			for (int y = 0; y < 3; y++) set(level, f.above(y), Blocks.SPRUCE_FENCE.defaultBlockState());
			set(level, f.above(3), Blocks.WOOL.red().defaultBlockState());
			Vec3 fire = this.pathPoint(s, 4.5);
			set(level, BlockPos.containing(fire.x, fy + 1, fire.z), Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		}

		// The summit: a flat snowfield with ice rocks round the rim.
		int ty = this.top() - 1;
		for (int k = 0; k < 9; k++) {
			double a = this.startAngle + k * Math.PI * 2 / 9 + 0.3;
			BlockPos rock = BlockPos.containing(this.base.getX() + 0.5 + Math.cos(a) * (PLAT - 1.5), ty + 1, this.base.getZ() + 0.5 + Math.sin(a) * (PLAT - 1.5));
			if (rock.distSqr(BlockPos.containing(this.arrival())) < 16) continue;
			if (rock.distSqr(this.denCenter()) < 30) continue;
			int hgt = 1 + r.nextInt(3);
			for (int dy = 0; dy < hgt; dy++) {
				set(level, rock.above(dy), Blocks.PACKED_ICE.defaultBlockState());
				if (dy == 0) set(level, rock.offset(1, 0, 0), Blocks.BLUE_ICE.defaultBlockState());
			}
		}

		// The den: a dome of packed ice, open toward the middle, with the cub's cage inside.
		BlockPos d = this.denCenter();
		double a = this.denAngle();
		Vec3 in = new Vec3(-Math.cos(a), 0, -Math.sin(a));
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				for (int dy = 0; dy <= 5; dy++) {
					double dist = Math.sqrt(dx * dx + dz * dz + (dy * 1.1) * (dy * 1.1));
					BlockPos q = d.offset(dx, dy, dz);
					double towardMiddle = dx * in.x + dz * in.z;
					boolean door = towardMiddle > 2.5 && Math.abs(dx * in.z - dz * in.x) < 1.6 && dy <= 2;
					if (dist <= 4.6 && dist > 3.6 && !door) set(level, q, dy == 5 || r.nextInt(6) == 0 ? Blocks.BLUE_ICE.defaultBlockState()
							: Blocks.PACKED_ICE.defaultBlockState());
					else if (dist <= 3.6 || door) set(level, q, Blocks.AIR.defaultBlockState());
				}
			}
		}
		for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
			if (dx * dx + dz * dz <= 16) set(level, d.offset(dx, -1, dz), Blocks.PACKED_ICE.defaultBlockState());
		}
		set(level, d.above(3), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// cage at the back of the den
		BlockPos cageAt = this.cubSpot();
		this.cage.clear();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) continue;
				for (int dy = 0; dy <= 1; dy++) this.cage.add(cageAt.offset(dx, dy, dz));
			}
		}
		this.cage.add(cageAt.above(2));
		for (BlockPos q : this.cage) set(level, q, Blocks.IRON_BARS.defaultBlockState());
		for (int dy = 0; dy <= 1; dy++) set(level, cageAt.above(dy), Blocks.AIR.defaultBlockState());
		// the goblins' stash: a campfire and a sign of their mischief
		BlockPos fire = BlockPos.containing(d.getX() + 0.5 + in.x * 1.5 + in.z * 2, d.getY(), d.getZ() + 0.5 + in.z * 1.5 - in.x * 2);
		set(level, fire, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		set(level, fire.relative(Direction.Plane.HORIZONTAL.getRandomDirection(r)), Blocks.BARREL.defaultBlockState());
	}

	/** Where the cub sits in its cage, at the back of the den. */
	BlockPos cubSpot() {
		BlockPos d = this.denCenter();
		double a = this.denAngle();
		return BlockPos.containing(d.getX() + 0.5 + Math.cos(a) * 2, d.getY(), d.getZ() + 0.5 + Math.sin(a) * 2);
	}

	void openCage(ServerLevel level) {
		for (BlockPos q : this.cage) {
			if (level.getBlockState(q).is(Blocks.IRON_BARS)) level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}
}
