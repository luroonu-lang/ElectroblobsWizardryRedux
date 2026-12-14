package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.atomic.AtomicBoolean;

/// Mind-tricked mobs forget who they were attacking and can't pick a new target until the effect wears off or something
/// attacks them. Target selection is blocked in `MobMixin` (see [#isTargetingBlocked(Mob)]).
public class MindTrickMobEffect extends MagicMobEffect {
    public MindTrickMobEffect() {
        super(MobEffectCategory.HARMFUL, 0x601683);
    }

    /// Whether the given mob is currently unable to choose an attack target (mind trick or fear).
    public static boolean isTargetingBlocked(Mob mob) {
        return mob.hasEffect(EBMobEffects.MIND_TRICK.get()) || mob.hasEffect(EBMobEffects.FEAR.get());
    }

    /// Clears the mob's current target, including the brain memory used by piglins, hoglins and similar mobs.
    public static void forgetTarget(Mob mob) {
        if (mob.getTarget() != null) mob.setTarget(null);
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }

    @Override
    public void addAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(entity, attributes, amplifier);
        if (entity instanceof Mob mob) forgetTarget(mob);
    }

    @Override
    public void onTick(LivingEntity user, Level level, MobEffectContext context) {
        // Brain-driven mobs don't go through Mob#setTarget, so their memory is cleared here
        if (!level.isClientSide && user instanceof Mob mob) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }

    @Override
    public void onUserHurt(LivingEntity user, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, MobEffectContext context) {
        // Only an attack breaks the trick; fire, cacti, drowning etc. don't make the creature look for someone to blame
        if (!canceled.get() && source.getEntity() instanceof LivingEntity) user.removeEffect(this);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }
}
