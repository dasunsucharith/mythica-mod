package com.mythica.block;

import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.jspecify.annotations.Nullable;

/** What a gravestone remembers: whose it is, and everything they were carrying (with the slot it was in). */
public class GravestoneBlockEntity extends BlockEntity {
	private @Nullable UUID owner;
	private String ownerName = "";
	private final List<ItemStack> items = new ArrayList<>();
	private final List<Integer> slots = new ArrayList<>();

	public GravestoneBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.GRAVESTONE_ENTITY, pos, state);
	}

	public void fill(UUID owner, String ownerName, List<Integer> slots, List<ItemStack> items) {
		this.owner = owner;
		this.ownerName = ownerName;
		this.slots.clear();
		this.slots.addAll(slots);
		this.items.clear();
		this.items.addAll(items);
		this.setChanged();
	}

	public @Nullable UUID owner() {
		return this.owner;
	}

	public String ownerName() {
		return this.ownerName;
	}

	public List<ItemStack> items() {
		return this.items;
	}

	public List<Integer> slots() {
		return this.slots;
	}

	public void clear() {
		this.items.clear();
		this.slots.clear();
		this.setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (this.owner != null) output.store("Owner", UUIDUtil.CODEC, this.owner);
		output.putString("OwnerName", this.ownerName);
		output.store("Items", ItemStack.CODEC.listOf(), List.copyOf(this.items));
		output.store("Slots", Codec.INT.listOf(), List.copyOf(this.slots));
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		this.ownerName = input.getStringOr("OwnerName", "");
		this.items.clear();
		input.read("Items", ItemStack.CODEC.listOf()).ifPresent(this.items::addAll);
		this.slots.clear();
		input.read("Slots", Codec.INT.listOf()).ifPresent(this.slots::addAll);
	}
}
