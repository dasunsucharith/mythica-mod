package com.mythica.northpole.worldgen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.SlabType;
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

	// ================================================================== the Finale: inside

	/** Cell angles (from the gate) round the Hall of Cages. */
	private static final double[] CAGES = {50, 100, 150, 210, 260, 310};
	/** Bells, lamp posts and Krampus's perch round the roof arena (angles from the gate). */
	private static final double[] BELLS = {90, 210, 330};
	private static final double[] LAMPS = {30, 150, 270};
	private static final double PERCH = 180;
	public static final int ARENA_R = 13;
	public static final int TUNNEL_ANGLE = 32;
	public static final int CHAMBER_Y = 21;

	private BlockPos rel(double deg, double r, int y) {
		double a = Math.toRadians(this.gateAngle + deg);
		return this.center.offset((int) Math.round(Math.cos(a) * r), y, (int) Math.round(Math.sin(a) * r));
	}

	private Vec3 out(double deg) {
		double a = Math.toRadians(this.gateAngle + deg);
		return new Vec3(Math.cos(a), 0, Math.sin(a));
	}

	/** The soft snow by the wall where Chico digs (outside), and where the tunnel comes up (inside). */
	public Vec3 tunnelOutside() {
		return Vec3.atBottomCenterOf(this.rel(TUNNEL_ANGLE, WALL_R + 5, 1));
	}

	public Vec3 tunnelInside() {
		return Vec3.atBottomCenterOf(this.rel(TUNNEL_ANGLE, WALL_R - 6, 1));
	}

	/** The two goblin barracks in the courtyard (the middle of each floor). */
	public List<BlockPos> barracks() {
		return List.of(this.rel(70, 18, 1), this.rel(-70, 18, 1));
	}

	/** The keep's front door (an ice plug until the Frost Key melts it) and the spot just outside. */
	public List<BlockPos> keepDoor() {
		List<BlockPos> list = new ArrayList<>();
		Vec3 o = this.out(0), sd = new Vec3(-o.z, 0, o.x);
		for (double r = KEEP_R - 2.5; r <= KEEP_R + 0.5; r += 0.5) {
			for (double w = -1; w <= 1; w += 0.5) {
				Vec3 p = Vec3.atBottomCenterOf(this.center).add(o.scale(r)).add(sd.scale(w));
				for (int y = 1; y <= 4; y++) {
					BlockPos b = BlockPos.containing(p.x, this.center.getY() + y, p.z);
					if (!list.contains(b)) list.add(b);
				}
			}
		}
		return list;
	}

	public Vec3 doorFront() {
		return Vec3.atBottomCenterOf(this.rel(0, KEEP_R + 3, 1));
	}

	public Vec3 hallMiddle() {
		return Vec3.atBottomCenterOf(this.rel(0, 4.5, 1));
	}

	public int cageCount() {
		return CAGES.length;
	}

	/** Where the elf in cell {@code i} stands. */
	public Vec3 cell(int i) {
		return Vec3.atBottomCenterOf(this.rel(CAGES[i], 6, 1));
	}

	/** The lever that opens cell {@code i} (on a post in front of it). */
	public BlockPos cageLever(int i) {
		return this.rel(CAGES[i], 3.6, 2);
	}

	public List<BlockPos> cageBars(int i) {
		BlockPos c = BlockPos.containing(this.cell(i));
		List<BlockPos> list = new ArrayList<>();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) continue;
				for (int y = 0; y < 3; y++) list.add(c.offset(dx, y, dz));
			}
		}
		return list;
	}

	/** The cage's door: the bars on the side facing the middle of the hall (opened when it's freed). */
	public List<BlockPos> cageDoor(int i) {
		Vec3 cell = this.cell(i), toMid = Vec3.atBottomCenterOf(this.center).subtract(cell).normalize();
		List<BlockPos> list = new ArrayList<>();
		for (BlockPos b : this.cageBars(i)) {
			Vec3 d = Vec3.atBottomCenterOf(b).subtract(cell).multiply(1, 0, 1);
			if (d.normalize().dot(toMid) > 0.35) list.add(b);
		}
		return list;
	}

	/** Lanterns Wick hangs round the Hall of Cages, and on the hoard floor. */
	public List<BlockPos> hallLamps() {
		List<BlockPos> list = new ArrayList<>();
		for (int k = 0; k < 6; k++) list.add(this.rel(25 + k * 60, 7, 3));
		return list;
	}

	public List<BlockPos> hoardLamps() {
		List<BlockPos> list = new ArrayList<>();
		for (int k = 0; k < 5; k++) list.add(this.rel(36 + k * 72, 6.5, 13));
		return list;
	}

	/** The hoard floor and Krampus's own chamber, standing heights. */
	public int hoardY() {
		return this.center.getY() + 11;
	}

	public int roofY() {
		return this.center.getY() + KEEP_H + 1;
	}

	public Vec3 roofMiddle() {
		return Vec3.atBottomCenterOf(this.center).add(0, KEEP_H + 1, 0);
	}

	/** The three great bells on the roof (the bell blocks). */
	public List<BlockPos> bells() {
		List<BlockPos> list = new ArrayList<>();
		for (double a : BELLS) list.add(this.rel(a, 10, KEEP_H + 3));
		return list;
	}

	/** Candles on top of the roof's lamp posts. */
	public List<BlockPos> roofLamps() {
		List<BlockPos> list = new ArrayList<>();
		for (double a : LAMPS) list.add(this.rel(a, 11, KEEP_H + 3));
		return list;
	}

	/** The ice pillar Krampus leaps onto to empty his sack (standing on its top). */
	public Vec3 perch() {
		return Vec3.atBottomCenterOf(this.rel(PERCH, ARENA_R - 1, KEEP_H + 7));
	}

	/** Santa's cell, in Krampus's chamber across from the throne (where Santa sits). */
	public Vec3 santaCell() {
		return Vec3.atBottomCenterOf(this.rel(PERCH + 180, 5.5, CHAMBER_Y));
	}

	/** Its bars (3 high round a 3x3 floor, the side facing the stair is the door). */
	public List<BlockPos> santaBars() {
		BlockPos c = BlockPos.containing(this.santaCell());
		List<BlockPos> list = new ArrayList<>();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) continue;
				for (int y = 0; y < 3; y++) list.add(c.offset(dx, y, dz));
			}
		}
		return list;
	}

	public List<BlockPos> santaDoor() {
		Vec3 cell = this.santaCell(), toMid = Vec3.atBottomCenterOf(this.center).subtract(cell).multiply(1, 0, 1).normalize();
		List<BlockPos> list = new ArrayList<>();
		for (BlockPos b : this.santaBars()) {
			Vec3 d = Vec3.atBottomCenterOf(b).subtract(cell).multiply(1, 0, 1);
			if (d.normalize().dot(toMid) > 0.35) list.add(b);
		}
		return list;
	}

	/** The gate's iron bars (Santa melts them on the way out). */
	public List<BlockPos> gateBars() {
		Vec3 out = this.polar(this.gateAngle, 1, 0).subtract(Vec3.atBottomCenterOf(this.center));
		List<BlockPos> list = new ArrayList<>();
		for (double w = -3.5; w <= 3.5; w += 0.5) {
			Vec3 p = Vec3.atBottomCenterOf(this.center).add(out.scale(WALL_R)).add(this.side().scale(w));
			for (int y = 1; y <= 10; y++) {
				BlockPos b = new BlockPos(Mth.floor(p.x), this.center.getY() + y, Mth.floor(p.z));
				if (!list.contains(b)) list.add(b);
			}
		}
		return list;
	}

	/** Just inside the gate. */
	public Vec3 gateInside() {
		return this.polar(this.gateAngle, WALL_R - 5, 1);
	}

	/** Where Krampus waits on the roof. */
	public Vec3 krampusSpot() {
		return Vec3.atBottomCenterOf(this.rel(PERCH, 7, KEEP_H + 1));
	}

	/** Places on the roof edge where his goblins and imps climb up. */
	public List<Vec3> roofEdges() {
		List<Vec3> list = new ArrayList<>();
		for (int k = 0; k < 6; k++) list.add(Vec3.atBottomCenterOf(this.rel(k * 60 + 15, ARENA_R - 1.5, KEEP_H + 1)));
		return list;
	}

	public boolean inKeep(Vec3 p) {
		return p.subtract(Vec3.atBottomCenterOf(this.center)).horizontalDistance() < KEEP_R - 1.4
				&& p.y > this.center.getY() && p.y < this.center.getY() + KEEP_H + 0.5;
	}

	public boolean inCourtyard(Vec3 p) {
		double d = p.subtract(Vec3.atBottomCenterOf(this.center)).horizontalDistance();
		return d < WALL_R - 1 && d > KEEP_R + 0.5 && p.y > this.center.getY() && p.y < this.center.getY() + WALL_H;
	}

	/**
	 * Builds the inside for the Finale, into the shell Chapter 4 left: a snowy courtyard (the
	 * ice was too slippery to fight on) with two goblin barracks; the keep's door plugged with
	 * ice; a dark Hall of Cages; a slab stair spiralling up round a pillar in the middle; the
	 * hoard floor; Krampus's chamber; and, where the spire was, the bell-tower roof arena.
	 * Safe to run again (it rebuilds the same things in the same places).
	 */
	/** Santa's cell across from the throne: iron bars in a frame of blue ice, frost on the floor. */
	public void buildSantaCell(ServerLevel level) {
		BlockState blue = Blocks.BLUE_ICE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		BlockPos sc = BlockPos.containing(this.santaCell());
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				level.setBlock(sc.offset(dx, -1, dz), blue, 2);
				level.setBlock(sc.offset(dx, 3, dz), blue, 2);
			}
		}
		for (BlockPos b : this.santaBars()) {
			boolean corner = b.getX() != sc.getX() && b.getZ() != sc.getZ();
			level.setBlock(b, corner ? blue : Blocks.IRON_BARS.defaultBlockState(), 3);
		}
		level.setBlock(sc, air, 2);
		level.setBlock(sc.above(), air, 2);
		level.setBlock(sc.above(2), air, 2);
		// lit, so you can see him from across the chamber: a sea lantern in the ceiling and
		// soul lanterns on the corners
		level.setBlock(sc.above(3), Blocks.SEA_LANTERN.defaultBlockState(), 2);
		for (int dx : new int[] {-1, 1}) {
			for (int dz : new int[] {-1, 1}) level.setBlock(sc.offset(dx, 4, dz), Blocks.SOUL_LANTERN.defaultBlockState(), 2);
		}
	}

	public void buildInterior(ServerLevel level, RandomSource random) {
		Site s = new Site(level, this.center, random, Rotation.NONE);
		BlockState air = Blocks.AIR.defaultBlockState(), snow = Blocks.SNOW_BLOCK.defaultBlockState();
		BlockState packed = Blocks.PACKED_ICE.defaultBlockState(), blue = Blocks.BLUE_ICE.defaultBlockState();
		BlockState tiles = Blocks.DEEPSLATE_TILES.defaultBlockState(), bricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		BlockState glass = Blocks.STAINED_GLASS.red().defaultBlockState();

		// courtyard: snow, with a dark stone path from the gate to the keep
		for (int x = -WALL_R; x <= WALL_R; x++) {
			for (int z = -WALL_R; z <= WALL_R; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d >= WALL_R - 1 || d < KEEP_R + 0.5) continue;
				s.set(x, 0, z, snow);
			}
		}
		for (double r = KEEP_R; r <= WALL_R; r += 0.5) {
			for (double w = -1.5; w <= 1.5; w += 0.5) {
				Vec3 p = Vec3.atBottomCenterOf(this.center).add(this.out(0).scale(r)).add(new Vec3(-this.out(0).z, 0, this.out(0).x).scale(w));
				level.setBlock(BlockPos.containing(p.x, this.center.getY(), p.z), Math.abs(w) > 1 ? bricks : tiles, 2);
			}
		}

		// the soft drift Chico finds, outside the wall by the tunnel spot
		for (int k = -1; k <= 1; k++) {
			BlockPos m = this.rel(TUNNEL_ANGLE + k * 2.5, WALL_R + 2, 1);
			level.setBlock(m, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 4 + (k == 0 ? 2 : 0)), 2);
		}

		for (BlockPos b : this.barracks()) this.barrack(level, b, random);

		// the keep: dark inside (no glow behind the windows), a tiled floor
		for (int x = -KEEP_R; x <= KEEP_R; x++) {
			for (int z = -KEEP_R; z <= KEEP_R; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d >= KEEP_R + 0.5) continue;
				for (int y = 1; y <= KEEP_H; y++) {
					if (s.get(x, y, z).is(Blocks.SHROOMLIGHT)) s.set(x, y, z, glass);
				}
				if (d < KEEP_R - 1.5) {
					s.set(x, 0, z, ((x + z) & 1) == 0 ? tiles : bricks);
					for (int y = 1; y < KEEP_H; y++) {
						if (y % 10 == 0) s.set(x, y, z, d < 3 ? air : y == 10 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : tiles);
						else s.set(x, y, z, air);
					}
				}
			}
		}
		// the front door, plugged with ice
		for (BlockPos b : this.keepDoor()) level.setBlock(b, blue, 2);

		// cages
		for (int i = 0; i < CAGES.length; i++) {
			for (BlockPos b : this.cageBars(i)) level.setBlock(b, Blocks.IRON_BARS.defaultBlockState(), 3);
			BlockPos c = BlockPos.containing(this.cell(i));
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) level.setBlock(c.offset(dx, 3, dz), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState(), 2);
			}
			level.setBlock(c.below(), Blocks.HAY_BLOCK.defaultBlockState(), 2);
			BlockPos lever = this.cageLever(i);
			level.setBlock(lever.below(), bricks, 2);
			level.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
					.setValue(LeverBlock.FACING, Direction.getApproximateNearest(this.out(CAGES[i]).x, 0, this.out(CAGES[i]).z)), 2);
		}

		// the spiral stair: a pillar up the middle, a slab every 30 degrees, half a block higher each
		for (int y = 1; y <= KEEP_H; y++) s.set(0, y, 0, bricks);
		for (int n = 0; n < 60; n++) {
			int y = 1 + n / 2;
			BlockState slab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, n % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP);
			double a0 = Mth.wrapDegrees(this.gateAngle + 180 + n * 30);
			for (int x = -3; x <= 3; x++) {
				for (int z = -3; z <= 3; z++) {
					double d = Math.sqrt(x * x + z * z);
					if (d < 0.9 || d > 2.9) continue;
					double a = Math.toDegrees(Math.atan2(z, x));
					double rel = Mth.wrapDegrees(a - a0);
					if (rel >= 0 && rel < 30) s.set(x, y, z, slab);
				}
			}
		}

		// the hoard: stolen presents, gold, chests
		int hy = 11;
		for (int k = 0; k < 26; k++) {
			double a = random.nextDouble() * 360, r = 3.8 + random.nextDouble() * 3.2;
			int x = (int) Math.round(Math.cos(Math.toRadians(a)) * r), z = (int) Math.round(Math.sin(Math.toRadians(a)) * r);
			if (Math.sqrt(x * x + z * z) >= KEEP_R - 1.6) continue;
			s.set(x, hy, z, random.nextInt(5) == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : Landmarks.present(random));
			if (random.nextInt(3) == 0) s.set(x, hy + 1, z, Landmarks.present(random));
		}
		for (double a : new double[] {120, 240}) {
			BlockPos c = this.rel(a, 6, hy);
			level.setBlock(c, air, 2);
			Direction face = Direction.getApproximateNearest(-this.out(a).x, 0, -this.out(a).z);
			RandomSource r = random;
			level.setBlock(c, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, face), 2);
			net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(level, r, c,
					net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, com.mythica.Mythica.id("chests/krampus_hoard")));
		}

		// Krampus's chamber: a throne of dark stone facing the stair, red carpet, unlit candles
		int cy = 21;
		BlockPos throne = this.rel(PERCH, 6, cy);
		Direction toMiddle = Direction.getApproximateNearest(-this.out(PERCH).x, 0, -this.out(PERCH).z);
		level.setBlock(throne, Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState()
				.setValue(net.minecraft.world.level.block.StairBlock.FACING, toMiddle.getOpposite()), 2);
		level.setBlock(throne.relative(toMiddle.getOpposite()), bricks, 2);
		level.setBlock(throne.relative(toMiddle.getOpposite()).above(), bricks, 2);
		level.setBlock(throne.relative(toMiddle.getOpposite()).above(2), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
		for (int k = 1; k <= 3; k++) level.setBlock(throne.relative(toMiddle, k), Blocks.CARPET.red().defaultBlockState(), 2);
		for (double a : new double[] {PERCH - 30, PERCH + 30}) {
			level.setBlock(this.rel(a, 6, cy), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3), 2);
		}
		this.buildSantaCell(level);

		// the roof: the spire is gone; a tiled arena sticking out past the walls, a parapet,
		// three great bells on ice pillars, three lamp posts, and Krampus's perch
		int ry = KEEP_H;
		for (int x = -ARENA_R - 1; x <= ARENA_R + 1; x++) {
			for (int z = -ARENA_R - 1; z <= ARENA_R + 1; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d >= ARENA_R + 0.5) continue;
				for (int y = ry + 1; y <= ry + SPIRE_H + 4; y++) s.set(x, y, z, air);
				if (d < 3) {
					s.set(x, ry, z, air);
					continue;
				}
				s.set(x, ry, z, d >= ARENA_R - 0.5 ? blue : ((x + z) & 1) == 0 ? tiles : bricks);
				if (d > KEEP_R + 0.5) {
					// corbels under the overhang
					for (int y = ry - 1; y >= ry - (int) Math.round(d - KEEP_R); y--) s.set(x, y, z, packed);
				}
				if (d >= ARENA_R - 0.5) {
					s.set(x, ry + 1, z, packed);
					double ang = Math.toDegrees(Math.atan2(z, x));
					if (((int) Math.floor((ang + 360) / 8)) % 2 == 0) s.set(x, ry + 2, z, packed);
				}
			}
		}
		// a railing round the stair hole, open where the stair comes up
		double exit = Mth.wrapDegrees(this.gateAngle + 180 + 59 * 30 + 15);
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d < 2.9 || d > 3.6) continue;
				double a = Math.toDegrees(Math.atan2(z, x));
				if (Math.abs(Mth.wrapDegrees(a - exit)) < 40) continue;
				s.set(x, ry + 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
			}
		}
		for (BlockPos b : this.bells()) {
			level.setBlock(b.below(2), blue, 2);
			level.setBlock(b.below(), blue, 2);
			level.setBlock(b, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR)
					.setValue(BellBlock.FACING, Direction.getApproximateNearest(b.getX() - this.center.getX(), 0, b.getZ() - this.center.getZ()).getClockWise()), 3);
		}
		for (BlockPos b : this.roofLamps()) {
			level.setBlock(b.below(2), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
			level.setBlock(b.below(), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
			level.setBlock(b, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, false), 3);
		}
		BlockPos perch = BlockPos.containing(this.perch()).below();
		for (int y = ry + 1; y <= perch.getY(); y++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos b = new BlockPos(perch.getX() + dx, y, perch.getZ() + dz);
					level.setBlock(b, y == perch.getY() ? blue : packed, 2);
				}
			}
		}
	}

	/** Chico's tunnel: a 2-high passage under the wall, sloping down and up again at the ends. */
	public void digTunnel(ServerLevel level) {
		BlockState air = Blocks.AIR.defaultBlockState(), snow = Blocks.SNOW_BLOCK.defaultBlockState();
		Vec3 o = this.out(TUNNEL_ANGLE), sd = new Vec3(-o.z, 0, o.x);
		Vec3 c = Vec3.atBottomCenterOf(this.center);
		int y0 = this.center.getY();
		for (double r = WALL_R - 6; r <= WALL_R + 5; r += 0.5) {
			// down one block under the wall, level with the plain at each end
			int floor = r < WALL_R - 4 || r > WALL_R + 3 ? 1 : 0;
			for (double w = -0.5; w <= 0.5; w += 0.5) {
				Vec3 p = c.add(o.scale(r)).add(sd.scale(w));
				int x = Mth.floor(p.x), z = Mth.floor(p.z);
				level.setBlock(new BlockPos(x, y0 + floor - 1, z), snow, 2);
				for (int y = floor; y <= floor + 1; y++) level.setBlock(new BlockPos(x, y0 + y, z), air, 2);
				if (floor == 0) level.setBlock(new BlockPos(x, y0 + 2, z), Blocks.PACKED_ICE.defaultBlockState(), 2);
			}
		}
	}

	/** A goblin barracks: a squat ice hut with a snow roof, its door facing the keep. */
	private void barrack(ServerLevel level, BlockPos c, RandomSource random) {
		BlockState wall = Blocks.PACKED_ICE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		Direction door = Direction.getApproximateNearest(this.center.getX() - c.getX(), 0, this.center.getZ() - c.getZ());
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
				level.setBlock(c.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
				for (int y = 0; y <= 2; y++) level.setBlock(c.offset(x, y, z), edge ? wall : air, 2);
				level.setBlock(c.offset(x, 3, z), Blocks.SNOW_BLOCK.defaultBlockState(), 2);
			}
		}
		for (int w = -1; w <= 1; w++) {
			for (int y = 0; y <= 1; y++) {
				BlockPos p = door.getAxis() == Direction.Axis.X ? c.offset(door.getStepX() * 3, y, w) : c.offset(w, y, door.getStepZ() * 3);
				level.setBlock(p, air, 2);
			}
		}
		Direction back = door.getOpposite();
		level.setBlock(c.relative(back, 2).relative(back.getClockWise(), 2), Blocks.HAY_BLOCK.defaultBlockState(), 2);
		level.setBlock(c.relative(back, 2).relative(back.getCounterClockWise(), 2), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(c.relative(back, 2), Blocks.CAMPFIRE.defaultBlockState(), 2);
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
