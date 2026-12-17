package com.mythica.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mythica.Mythica;
import com.mythica.ModItems;
import com.mythica.block.ModBlocks;
import com.mythica.entity.FrostGoblinEntity;
import com.mythica.entity.KrampusEntity;
import com.mythica.entity.PipEntity;
import com.mythica.entity.ShadowImpEntity;
import com.mythica.entity.SleighEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

/**
 * Remembers what the world looked like before the story changed it, so "Reset story" can put
 * it all back: the crash site, the ice cave and its hill, the dropped present. Each area is
 * copied once, the first time the story builds there (a rebuild on chapter restart keeps the
 * first copy). Saved as data/mythica/story_world.dat.
 *
 * <p>Reset also clears out what the story left behind: Pip, the sleigh, goblins, the Krampus
 * cameo, the Chico who came out of the present, loose items in those areas, the placed
 * Advent Calendar, and the story's items (fragments, calendar, elf gear, sword) from players.
 * Gravestones are never touched: a dead player's things always stay safe.
 */
public final class StoryWorld extends SavedData {
	/** Put on the Chico who came out of the sleigh's present (he leaves again on reset). */
	public static final String CHICO_TAG = "mythica_story_chico";

	private record BlockEntityCopy(BlockPos pos, CompoundTag tag) {
		static final Codec<BlockEntityCopy> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(BlockEntityCopy::pos),
				CompoundTag.CODEC.fieldOf("tag").forGetter(BlockEntityCopy::tag)
		).apply(i, BlockEntityCopy::new));
	}

	/** One copied box: a palette of block states, then one palette index per block (x, then z, then y). */
	private record Area(String name, String dimension, BlockPos min, BlockPos max, List<BlockState> palette, int[] blocks,
			List<BlockEntityCopy> blockEntities) {
		static final Codec<Area> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("name").forGetter(Area::name),
				Codec.STRING.optionalFieldOf("dimension", "minecraft:overworld").forGetter(Area::dimension),
				BlockPos.CODEC.fieldOf("min").forGetter(Area::min),
				BlockPos.CODEC.fieldOf("max").forGetter(Area::max),
				BlockState.CODEC.listOf().fieldOf("palette").forGetter(Area::palette),
				Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of).fieldOf("blocks").forGetter(Area::blocks),
				BlockEntityCopy.CODEC.listOf().optionalFieldOf("block_entities", List.of()).forGetter(Area::blockEntities)
		).apply(i, Area::new));
	}

	private static final Codec<StoryWorld> CODEC = Area.CODEC.listOf().optionalFieldOf("areas", List.of())
			.xmap(StoryWorld::new, w -> w.areas).codec();

	private static final SavedDataType<StoryWorld> TYPE = new SavedDataType<>(Mythica.id("story_world"), StoryWorld::new, CODEC, null);

	private final List<Area> areas;

	public StoryWorld() {
		this(List.of());
	}

	private StoryWorld(List<Area> areas) {
		this.areas = new ArrayList<>(areas);
	}

	private static StoryWorld get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	// ================================================================== copying

	/** Copies the box (once per name) before the story builds there. */
	static void remember(ServerLevel level, String name, BlockPos a, BlockPos b) {
		StoryWorld data = get(level.getServer());
		for (Area area : data.areas) {
			if (area.name.equals(name)) return;
		}
		BlockPos min = BlockPos.min(a, b), max = BlockPos.max(a, b);
		min = new BlockPos(min.getX(), Math.max(min.getY(), level.getMinY()), min.getZ());
		max = new BlockPos(max.getX(), Math.min(max.getY(), level.getMaxY()), max.getZ());
		for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
			for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) level.getChunk(cx, cz);
		}
		List<BlockState> palette = new ArrayList<>();
		Map<BlockState, Integer> index = new HashMap<>();
		int sx = max.getX() - min.getX() + 1, sz = max.getZ() - min.getZ() + 1, sy = max.getY() - min.getY() + 1;
		int[] blocks = new int[sx * sz * sy];
		List<BlockEntityCopy> entities = new ArrayList<>();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int n = 0;
		for (int y = 0; y < sy; y++) {
			for (int z = 0; z < sz; z++) {
				for (int x = 0; x < sx; x++) {
					p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
					BlockState s = level.getBlockState(p);
					blocks[n++] = index.computeIfAbsent(s, k -> {
						palette.add(k);
						return palette.size() - 1;
					});
					if (s.hasBlockEntity()) {
						BlockEntity be = level.getBlockEntity(p);
						if (be != null) entities.add(new BlockEntityCopy(p.immutable(), be.saveWithFullMetadata(level.registryAccess())));
					}
				}
			}
		}
		data.areas.add(new Area(name, level.dimension().identifier().toString(), min, max, palette, blocks, entities));
		data.setDirty();
	}

	/** Copies a single block (a present the story drops somewhere outside its areas). */
	static void remember(ServerLevel level, BlockPos pos) {
		remember(level, "block " + pos.toShortString(), pos, pos);
	}

	// ================================================================== putting it back

	/** Puts every copied area back as it was (newest first, so the oldest copy wins) and forgets them. */
	static int restore(MinecraftServer server) {
		StoryWorld data = get(server);
		int changed = 0;
		for (int i = data.areas.size() - 1; i >= 0; i--) {
			Area area = data.areas.get(i);
			ServerLevel level = null;
			for (ServerLevel l : server.getAllLevels()) {
				if (l.dimension().identifier().toString().equals(area.dimension)) level = l;
			}
			if (level == null) continue;
			changed += restore(level, area);
		}
		data.areas.clear();
		data.setDirty();
		return changed;
	}

	private static int restore(ServerLevel level, Area area) {
		BlockPos min = area.min, max = area.max;
		for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
			for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) level.getChunk(cx, cz);
		}
		// Whatever the story left lying about in here goes first (falling snow included).
		AABB box = new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1).inflate(2);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box, StoryWorld::leftover)) e.discard();

		Map<BlockPos, CompoundTag> entities = new HashMap<>();
		for (BlockEntityCopy c : area.blockEntities) entities.put(c.pos, c.tag);
		int sx = max.getX() - min.getX() + 1, sz = max.getZ() - min.getZ() + 1, sy = max.getY() - min.getY() + 1;
		int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
		int changed = 0, n = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int y = 0; y < sy; y++) {
			for (int z = 0; z < sz; z++) {
				for (int x = 0; x < sx; x++) {
					BlockState was = area.palette.get(area.blocks[n++]);
					p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
					BlockState now = level.getBlockState(p);
					if (now.is(ModBlocks.GRAVESTONE)) continue;
					CompoundTag tag = entities.get(p);
					if (now == was && tag == null) continue;
					// Empty containers first so nothing spills out (the goblins' hoard).
					if (level.getBlockEntity(p) instanceof Container box2) box2.clearContent();
					if (now != was) {
						level.setBlock(p, was, flags);
						changed++;
					}
					if (tag != null) {
						BlockEntity be = level.getBlockEntity(p);
						if (be != null) {
							be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
							be.setChanged();
							level.sendBlockUpdated(p, was, was, Block.UPDATE_CLIENTS);
						}
					}
				}
			}
		}
		return changed;
	}

	/** Things that shouldn't still be lying in a story area after a reset. */
	private static boolean leftover(Entity e) {
		if (e instanceof ServerPlayer) return false;
		if (e.entityTags().contains("mythica_grave_name")) return false;
		return e instanceof ItemEntity || e instanceof FallingBlockEntity || e instanceof ExperienceOrb || storyEntity(e);
	}

	/** Characters and props the story itself put in the world. */
	static boolean storyEntity(Entity e) {
		Set<String> tags = e.entityTags();
		if (tags.contains(Prologue.TAG) || tags.contains(Chapter1.CAVE_TAG) || tags.contains(CHICO_TAG)) return true;
		if (e instanceof SleighEntity) return true;
		if (e instanceof KrampusEntity k && k.isCameo()) return true;
		return false;
	}

	// ================================================================== the rest of the reset

	private static final Item[] STORY_ITEMS = {ModItems.STAR_FRAGMENT, ModBlocks.ADVENT_CALENDAR.asItem(), ModBlocks.PUP_PRESENT.asItem(),
			ModItems.ELF_HAT, ModItems.ELF_TUNIC, ModItems.ELF_LEGGINGS, ModItems.ELF_BOOTS, ModItems.CANDY_CANE_SWORD};

	/** Called by {@link StoryDirector#reset}, after the chapters have cleaned up and before progress is forgotten. */
	static void resetWorld(MinecraftServer server) {
		// Story characters anywhere that's loaded (the rest are caught when their chunk loads).
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity e : level.getAllEntities()) {
				if (storyEntity(e) || ((e instanceof FrostGoblinEntity || e instanceof ShadowImpEntity) && e.entityTags().contains(Chapter1.CAVE_TAG))) {
					e.discard();
				}
			}
		}
		// The Advent Calendar the hero hung up.
		BlockPos calendar = StoryData.get(server).location("calendar");
		ServerLevel world = StoryDirector.world(server);
		if (calendar != null && world.getBlockState(calendar).is(ModBlocks.ADVENT_CALENDAR)) {
			world.setBlock(calendar, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
		int blocks = restore(server);
		// The story's items, so the next run starts empty-handed.
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			var inv = player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				for (Item item : STORY_ITEMS) {
					if (inv.getItem(i).is(item)) {
						inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
						break;
					}
				}
			}
		}
		Mythica.LOGGER.info("Story reset: put back {} blocks", blocks);
	}

	private static final List<Entity> STALE = new ArrayList<>();
	private static final String BORN = "mythica_born_";

	/**
	 * Clears out the story mobs with any of these tags: the ones loaded now go at once, and any
	 * left behind in unloaded chunks (the hero died and respawned far away, say) go the moment
	 * their chunk loads again, so a fight that starts over never ends up with two of everything.
	 */
	public static void purge(MinecraftServer server, String... tags) {
		int now = seconds(server);
		StoryData data = StoryData.get(server);
		for (String tag : tags) data.setFlag("purge:" + tag, now);
	}

	/**
	 * Keeps a fight finishable: any of these mobs that fell into a hole or cave (well under the
	 * ground) climbs back out at the nearest of {@code exits}, and once only a few are left they
	 * glow so the hero can find them.
	 */
	public static void rescueStragglers(ServerLevel level, List<? extends net.minecraft.world.entity.Mob> mobs,
			List<net.minecraft.world.phys.Vec3> exits, int glowWhenLeft) {
		for (net.minecraft.world.entity.Mob m : mobs) {
			if (mobs.size() <= glowWhenLeft && !m.hasGlowingTag()) m.setGlowingTag(true);
			int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getBlockX(), m.getBlockZ());
			if (m.getY() > ground - 4 || exits.isEmpty()) continue;
			net.minecraft.world.phys.Vec3 best = exits.getFirst();
			for (net.minecraft.world.phys.Vec3 e : exits) if (e.distanceToSqr(m.position()) < best.distanceToSqr(m.position())) best = e;
			// only if it's really fallen below where it should be: something overhead (the fortress's roof
			// arena overhangs the courtyard) doesn't make a mob standing on the ground "stuck"
			if (m.getY() > best.y - 4) continue;
			BlockPos at = BlockPos.containing(best);
			int y = level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir() ? at.getY()
					: level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
			m.snapTo(best.x, y, best.z, m.getYRot(), 0f);
			m.getNavigation().stop();
			m.fallDistance = 0;
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, best.x, y + 0.5, best.z, 10, 0.3, 0.4, 0.3, 0.02);
		}
	}

	/** Whether mobs around here are loaded (so "not found" really means gone, not just unloaded). */
	public static boolean loadedAt(ServerLevel level, net.minecraft.world.phys.Vec3 at) {
		return level.isPositionEntityTicking(BlockPos.containing(at));
	}

	private static int seconds(MinecraftServer server) {
		return (int) (server.overworld().getGameTime() / 20L);
	}

	/** Story mobs get a birth stamp; one born before its tag was last purged is a leftover. */
	private static boolean leftoverFromPurge(Entity e, MinecraftServer server) {
		if (!(e instanceof net.minecraft.world.entity.Mob)) return false;
		Set<String> tags = e.entityTags();
		int born = -1;
		boolean story = false;
		for (String t : tags) {
			if (t.startsWith(BORN)) {
				try {
					born = Integer.parseInt(t.substring(BORN.length()));
				} catch (NumberFormatException ignored) {
				}
			} else if (t.startsWith("mythica")) {
				story = true;
			}
		}
		if (!story) return false;
		if (born < 0) {
			e.addTag(BORN + seconds(server));
			return false;
		}
		StoryData data = StoryData.get(server);
		for (String t : tags) {
			if (data.flag("purge:" + t) > born) return true;
		}
		return false;
	}

	public static void init() {
		// A story character that was in an unloaded chunk during the reset leaves when it loads.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (StoryData.get(level.getServer()).beat() == StoryBeat.NOT_STARTED && storyEntity(entity)) STALE.add(entity);
			else if (leftoverFromPurge(entity, level.getServer())) STALE.add(entity);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (STALE.isEmpty()) return;
			for (Entity e : STALE) e.discard();
			STALE.clear();
		});
	}
}
