package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.atomic.AtomicBoolean;

/// A creature frozen solid in a block of ice, used by Ice Statue, Wall of Frost and Ice Age.
///
/// In 1.12.2 the creature was taken out of the world and stored in ice statue blocks. Here it stays in the world with
/// its AI switched off and an ice overlay drawn on it (`LayerFrost`). Like the statue, it can't be hurt; hitting it
/// shatters the ice and frees it unharmed, and the ice melts by itself when the effect runs out.
public class FrozenSolidMobEffect extends MagicMobEffect {
    public FrozenSolidMobEffect() {
        super(MobEffectCategory.HARMFUL, 0x9fd8ff);
        hideVanillaParticles();
    }

    /// Freezes the target solid for the given number of ticks. Only works on mobs, server-side.
    ///
    /// @return true if the creature was frozen
    public static boolean freeze(LivingEntity target, int duration, @Nullable LivingEntity caster) {
        if (!(target instanceof Mob) || target.level().isClientSide || target.isDeadOrDying()) return false;
        target.hurtTime = 0; // Stops the creature looking red while frozen
        target.clearFire();
        target.setDeltaMovement(Vec3.ZERO);
        return target.addEffect(new MobEffectInstance(EBMobEffects.FROZEN_SOLID.get(), duration, 0, false, false), caster);
    }

    public static boolean isFrozen(LivingEntity entity) {
        return entity.hasEffect(EBMobEffects.FROZEN_SOLID.get());
    }

    @Override
    public void addAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(entity, attributes, amplifier);
        if (entity instanceof Mob mob) {
            ParalysisMobEffect.updateNoAi(mob);
            MindTrickMobEffect.forgetTarget(mob);
        }
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.removeAttributeModifiers(entity, attributes, amplifier);
        if (entity instanceof Mob mob) ParalysisMobEffect.updateNoAi(mob);
        if (!entity.hasEffect(this)) shatter(entity);
    }

    @Override
    public void onUserHurt(LivingEntity user, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, MobEffectContext context) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        canceled.set(true);
        // Hitting the ice breaks it and frees the creature, without hurting it
        if (source.getEntity() instanceof LivingEntity) user.removeEffect(this);
    }

    /// Ice breaking sound and particles.
    private static void shatter(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1, 1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
                entity.getX(), entity.getY(0.5), entity.getZ(), 40,
                entity.getBbWidth() / 2, entity.getBbHeight() / 2, entity.getBbWidth() / 2, 0.1);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }
}
