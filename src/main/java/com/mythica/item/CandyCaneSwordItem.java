package com.mythica.item;

import com.mythica.entity.FrostGoblinEntity;
import com.mythica.entity.ShadowImpEntity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Pip's Candy Cane Sword: iron-sword damage, but Krampus's minions (Frost Goblins, Shadow
 * Imps) take extra damage, get knocked back and slowed. Peppermint sparkles on every hit.
 */
public class CandyCaneSwordItem extends Item {
	private static final float MINION_BONUS = 3.0F;

	public CandyCaneSwordItem(Item.Properties properties) {
		super(properties);
	}

	private static boolean minion(Entity e) {
		return e instanceof FrostGoblinEntity || e instanceof ShadowImpEntity;
	}

	@Override
	public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
		return minion(victim) ? MINION_BONUS : 0.0F;
	}

	@Override
	public void postHurtEnemy(ItemStack stack, LivingEntity mob, LivingEntity attacker) {
		super.postHurtEnemy(stack, mob, attacker);
		if (!(mob.level() instanceof ServerLevel level)) return;
		level.sendParticles(new DustParticleOptions(0xE8222C, 1.0F), mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ(),
				6, 0.25, 0.25, 0.25, 0.0);
		level.sendParticles(new DustParticleOptions(0xFFFFFF, 1.0F), mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ(),
				6, 0.25, 0.25, 0.25, 0.0);
		if (minion(mob)) {
			net.minecraft.world.phys.Vec3 away = mob.position().subtract(attacker.position()).multiply(1, 0, 1);
			if (away.lengthSqr() > 1.0E-4) {
				away = away.normalize().scale(0.55);
				mob.push(away.x, 0.18, away.z);
			}
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1), attacker);
		}
	}
}
