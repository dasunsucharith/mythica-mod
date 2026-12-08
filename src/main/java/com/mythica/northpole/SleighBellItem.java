package com.mythica.northpole;

import java.util.Optional;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Santa's Sleigh Bell. Ring it inside a frame of snow blocks (or packed or blue ice), at least 4
 * wide and 5 tall, and the frame fills with a portal to the North Pole. It never wears out.
 */
public class SleighBellItem extends Item {
	public SleighBellItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos inside = context.getClickedPos().relative(context.getClickedFace());
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		Optional<NorthPolePortalShape> shape = NorthPolePortalShape.findEmpty(server, inside,
				context.getHorizontalDirection().getClockWise().getAxis());
		Player player = context.getPlayer();
		if (shape.isEmpty()) {
			jingle(server, inside, 1.0F);
			if (player != null) {
				player.sendOverlayMessage(Component.literal("The bell jingles... it needs a frame of snow blocks, at least 4 wide and 5 tall.")
						.withStyle(ChatFormatting.AQUA));
			}
			return InteractionResult.SUCCESS;
		}
		NorthPolePortalShape s = shape.get();
		s.createPortalBlocks(server);
		jingle(server, inside, 1.0F);
		server.playSound(null, inside, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 0.8F);
		server.playSound(null, inside, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.6F);
		BlockPos a = s.bottomLeft(), b = s.topRight();
		double cx = (a.getX() + b.getX()) / 2.0 + 0.5, cy = (a.getY() + b.getY()) / 2.0 + 0.5, cz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
		server.sendParticles(ParticleTypes.SNOWFLAKE, cx, cy, cz, 80, 0.8, 1.2, 0.8, 0.05);
		server.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 30, 0.6, 1.0, 0.6, 0.03);
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel server) jingle(server, player.blockPosition(), 0.7F);
		return InteractionResult.SUCCESS;
	}

	private static void jingle(ServerLevel level, BlockPos pos, float volume) {
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, volume, 1.5F);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, volume * 0.8F, 2.0F);
	}
}
