package com.mythica.story;

import com.mythica.block.ModBlocks;
import com.mythica.block.PresentBlock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.Vec3;

/**
 * Chapter 1's Frozen Cave, generated into the hillside. Everything is worked out from where
 * the mouth is, which way the cave runs ({@link #dir}) and how deep the chambers sit, so the
 * same cave can be rebuilt exactly (a chapter restart) and the story can ask "is the hero in
 * the bell room?".
 *
 * <pre>
 *   mouth ── sloping tunnel (down 1 block per 2) ── HALL (goblin waves)
 *            ── barricade ── BELLS (three bells, ice door) ── VAULT (the thief, the fragment)
 *   plus a hidden side tunnel from the VAULT back round to the HALL, sealed until the
 *   ice door opens, so the thief has somewhere to run.
 * </pre>
 *
 * Local coordinates: {@code a} runs into the cave along {@link #dir}, {@code b} across it
 * (to the right), {@code y} is the real height.
 */
final class IceCave {
	/** A box of cave, inclusive, in local coordinates. */
	record Room(int a0, int a1, int b0, int b1, int y0, int y1) {
		boolean contains(int a, int b, int y) {
			return a >= this.a0 && a <= this.a1 && b >= this.b0 && b <= this.b1 && y >= this.y0 && y <= this.y1;
		}
	}

	static final String[] BELL_COLORS = {"RED", "GREEN", "GOLD"};

	final BlockPos mouth;
	final Direction dir;
	final Direction side;
	final int floorY;
	/** Length of the sloping tunnel. */
	final int tunnel;

	final Room hall, bells, vault;
	/** Bell positions, by colour (see {@link #BELL_COLORS}). */
	final BlockPos[] bellPos = new BlockPos[3];

	private final Map<BlockPos, BlockState> interior = new LinkedHashMap<>();
	private final List<BlockPos> barricade = new ArrayList<>();
	private final List<BlockPos> door = new ArrayList<>();

	IceCave(BlockPos mouth, Direction dir, int floorY) {
		this.mouth = mouth.immutable();
		this.dir = dir;
		this.side = dir.getClockWise();
		this.floorY = floorY;
		this.tunnel = 2 * (mouth.getY() - floorY);
		int t = this.tunnel, f = floorY;
		this.hall = new Room(t + 2, t + 16, -6, 6, f, f + 6);
		this.bells = new Room(t + 22, t + 32, -5, 5, f, f + 5);
		this.vault = new Room(t + 37, t + 45, -5, 5, f, f + 5);
		this.plan();
	}

	/** Where the chambers go for a mouth at {@code mouth}: about 10 blocks under the lowest ground above them. */
	static int pickFloor(ServerLevel level, BlockPos mouth, Direction dir) {
		Direction side = dir.getClockWise();
		int min = mouth.getY();
		for (int a = 10; a <= 100; a += 6) {
			for (int b = -10; b <= 10; b += 5) {
				int x = mouth.getX() + dir.getStepX() * a + side.getStepX() * b;
				int z = mouth.getZ() + dir.getStepZ() * a + side.getStepZ() * b;
				min = Math.min(min, Prologue.surface(level, x, z).getY());
			}
		}
		int floor = Math.min(min - 10, mouth.getY() - 6);
		floor = Math.max(floor, mouth.getY() - 20);
		floor = Math.max(floor, level.getMinY() + 8);
		return Math.min(floor, mouth.getY() - 4);   // always at least a short slope down
	}

	// ================================================================== geometry

	BlockPos at(int a, int b, int y) {
		return new BlockPos(this.mouth.getX() + this.dir.getStepX() * a + this.side.getStepX() * b, y,
				this.mouth.getZ() + this.dir.getStepZ() * a + this.side.getStepZ() * b);
	}

	int localA(BlockPos p) {
		return (p.getX() - this.mouth.getX()) * this.dir.getStepX() + (p.getZ() - this.mouth.getZ()) * this.dir.getStepZ();
	}

	int localB(BlockPos p) {
		return (p.getX() - this.mouth.getX()) * this.side.getStepX() + (p.getZ() - this.mouth.getZ()) * this.side.getStepZ();
	}

	boolean in(Room room, BlockPos p) {
		return room.contains(this.localA(p), this.localB(p), p.getY());
	}

	/** Inside the cave's open space (tunnel, rooms, side tunnel). */
	boolean inside(BlockPos p) {
		return this.interior.containsKey(p) || this.interior.containsKey(p.above());
	}

	Vec3 center(Room r) {
		BlockPos p = this.at((r.a0 + r.a1) / 2, (r.b0 + r.b1) / 2, r.y0);
		return Vec3.atBottomCenterOf(p);
	}

	/** A spot in local coordinates, standing on the floor. */
	Vec3 spot(int a, int b) {
		return Vec3.atBottomCenterOf(this.at(a, b, this.floorY));
	}

	/** Where to stand outside, in front of the mouth. */
	Vec3 approach() {
		return Vec3.atBottomCenterOf(this.at(-4, 0, this.mouth.getY()));
	}

	/** Yaw for looking into the cave. */
	float inwardYaw() {
		return this.dir.toYRot();
	}

	int bellIndex(BlockPos pos) {
		for (int i = 0; i < 3; i++) {
			if (this.bellPos[i].equals(pos)) return i;
		}
		return -1;
	}

	// ================================================================== the plan

	private void put(int a, int b, int y, BlockState state) {
		this.interior.put(this.at(a, b, y), state);
	}

	private boolean open(int a, int b, int y) {
		BlockState s = this.interior.get(this.at(a, b, y));
		return s != null && s.isAir();
	}

	private void box(Room r) {
		for (int a = r.a0; a <= r.a1; a++) {
			for (int b = r.b0; b <= r.b1; b++) {
				for (int y = r.y0; y <= r.y1; y++) this.put(a, b, y, AIR);
			}
		}
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** Steady per-cave noise in [0, 1) for a spot (so a rebuild makes the very same cave). */
	private double noise(int a, int b, int salt) {
		long h = this.mouth.asLong() * 31 + a * 73856093L ^ b * 19349663L ^ salt * 83492791L;
		h ^= h >>> 33;
		h *= 0xff51afd7ed558ccdL;
		h ^= h >>> 33;
		h *= 0xc4ceb9fe1a85ec53L;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	/**
	 * A rough cavern inside {@code r}: an oval floor plan with ragged edges and a lumpy domed
	 * roof (lower at the walls). The middle strip (|b| <= 1) is always open, so the way
	 * through never closes; {@code keep} columns are always open and at least 3 tall.
	 */
	private void cavern(Room r, int salt, int[][] keep) {
		double ca = (r.a0 + r.a1) / 2.0, cb = (r.b0 + r.b1) / 2.0;
		double ra = (r.a1 - r.a0) / 2.0 + 0.9, rb = (r.b1 - r.b0) / 2.0 + 0.9;
		int height = r.y1 - r.y0 + 1;
		for (int a = r.a0; a <= r.a1; a++) {
			for (int b = r.b0; b <= r.b1; b++) {
				double e = Math.pow((a - ca) / ra, 2) + Math.pow((b - cb) / rb, 2);
				boolean kept = Math.abs(b - cb) <= 1;
				for (int[] k : keep) kept |= k[0] == a && k[1] == b;
				if (!kept && e > 0.82 + this.noise(a, b, salt) * 0.3) continue;
				int top = r.y0 + (int) Math.round((height - 1) * Math.sqrt(Math.max(0, 1 - e * 0.75)) - this.noise(a, b, salt + 1) * 1.4);
				top = Math.max(top, r.y0 + 2);
				for (int y = r.y0; y <= top; y++) this.put(a, b, y, AIR);
			}
		}
	}

	private void plan() {
		int t = this.tunnel, f = this.floorY, my = this.mouth.getY();
		BlockState halfSnow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 5);

		// The tunnel: sloping down half a block per step (snow layers make the half steps),
		// wandering a little from side to side. The first stretch is a wide, tall, dark mouth.
		for (int a = 0; a < t; a++) {
			double env = Math.min(1.0, Math.min(a / 4.0, (t - a) / 4.0));
			int c = (int) Math.round(1.3 * Math.sin(a * 0.35) * env);
			boolean mouthPart = a < 5;
			int b0 = mouthPart ? -2 : c - 1, b1 = mouthPart ? 2 : c + 1;
			for (int b = b0; b <= b1; b++) {
				int extra = mouthPart ? (Math.abs(b) == 2 ? 0 : 1) : (b == c && this.noise(a, b, 3) < 0.35 ? 1 : 0);
				if (a % 2 == 0) {
					int y = my - a / 2;
					for (int k = 0; k < 4 + extra; k++) this.put(a, b, y + k, AIR);
				} else {
					int y = my - (a + 1) / 2;
					this.put(a, b, y, halfSnow);
					for (int k = 1; k < 4 + extra; k++) this.put(a, b, y + k, AIR);
				}
			}
		}
		this.box(new Room(t, t + 1, -1, 1, f, f + 3));

		// The goblin hall: a big rough cavern with four rock-and-ice pillars.
		this.cavern(this.hall, 10, new int[][] {{t + 9, 5}, {t + 9, 6}, {t + 10, 5}, {t + 10, 6}, {t + 15, 3}, {t + 15, -3},
				{t + 12, -5}, {t + 12, -4}});
		for (int[] p : new int[][] {{t + 6, -3}, {t + 6, 3}, {t + 12, -3}, {t + 12, 3}, {t + 7, 3}, {t + 12, -2}}) {
			for (int y = f; y <= this.hall.y1; y++) this.interior.remove(this.at(p[0], p[1], y));
		}

		// Hall to bell room, blocked by the goblins' ice barricade.
		this.box(new Room(t + 17, t + 21, -1, 1, f, f + 3));
		for (int a = t + 17; a <= t + 21; a++) {
			if (a != t + 19 && this.noise(a, 0, 4) < 0.5) this.put(a, 0, f + 4, AIR);   // a ragged roof
		}
		for (int b = -1; b <= 1; b++) {
			for (int y = f; y <= f + 3; y++) {
				this.put(t + 19, b, y, Blocks.PACKED_ICE.defaultBlockState());
				this.barricade.add(this.at(t + 19, b, y));
			}
		}

		// The bell room (bells and the way to them always open), then the ice door into the vault.
		int[][] bellKeep = new int[3 * 4][];
		int[][] bellSpots = {{t + 24, -1}, {t + 27, 1}, {t + 30, -1}};
		for (int i = 0; i < 3; i++) {
			int a = bellSpots[i][0], side = bellSpots[i][1];
			bellKeep[i * 4] = new int[] {a, side * 4};
			bellKeep[i * 4 + 1] = new int[] {a, side * 3};
			bellKeep[i * 4 + 2] = new int[] {a, side * 2};
			bellKeep[i * 4 + 3] = new int[] {a - 1, side * 3};
		}
		this.cavern(this.bells, 20, bellKeep);
		this.box(new Room(t + 33, t + 36, -1, 1, f, f + 3));
		for (int b = -1; b <= 1; b++) {
			for (int y = f; y <= f + 3; y++) {
				this.put(t + 33, b, y, Blocks.BLUE_ICE.defaultBlockState());
				this.door.add(this.at(t + 33, b, y));
			}
		}
		this.cavern(this.vault, 30, new int[][] {{t + 40, 4}, {t + 40, 5}, {t + 41, 4}, {t + 41, 5}, {t + 44, -3}, {t + 43, -3},
				{t + 44, 3}, {t + 43, 3}});

		// The thief's side tunnel: vault -> round the right-hand side -> back into the hall,
		// sealed with cracked ice at the hall end until the ice door opens.
		this.box(new Room(t + 40, t + 41, 6, 9, f, f + 2));
		this.box(new Room(t + 9, t + 41, 8, 9, f, f + 2));
		this.box(new Room(t + 9, t + 10, 7, 9, f, f + 2));
		for (int a = t + 9; a <= t + 10; a++) {
			for (int y = f; y <= f + 2; y++) {
				this.put(a, 7, y, Blocks.PACKED_ICE.defaultBlockState());
				this.door.add(this.at(a, 7, y));
			}
		}

		// Bells hang from coloured brackets on the bell-room walls.
		this.bellPos[0] = this.at(t + 24, -4, f + 1);
		this.bellPos[1] = this.at(t + 27, 4, f + 1);
		this.bellPos[2] = this.at(t + 30, -4, f + 1);
	}

	// ================================================================== building

	/** Sets a block unless a gravestone is there (a dead player's things are never buried by the cave). */
	private static void set(ServerLevel level, BlockPos p, BlockState state, int flags) {
		if (level.getBlockState(p).is(ModBlocks.GRAVESTONE)) return;
		level.setBlock(p, state, flags);
	}

	private static BlockState pick(RandomSource r, Block... blocks) {
		return blocks[r.nextInt(blocks.length)].defaultBlockState();
	}

	/** Builds (or rebuilds) the whole cave: hill, mouth, tunnels, rooms, bells, loot. */
	void build(ServerLevel level) {
		RandomSource r = RandomSource.create(this.mouth.asLong());
		int my = this.mouth.getY(), f = this.floorY, t = this.tunnel;
		int flags = Block.UPDATE_CLIENTS;
		StoryWorld.remember(level, "ice_cave", this.at(-14, -18, f - 3), this.at(t + 52, 18, my + 14));
		for (int a = -12; a <= t + 50; a += 16) {
			for (int b = -16; b <= 16; b += 16) {
				BlockPos p = this.at(a, b, my);
				level.getChunk(p.getX() >> 4, p.getZ() >> 4);
			}
		}

		// A craggy, snow-capped hill of rock over the mouth.
		for (int a = -1; a <= 17; a++) {
			for (int b = -10; b <= 10; b++) {
				double d = Math.sqrt(Math.pow((a - 7) / 1.25, 2) + b * b);
				int height = (int) Math.round(10 - d * 1.05 + (this.noise(a, b, 50) - 0.5) * 2.5);
				if (height <= 0) continue;
				BlockPos top = this.at(a, b, my + height - 1);
				int ground = Prologue.surface(level, top.getX(), top.getZ()).getY();
				for (int y = ground; y <= top.getY(); y++) {
					BlockPos p = new BlockPos(top.getX(), y, top.getZ());
					BlockState s = level.getBlockState(p);
					if (!s.isAir() && !s.canBeReplaced() && !s.is(net.minecraft.tags.BlockTags.LEAVES)) continue;
					boolean cap = y >= top.getY() - 1;
					set(level, p, cap && r.nextInt(4) > 0 ? Blocks.SNOW_BLOCK.defaultBlockState()
							: pick(r, Blocks.STONE, Blocks.STONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.MOSSY_COBBLESTONE), flags);
				}
				BlockPos cap = new BlockPos(top.getX(), Math.max(ground, top.getY() + 1), top.getZ());
				if (level.getBlockState(cap).isAir()) {
					set(level, cap, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + r.nextInt(3)), flags);
				}
			}
		}

		// Clear the way in, with firm ground to stand on.
		Set<BlockPos> clear = new HashSet<>();
		for (int a = -6; a <= -1; a++) {
			for (int b = -3; b <= 3; b++) {
				for (int y = my; y <= my + 5; y++) {
					BlockPos p = this.at(a, b, y);
					clear.add(p);
					BlockState s = level.getBlockState(p);
					if (s.canBeReplaced() || natural(s) || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS)) {
						set(level, p, AIR, flags);
					}
				}
				BlockPos under = this.at(a, b, my - 1);
				if (level.getBlockState(under).canBeReplaced()) set(level, under, Blocks.SNOW_BLOCK.defaultBlockState(), flags);
			}
		}

		// The shell around every open space, rock and old ice, so nothing (water, lava, gravel) gets in.
		Set<BlockPos> shell = new HashSet<>();
		for (BlockPos p : this.interior.keySet()) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						BlockPos n = p.offset(dx, dy, dz);
						if (!this.interior.containsKey(n) && !clear.contains(n)) shell.add(n);
					}
				}
			}
		}
		for (BlockPos p : shell) {
			boolean floor = this.interior.containsKey(p.above());
			BlockState s;
			if (floor) {
				s = this.localA(p) < t
						? pick(r, Blocks.SNOW_BLOCK, Blocks.STONE, Blocks.COBBLESTONE, Blocks.SNOW_BLOCK)
						: pick(r, Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.STONE, Blocks.COBBLESTONE, Blocks.PACKED_ICE, Blocks.GRAVEL, Blocks.ANDESITE);
			} else {
				int roll = r.nextInt(20);
				s = (roll < 5 ? Blocks.STONE : roll < 8 ? Blocks.COBBLESTONE : roll < 10 ? Blocks.ANDESITE : roll < 12 ? Blocks.TUFF
						: roll < 13 ? Blocks.MOSSY_COBBLESTONE : roll < 18 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState();
			}
			set(level, p, s, flags);
		}
		for (Map.Entry<BlockPos, BlockState> e : this.interior.entrySet()) {
			set(level, e.getKey(), e.getValue(), flags);
		}

		this.decorate(level, r);
		this.dressEntrance(level, r);

		// The bells, each under a coloured bracket sticking out of the wall.
		Block[] colour = {Blocks.CONCRETE.pick(DyeColor.RED), Blocks.CONCRETE.pick(DyeColor.LIME), Blocks.GOLD_BLOCK};
		for (int i = 0; i < 3; i++) {
			BlockPos bell = this.bellPos[i];
			int ba = this.localA(bell), bb = this.localB(bell);
			int wall = bb < 0 ? bb - 1 : bb + 1;
			set(level, this.at(ba, bb, f + 2), colour[i].defaultBlockState(), flags);
			for (int y = f; y <= f + 2; y++) set(level, this.at(ba, wall, y), colour[i].defaultBlockState(), flags);
			set(level, this.at(ba, bb, f), AIR, flags);
			set(level, bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
					.setValue(BellBlock.FACING, this.dir), Block.UPDATE_ALL);
			// A faint glow beside each bell so its colour can be made out in the dark.
			BlockPos lichen = this.at(ba + 1, wall, f + 1);
			if (this.inside(this.at(ba + 1, bb, f + 1))) {
				set(level, lichen, pick(r, Blocks.STONE, Blocks.PACKED_ICE), flags);
				BlockPos face = this.at(ba + 1, bb, f + 1);
				Direction towardWall = bb < 0 ? this.side.getOpposite() : this.side;
				if (level.getBlockState(face).isAir()) {
					set(level, face, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(towardWall), true), flags);
				}
			}
		}

		// The vault: the goblins' hoard.
		BlockPos chest = this.at(t + 44, -3, f);
		set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, this.dir.getOpposite()), Block.UPDATE_ALL);
		if (level.getBlockEntity(chest) instanceof Container box) {
			ItemStack[] hoard = {new ItemStack(Items.COOKIE, 12), new ItemStack(Items.IRON_INGOT, 6), new ItemStack(Items.GOLD_INGOT, 4),
					new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.SNOWBALL, 16), new ItemStack(Items.EMERALD, 5),
					new ItemStack(Items.GOLDEN_CARROT, 6), new ItemStack(ModBlocks.PRESENT, 2)};
			for (int i = 0; i < hoard.length; i++) box.setItem(i * 3 + r.nextInt(3), hoard[i]);
		}
		for (int[] o : new int[][] {{t + 44, 3}, {t + 43, 3}, {t + 44, 2}}) {
			if (this.open(o[0], o[1], f)) set(level, this.at(o[0], o[1], f), Blocks.RAW_GOLD_BLOCK.defaultBlockState(), flags);
		}
		if (this.open(t + 44, 3, f + 1)) set(level, this.at(t + 44, 3, f + 1), Blocks.GOLD_BLOCK.defaultBlockState(), flags);
		for (int[] o : new int[][] {{t + 43, -4}, {t + 42, 4}, {t + 38, -3}, {t + 38, 3}, {t + 45, -1}}) {
			if (this.open(o[0], o[1], f)) {
				set(level, this.at(o[0], o[1], f), ModBlocks.PRESENT.defaultBlockState().setValue(PresentBlock.COLOR, r.nextInt(4)), flags);
			}
		}

		// The goblins' warning sign.
		BlockPos signPos = this.at(-4, 2, my);
		set(level, signPos, Blocks.SPRUCE_SIGN.defaultBlockState()
				.setValue(StandingSignBlock.ROTATION, RotationSegment.convertToSegment(this.dir.getOpposite())), Block.UPDATE_ALL);
		if (level.getBlockEntity(signPos) instanceof SignBlockEntity sign) {
			List<Component> lines = List.of(
					Component.literal("KEEP OUT!!").withStyle(ChatFormatting.BOLD),
					Component.literal("goblins only"),
					Component.literal("NO big-folk"),
					Component.literal("(this means YOU)"));
			sign.setText(new SignText(lines, lines, DyeColor.RED, true), SignTextSlot.FRONT);
		}
	}

	/**
	 * Inside: stalactites and stalagmites, rubble, cobwebs, bones, a few patches of glow lichen
	 * and the goblins' soul campfire. Kept dark on purpose: a couple of soul lanterns, no more.
	 */
	private void decorate(ServerLevel level, RandomSource r) {
		int t = this.tunnel, f = this.floorY, flags = Block.UPDATE_CLIENTS;
		BlockState stalactite = Blocks.POINTED_DRIPSTONE.defaultBlockState()
				.setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN).setValue(BlockStateProperties.SPELEOTHEM_THICKNESS, SpeleothemThickness.TIP);
		BlockState stalactiteBase = stalactite.setValue(BlockStateProperties.SPELEOTHEM_THICKNESS, SpeleothemThickness.FRUSTUM);
		BlockState stalagmite = stalactite.setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.UP);
		Room[] rooms = {this.hall, this.bells, this.vault};
		List<BlockPos> wallSpots = new ArrayList<>();

		for (Map.Entry<BlockPos, BlockState> e : this.interior.entrySet()) {
			BlockPos p = e.getKey();
			if (!e.getValue().isAir()) continue;
			int a = this.localA(p), b = this.localB(p);
			boolean room = false;
			for (Room rm : rooms) room |= this.in(rm, p);
			boolean ceiling = !this.interior.containsKey(p.above());
			boolean floor = !this.interior.containsKey(p.below());
			boolean byWall = false;
			for (Direction d : Direction.Plane.HORIZONTAL) byWall |= !this.interior.containsKey(p.relative(d));
			boolean path = Math.abs(b) <= 1 || this.near(p, this.bellPos, 2);

			if (ceiling && room && p.getY() >= f + 4 && r.nextInt(7) == 0) {
				// Stalactites, sometimes two long.
				if (r.nextInt(3) == 0 && this.open(a, b, p.getY() - 1) && p.getY() - 1 >= f + 3) {
					set(level, p, stalactiteBase, flags);
					set(level, p.below(), stalactite, flags);
				} else {
					set(level, p, stalactite, flags);
				}
			} else if (ceiling && byWall && p.getY() >= f + 2 && r.nextInt(14) == 0) {
				set(level, p, Blocks.COBWEB.defaultBlockState(), flags);
			} else if (floor && room && byWall && !path && r.nextInt(6) == 0) {
				// Rubble and stalagmites along the walls.
				int roll = r.nextInt(5);
				set(level, p, roll == 0 ? stalagmite : roll == 1 ? Blocks.PACKED_ICE.defaultBlockState()
						: roll == 2 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : roll == 3 ? Blocks.COBBLESTONE.defaultBlockState()
						: Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3), flags);
			} else if (floor && !path && r.nextInt(5) == 0) {
				set(level, p, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + r.nextInt(2)), flags);
			}
			if (byWall && !floor && !ceiling && p.getY() <= f + 3) wallSpots.add(p);
		}

		// Glow lichen: a dim smear here and there (about one in 40 wall spots), never bright.
		for (BlockPos p : wallSpots) {
			if (r.nextInt(40) != 0 || !level.getBlockState(p).isAir()) continue;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				if (!this.interior.containsKey(p.relative(d))) {
					set(level, p, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(d), true), flags);
					break;
				}
			}
		}

		// The goblins' camp in the hall: a soul campfire, bones and a skull or two.
		BlockPos fire = this.at(t + 10, -2, f);
		set(level, fire, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL);
		for (int[] o : new int[][] {{t + 4, 5}, {t + 15, -5}, {t + 5, -5}, {t + 14, 5}}) {
			if (this.open(o[0], o[1], f)) set(level, this.at(o[0], o[1], f), Blocks.BONE_BLOCK.defaultBlockState(), flags);
		}
		for (int[] o : new int[][] {{t + 11, -3}, {t + 3, 4}, {t + 38, 4}}) {
			if (this.open(o[0], o[1], f)) {
				set(level, this.at(o[0], o[1], f), Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, r.nextInt(16)), flags);
			}
		}
		// Only two lanterns in the whole cave: one over the bells, one in the vault.
		BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
		set(level, this.at(t + 27, 0, this.topOf(t + 27, 0)), lantern, flags);
		set(level, this.at(t + 41, 0, this.topOf(t + 41, 0)), lantern, flags);
	}

	private boolean near(BlockPos p, BlockPos[] spots, int dist) {
		for (BlockPos s : spots) {
			if (s != null && s.distManhattan(p) <= dist + 1) return true;
		}
		return false;
	}

	/** Outside: rock fangs round the black mouth, goblin skull totems, scattered bones, a dead fire. */
	private void dressEntrance(ServerLevel level, RandomSource r) {
		int my = this.mouth.getY(), flags = Block.UPDATE_CLIENTS;
		BlockState fang = Blocks.POINTED_DRIPSTONE.defaultBlockState()
				.setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN).setValue(BlockStateProperties.SPELEOTHEM_THICKNESS, SpeleothemThickness.TIP);
		// Fangs hanging in the mouth (the top row of the opening), and a jagged lip of ice.
		for (int b = -2; b <= 2; b++) {
			int topY = my;
			while (this.interior.containsKey(this.at(0, b, topY + 1))) topY++;
			BlockPos p = this.at(0, b, topY);
			if (topY > my + 2 && (b != 0 || r.nextBoolean())) {
				set(level, p, b % 2 == 0 ? fang : Blocks.PACKED_ICE.defaultBlockState(), flags);
			}
			BlockPos lip = this.at(-1, b, topY + 1);
			if (level.getBlockState(lip).isAir()) set(level, lip, pick(r, Blocks.STONE, Blocks.PACKED_ICE, Blocks.COBBLESTONE), flags);
		}
		// Cobwebs in the corners of the mouth.
		for (int b : new int[] {-2, 2}) {
			BlockPos web = this.at(2, b, my + 3);
			if (this.inside(web) && level.getBlockState(web).isAir()) set(level, web, Blocks.COBWEB.defaultBlockState(), flags);
		}
		// Goblin totems either side of the way in: fence posts topped with skulls.
		for (int b : new int[] {-3, 3}) {
			BlockPos base = this.at(-2, b, my);
			set(level, base, Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
			set(level, base.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
			set(level, base.above(2), Blocks.SKELETON_SKULL.defaultBlockState()
					.setValue(SkullBlock.ROTATION, RotationSegment.convertToSegment(this.dir.getOpposite())), flags);
		}
		// Bones in the snow, and the goblins' cold campfire.
		for (int[] o : new int[][] {{-5, -1}, {-3, 1}, {-6, 2}}) {
			BlockPos p = this.at(o[0], o[1], my);
			if (level.getBlockState(p).isAir()) {
				set(level, p, r.nextBoolean() ? Blocks.BONE_BLOCK.defaultBlockState()
						: Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2), flags);
			}
		}
		BlockPos cold = this.at(-5, -2, my);
		set(level, cold, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
	}

	/** The highest open block of the column (for hanging lanterns from the roof). */
	private int topOf(int a, int b) {
		int y = this.floorY;
		while (this.interior.containsKey(this.at(a, b, y + 1))) y++;
		return y;
	}

	/** Breaks the goblins' barricade between the hall and the bell room. */
	void breakBarricade(ServerLevel level) {
		for (BlockPos p : this.barricade) {
			if (!level.getBlockState(p).isAir()) level.destroyBlock(p, false);
		}
	}

	boolean barricadeUp(ServerLevel level) {
		return !level.getBlockState(this.barricade.get(4)).isAir();
	}

	/** Melts the ice door and the seal on the side tunnel. */
	void openDoor(ServerLevel level) {
		for (BlockPos p : this.door) {
			if (level.getBlockState(p).isAir()) continue;
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.1);
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.02);
			level.setBlock(p, AIR, Block.UPDATE_ALL);
		}
	}

	/** Snow and ice come down and fill the tunnel's first stretch (the way out is gone). */
	void collapseMouth(ServerLevel level) {
		RandomSource r = level.getRandom();
		for (Map.Entry<BlockPos, BlockState> e : this.interior.entrySet()) {
			int a = this.localA(e.getKey());
			if (a < 0 || a > 9) continue;
			BlockState now = level.getBlockState(e.getKey());
			if (!now.isAir() && !now.is(Blocks.SNOW) && !now.is(Blocks.COBWEB) && !now.is(Blocks.POINTED_DRIPSTONE)) continue;
			int roll = r.nextInt(10);
			level.setBlock(e.getKey(), (roll < 6 ? Blocks.SNOW_BLOCK : roll < 8 ? Blocks.POWDER_SNOW : Blocks.PACKED_ICE).defaultBlockState(), Block.UPDATE_ALL);
		}
		// A heap of snow spilling out of the mouth.
		for (int a = -2; a <= -1; a++) {
			for (int b = -1; b <= 1; b++) {
				BlockPos p = this.at(a, b, this.mouth.getY());
				if (level.getBlockState(p).isAir()) {
					level.setBlock(p, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, a == -1 ? 6 : 3), Block.UPDATE_ALL);
				}
			}
		}
	}

	/** Ground we're happy to dig through (never anything the player built). */
	private static boolean natural(BlockState s) {
		return s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.tags.BlockTags.SAND) || s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
				|| s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.GRAVEL) || s.is(Blocks.POWDER_SNOW) || s.is(net.minecraft.tags.BlockTags.ICE)
				|| s.is(Blocks.SNOW);
	}
}
