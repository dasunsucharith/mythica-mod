package com.mythica.northpole.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Krampus's Ice Fortress, built by the story on the frozen sea (Chapter 4 crash-lands at its
 * gate; the finale goes inside). Seen from outside: a frozen plain, a ring of ice walls with
 * crenellations and blue-ice bands, six towers with spiked caps, a barred gate facing the way
 * the sleigh comes in, and a tall keep in the middle whose windows glow red.
 *
 * <p>Everything is worked out from the centre and the gate's direction, so the story only
 * saves those two.
 */
public final class IceFortress {
	public static final int RADIUS = 48;
	public static final int WALL_R = 28;
	public static final int WALL_H = 14;
	public static final int KEEP_R = 9;
	public static final int KEEP_H = 30;
	public static final int SPIRE_H = 20;
	public static final int HEIGHT = KEEP_H + SPIRE_H + 4;

	public final BlockPos center;
	/** Angle (degrees, 0 = +X, 90 = +Z) from the centre out through the gate. */
	public final double gateAngle;

	public IceFortress(BlockPos center, double gateAngle) {
		this.center = center.immutable();
		this.gateAngle = gateAngle;
	}

	private Vec3 polar(double deg, double r, double y) {
		double a = Math.toRadians(deg);
		return Vec3.atBottomCenterOf(this.center).add(Math.cos(a) * r, y, Math.sin(a) * r);
	}

	/** On the plain just outside the gate. */
	public Vec3 gate() {
		return this.polar(this.gateAngle, WALL_R + 6, 1);
	}

	/** Where a crashing sleigh ends up: on the ice before the gate, a little to one side. */
	public Vec3 crashSpot() {
		return this.polar(this.gateAngle + 8, WALL_R + 14, 1);
	}

	/** The top of the keep's spire (where Krampus stands to throw). */
	public Vec3 spire() {
		return Vec3.atBottomCenterOf(this.center).add(0, KEEP_H + 2, 0);
	}

	public void build(ServerLevel level, RandomSource random) {
		Site s = new Site(level, this.center, random, Rotation.NONE);
		BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState(), packed = Blocks.PACKED_ICE.defaultBlockState();
		BlockState blue = Blocks.BLUE_ICE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		s.prepareDisc(RADIUS, HEIGHT, snow, packed);

		// frozen courtyard and a road of ice up to the gate
		for (int x = -WALL_R; x <= WALL_R; x++) {
			for (int z = -WALL_R; z <= WALL_R; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d < WALL_R) s.set(x, 0, z, ((x + z) & 3) == 0 ? blue : packed);
			}
		}
		for (double r = WALL_R - 2; r <= RADIUS; r += 0.5) {
			for (double w = -2.5; w <= 2.5; w += 0.5) {
				Vec3 p = this.polar(this.gateAngle, r, 0).add(this.side().scale(w));
				s.set(Mth.floor(p.x) - this.center.getX(), 0, Mth.floor(p.z) - this.center.getZ(), Math.abs(w) > 2 ? blue : packed);
			}
		}

		// the wall ring
		for (int x = -WALL_R - 2; x <= WALL_R + 2; x++) {
			for (int z = -WALL_R - 2; z <= WALL_R + 2; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d < WALL_R - 1 || d >= WALL_R + 1) continue;
				for (int y = 1; y <= WALL_H; y++) s.set(x, y, z, y % 5 == 0 ? blue : packed);
				double ang = Math.toDegrees(Math.atan2(z, x));
				if (d >= WALL_R && ((int) Math.floor((ang + 360) / 3.5)) % 2 == 0) s.set(x, WALL_H + 1, z, packed);
			}
		}

		// towers: two by the gate, four more round the ring
		double[] towers = {this.gateAngle - 14, this.gateAngle + 14, this.gateAngle + 75, this.gateAngle + 145,
				this.gateAngle - 75, this.gateAngle - 145};
		for (double t : towers) {
			Vec3 c = this.polar(t, WALL_R, 0);
			this.tower(s, Mth.floor(c.x) - this.center.getX(), Mth.floor(c.z) - this.center.getZ(), 4, WALL_H + 8, random);
		}

		// the gate: a tall arch cut through the wall, barred with iron, soul lanterns either side
		Vec3 out = this.polar(this.gateAngle, 1, 0).subtract(Vec3.atBottomCenterOf(this.center));
		for (double r = WALL_R - 2; r <= WALL_R + 2; r += 0.5) {
			for (double w = -3.5; w <= 3.5; w += 0.5) {
				Vec3 p = Vec3.atBottomCenterOf(this.center).add(out.scale(r)).add(this.side().scale(w));
				int x = Mth.floor(p.x) - this.center.getX(), z = Mth.floor(p.z) - this.center.getZ();
				int top = 10 - (Math.abs(w) > 2.5 ? 1 : 0);
				for (int y = 1; y <= top; y++) s.set(x, y, z, air);
			}
		}
		for (double w = -3.5; w <= 3.5; w += 0.5) {
			Vec3 p = Vec3.atBottomCenterOf(this.center).add(out.scale(WALL_R)).add(this.side().scale(w));
			int x = Mth.floor(p.x) - this.center.getX(), z = Mth.floor(p.z) - this.center.getZ();
			for (int y = 1; y <= 10; y++) s.set(x, y, z, Blocks.IRON_BARS.defaultBlockState());
		}
		for (double w : new double[] {-5, 5}) {
			Vec3 p = Vec3.atBottomCenterOf(this.center).add(out.scale(WALL_R + 2)).add(this.side().scale(w));
			s.set(Mth.floor(p.x) - this.center.getX(), 6, Mth.floor(p.z) - this.center.getZ(), Blocks.SOUL_LANTERN.defaultBlockState());
		}

		// the keep: a hollow ice drum with glowing red windows, a spire, and spikes round its top
		for (int x = -KEEP_R; x <= KEEP_R; x++) {
			for (int z = -KEEP_R; z <= KEEP_R; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d >= KEEP_R + 0.5) continue;
				boolean shell = d >= KEEP_R - 1.5;
				for (int y = 1; y <= KEEP_H; y++) {
					if (!shell) {
						if (y % 10 == 0) s.set(x, y, z, packed);       // floors
						continue;
					}
					boolean outer = d >= KEEP_R - 0.5;
					double ang = Math.toDegrees(Math.atan2(z, x));
					boolean window = y % 10 >= 4 && y % 10 <= 6 && ((int) Math.floor((ang + 360) / 20)) % 3 == 0;
					if (window) s.set(x, y, z, outer ? Blocks.STAINED_GLASS.red().defaultBlockState() : Blocks.SHROOMLIGHT.defaultBlockState());
					else s.set(x, y, z, y % 6 == 0 ? blue : packed);
				}
				if (d >= KEEP_R - 0.5 && ((x + z) & 1) == 0) s.set(x, KEEP_H + 1, z, packed);
			}
		}
		for (int y = 0; y < SPIRE_H; y++) {
			double r = (KEEP_R - 2) * (1 - y / (double) SPIRE_H);
			for (int x = -KEEP_R; x <= KEEP_R; x++) {
				for (int z = -KEEP_R; z <= KEEP_R; z++) {
					double d = Math.sqrt(x * x + z * z);
					if (d <= r && d > r - 1.5) s.set(x, KEEP_H + 1 + y, z, y % 4 == 0 ? blue : packed);
				}
			}
		}
		s.set(0, KEEP_H + SPIRE_H + 1, 0, Blocks.SHROOMLIGHT.defaultBlockState());
		s.set(0, KEEP_H + SPIRE_H + 2, 0, Blocks.STAINED_GLASS.red().defaultBlockState());

		// ice spikes out on the plain
		for (int n = 0; n < 22; n++) {
			double a = random.nextDouble() * 360, r = WALL_R + 5 + random.nextDouble() * (RADIUS - WALL_R - 8);
			if (Math.abs(Mth.wrapDegrees(a - this.gateAngle)) < 18) continue;     // keep the approach clear
			Vec3 p = this.polar(a, r, 0);
			int x = Mth.floor(p.x) - this.center.getX(), z = Mth.floor(p.z) - this.center.getZ();
			int h = 3 + random.nextInt(6);
			for (int y = 1; y <= h; y++) {
				s.set(x, y, z, packed);
				if (y < h / 2) {
					s.set(x + 1, y, z, packed);
					s.set(x, y, z + 1, packed);
				}
			}
		}
	}

	private Vec3 side() {
		double a = Math.toRadians(this.gateAngle);
		return new Vec3(-Math.sin(a), 0, Math.cos(a));
	}

	private void tower(Site s, int cx, int cz, int r, int h, RandomSource random) {
		BlockState packed = Blocks.PACKED_ICE.defaultBlockState(), blue = Blocks.BLUE_ICE.defaultBlockState();
		for (int x = -r - 1; x <= r + 1; x++) {
			for (int z = -r - 1; z <= r + 1; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d >= r + 0.5) continue;
				for (int y = 1; y <= h; y++) {
					if (d < r - 1.5 && y < h) {
						s.set(cx + x, y, cz + z, Blocks.AIR.defaultBlockState());
						continue;
					}
					boolean slit = y % 6 == 3 && (x == 0 || z == 0) && d >= r - 0.5;
					s.set(cx + x, y, cz + z, slit ? Blocks.STAINED_GLASS.red().defaultBlockState() : y % 5 == 0 ? blue : packed);
				}
				if (d >= r - 0.5 && ((x + z) & 1) == 0) s.set(cx + x, h + 1, cz + z, packed);
			}
		}
		// spiked cap
		for (int y = 0; y < r + 3; y++) {
			double rr = r * (1 - y / (double) (r + 3));
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (Math.sqrt(x * x + z * z) <= rr) s.set(cx + x, h + 1 + y, cz + z, y == r + 2 ? blue : packed);
				}
			}
		}
	}
}
