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

/// A creature turned to stone, used by Petrify.
///
/// In 1.12.2 the creature was taken out of the world and stored in petrified stone blocks. Like
/// [FrozenSolidMobEffect], it now stays in the world with its AI switched off and a stone texture drawn on it
/// (`LayerStone`). It can't be hurt; hitting it breaks the stone and frees it unharmed. Once the effect's (minimum)
/// duration has passed, the creature tries to break out every [#BREAK_OUT_INTERVAL] ticks, but only in the dark: in
/// bright light it stays stone until something breaks it out.
public class PetrifiedMobEffect extends MagicMobEffect {
    /// How often a petrified creature tries to break out once the minimum duration has passed, in ticks.
    private static final int BREAK_OUT_INTERVAL = 200;

    public PetrifiedMobEffect() {
        super(MobEffectCategory.HARMFUL, 0x7d7d7d);
        hideVanillaParticles();
    }

    /// Turns the target to stone for at least the given number of ticks. Only works on mobs, server-side.
    ///
    /// @return true if the creature was petrified
    public static boolean petrify(LivingEntity target, int minDuration, @Nullable LivingEntity caster) {
        if (!(target instanceof Mob) || target.level().isClientSide || target.isDeadOrDying()) return false;
        target.hurtTime = 0; // Stops the creature looking red while petrified
        target.clearFire();
        target.setDeltaMovement(Vec3.ZERO);
        return target.addEffect(new MobEffectInstance(EBMobEffects.PETRIFIED.get(), minDuration, 0, false, false), caster);
    }

    public static boolean isPetrified(LivingEntity entity) {
        return entity.hasEffect(EBMobEffects.PETRIFIED.get());
    }

    @Override
    public void onTick(LivingEntity user, Level level, MobEffectContext context) {
        if (level.isClientSide || context.getEffect().getDuration() > 2) return;
        // Same odds as the 1.12.2 statue: it can only break out below light level 8, and is more likely to the darker
        // it is. Otherwise it stays stone and tries again later.
        if (level.getMaxLocalRawBrightness(user.blockPosition()) >= level.random.nextInt(12) - 3) {
            user.addEffect(new MobEffectInstance(this, BREAK_OUT_INTERVAL, 0, false, false));
        }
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
        if (!entity.hasEffect(this)) breakOut(entity);
    }

    @Override
    public void onUserHurt(LivingEntity user, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, MobEffectContext context) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        canceled.set(true);
        // Hitting the stone breaks it and frees the creature, without hurting it
        if (source.getEntity() instanceof LivingEntity) user.removeEffect(this);
    }

    /// Stone breaking sound and particles.
    private static void breakOut(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.STONE_BREAK, SoundSource.NEUTRAL, 1, 1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                entity.getX(), entity.getY(0.5), entity.getZ(), 40,
                entity.getBbWidth() / 2, entity.getBbHeight() / 2, entity.getBbWidth() / 2, 0.1);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }
}
