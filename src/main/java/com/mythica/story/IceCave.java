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
import net.minecraft.world.level.block.LanternBlock;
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

	private void box(Room r) {
		for (int a = r.a0; a <= r.a1; a++) {
			for (int b = r.b0; b <= r.b1; b++) {
				for (int y = r.y0; y <= r.y1; y++) this.put(a, b, y, AIR);
			}
		}
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private void plan() {
		int t = this.tunnel, f = this.floorY, my = this.mouth.getY();
		BlockState halfSnow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 5);

		// The tunnel: three wide, sloping down half a block per step (snow layers make the half steps).
		for (int a = 0; a < t; a++) {
			for (int b = -1; b <= 1; b++) {
				if (a % 2 == 0) {
					int y = my - a / 2;
					for (int k = 0; k < 4; k++) this.put(a, b, y + k, AIR);
				} else {
					int y = my - (a + 1) / 2;
					this.put(a, b, y, halfSnow);
					for (int k = 1; k < 4; k++) this.put(a, b, y + k, AIR);
				}
			}
		}
		this.box(new Room(t, t + 1, -1, 1, f, f + 3));

		// The goblin hall, with four ice pillars and its corners knocked off.
		Room h = this.hall;
		for (int a = h.a0; a <= h.a1; a++) {
			for (int b = h.b0; b <= h.b1; b++) {
				boolean corner = (a == h.a0 || a == h.a1) && Math.abs(b) >= 5;
				boolean pillar = (a == t + 6 || a == t + 12) && Math.abs(b) == 3;
				if (corner || pillar) continue;
				int top = Math.abs(b) >= 5 ? h.y1 - 2 : Math.abs(b) >= 3 ? h.y1 - 1 : h.y1;   // a vaulted roof
				for (int y = h.y0; y <= top; y++) this.put(a, b, y, AIR);
			}
		}

		// Hall to bell room, blocked by the goblins' ice barricade.
		this.box(new Room(t + 17, t + 21, -1, 1, f, f + 3));
		for (int b = -1; b <= 1; b++) {
			for (int y = f; y <= f + 3; y++) {
				this.put(t + 19, b, y, Blocks.PACKED_ICE.defaultBlockState());
				this.barricade.add(this.at(t + 19, b, y));
			}
		}

		// The bell room, then the ice door into the vault.
		this.box(this.bells);
		this.box(new Room(t + 33, t + 36, -1, 1, f, f + 3));
		for (int b = -1; b <= 1; b++) {
			for (int y = f; y <= f + 3; y++) {
				this.put(t + 33, b, y, Blocks.BLUE_ICE.defaultBlockState());
				this.door.add(this.at(t + 33, b, y));
			}
		}
		this.box(this.vault);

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

	/** Builds (or rebuilds) the whole cave: hill, mouth, tunnels, rooms, bells, loot. */
	void build(ServerLevel level) {
		RandomSource r = RandomSource.create(this.mouth.asLong());
		int my = this.mouth.getY(), f = this.floorY, t = this.tunnel;
		for (int a = -12; a <= t + 50; a += 16) {
			for (int b = -16; b <= 16; b += 16) {
				BlockPos p = this.at(a, b, my);
				level.getChunk(p.getX() >> 4, p.getZ() >> 4);
			}
		}

		// A snowy hill over the mouth.
		for (int a = -1; a <= 14; a++) {
			for (int b = -8; b <= 8; b++) {
				double d = Math.sqrt(Math.pow((a - 6) / 1.4, 2) + b * b);
				int height = (int) Math.round(8 - d * 1.1);
				if (height <= 0) continue;
				BlockPos top = this.at(a, b, my + height - 1);
				int ground = Prologue.surface(level, top.getX(), top.getZ()).getY();
				for (int y = ground; y <= top.getY(); y++) {
					BlockPos p = new BlockPos(top.getX(), y, top.getZ());
					BlockState s = level.getBlockState(p);
					if (!s.isAir() && !s.canBeReplaced() && !s.is(net.minecraft.tags.BlockTags.LEAVES)) continue;
					int roll = r.nextInt(20);
					level.setBlock(p, (roll < 14 ? Blocks.SNOW_BLOCK : roll < 17 ? Blocks.PACKED_ICE : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
				}
				BlockPos cap = new BlockPos(top.getX(), Math.max(ground, top.getY() + 1), top.getZ());
				if (level.getBlockState(cap).isAir()) {
					level.setBlock(cap, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + r.nextInt(3)), Block.UPDATE_CLIENTS);
				}
			}
		}

		// Clear the way in, with firm ground to stand on.
		Set<BlockPos> open = new HashSet<>();
		for (int a = -5; a <= -1; a++) {
			for (int b = -2; b <= 2; b++) {
				for (int y = my; y <= my + 4; y++) {
					BlockPos p = this.at(a, b, y);
					open.add(p);
					BlockState s = level.getBlockState(p);
					if (s.canBeReplaced() || natural(s) || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS)) {
						level.setBlock(p, AIR, Block.UPDATE_CLIENTS);
					}
				}
				BlockPos under = this.at(a, b, my - 1);
				if (level.getBlockState(under).canBeReplaced()) level.setBlock(under, Blocks.SNOW_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}

		// The icy shell around every open space, so nothing (water, lava, gravel) gets in.
		Set<BlockPos> shell = new HashSet<>();
		for (BlockPos p : this.interior.keySet()) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						BlockPos n = p.offset(dx, dy, dz);
						if (!this.interior.containsKey(n) && !open.contains(n)) shell.add(n);
					}
				}
			}
		}
		for (BlockPos p : shell) {
			boolean floor = this.interior.containsKey(p.above());
			boolean ceiling = this.interior.containsKey(p.below());
			int a = this.localA(p);
			BlockState s;
			if (floor) {
				s = a < t || r.nextInt(5) > 0 ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
			} else if (ceiling && r.nextInt(a < t ? 8 : 11) == 0) {
				s = Blocks.SEA_LANTERN.defaultBlockState();
			} else {
				int roll = r.nextInt(20);
				s = (roll < 12 ? Blocks.PACKED_ICE : roll < 15 ? Blocks.BLUE_ICE : roll < 17 ? Blocks.SNOW_BLOCK : Blocks.STONE).defaultBlockState();
			}
			level.setBlock(p, s, Block.UPDATE_CLIENTS);
		}
		for (Map.Entry<BlockPos, BlockState> e : this.interior.entrySet()) {
			level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
		}

		// Jagged ice teeth over the mouth.
		for (int b = -1; b <= 1; b += 2) {
			BlockPos tooth = this.at(0, b, my + 3);
			level.setBlock(tooth, Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
		}

		// The goblins' warning sign.
		BlockPos signPos = this.at(-3, 2, my);
		level.setBlock(signPos, Blocks.SPRUCE_SIGN.defaultBlockState()
				.setValue(StandingSignBlock.ROTATION, RotationSegment.convertToSegment(this.dir.getOpposite())), Block.UPDATE_ALL);
		if (level.getBlockEntity(signPos) instanceof SignBlockEntity sign) {
			List<Component> lines = List.of(
					Component.literal("KEEP OUT!!").withStyle(ChatFormatting.BOLD),
					Component.literal("goblins only"),
					Component.literal("NO big-folk"),
					Component.literal("(this means YOU)"));
			sign.setText(new SignText(lines, lines, DyeColor.RED, true), SignTextSlot.FRONT);
		}

		// Light: hanging soul lanterns in the hall and the vault.
		BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
		for (int[] o : new int[][] {{t + 4, 0}, {t + 9, -3}, {t + 9, 3}, {t + 14, 0}}) {
			level.setBlock(this.at(o[0], o[1], this.topOf(o[0], o[1])), lantern, Block.UPDATE_CLIENTS);
		}
		for (int[] o : new int[][] {{t + 39, 0}, {t + 43, -3}, {t + 43, 3}, {t + 27, 0}}) {
			level.setBlock(this.at(o[0], o[1], this.topOf(o[0], o[1])), lantern, Block.UPDATE_CLIENTS);
		}

		// The bells, each under a coloured bracket sticking out of the wall.
		Block[] colour = {Blocks.CONCRETE.pick(DyeColor.RED), Blocks.CONCRETE.pick(DyeColor.LIME), Blocks.GOLD_BLOCK};
		for (int i = 0; i < 3; i++) {
			BlockPos bell = this.bellPos[i];
			int ba = this.localA(bell), bb = this.localB(bell);
			int wall = bb < 0 ? bb - 1 : bb + 1;
			level.setBlock(this.at(ba, bb, f + 2), colour[i].defaultBlockState(), Block.UPDATE_CLIENTS);
			for (int y = f; y <= f + 2; y++) level.setBlock(this.at(ba, wall, y), colour[i].defaultBlockState(), Block.UPDATE_CLIENTS);
			level.setBlock(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
					.setValue(BellBlock.FACING, this.dir), Block.UPDATE_ALL);
		}

		// The vault: the goblins' hoard.
		BlockPos chest = this.at(t + 45, -4, f);
		level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, this.dir.getOpposite()), Block.UPDATE_ALL);
		BlockEntity be = level.getBlockEntity(chest);
		if (be instanceof Container box) {
			ItemStack[] hoard = {new ItemStack(Items.COOKIE, 12), new ItemStack(Items.IRON_INGOT, 6), new ItemStack(Items.GOLD_INGOT, 4),
					new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.SNOWBALL, 16), new ItemStack(Items.EMERALD, 5),
					new ItemStack(Items.GOLDEN_CARROT, 6), new ItemStack(ModBlocks.PRESENT, 2)};
			for (int i = 0; i < hoard.length; i++) box.setItem(i * 3 + r.nextInt(3), hoard[i]);
		}
		for (int[] o : new int[][] {{t + 45, 4}, {t + 44, 5}, {t + 45, 5}}) {
			level.setBlock(this.at(o[0], o[1], f), Blocks.RAW_GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		level.setBlock(this.at(t + 45, 4, f + 1), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
		for (int[] o : new int[][] {{t + 44, -5}, {t + 45, -2}, {t + 43, 5}, {t + 38, -5}, {t + 38, 5}}) {
			level.setBlock(this.at(o[0], o[1], f), ModBlocks.PRESENT.defaultBlockState().setValue(PresentBlock.COLOR, r.nextInt(4)),
					Block.UPDATE_CLIENTS);
		}
		// Frozen loot in the hall: presents half-buried in ice.
		for (int[] o : new int[][] {{t + 3, -4}, {t + 15, 4}}) {
			level.setBlock(this.at(o[0], o[1], f), ModBlocks.PRESENT.defaultBlockState().setValue(PresentBlock.COLOR, r.nextInt(4)),
					Block.UPDATE_CLIENTS);
		}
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
