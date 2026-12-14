package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.concurrent.atomic.AtomicBoolean;

/// The next magic damage a marked creature takes is increased by [#DAMAGE_INCREASE_PER_LEVEL] for each level of the
/// effect, then the mark is used up.
public class MarkOfSacrificeMobEffect extends MagicMobEffect {
    public static final float DAMAGE_INCREASE_PER_LEVEL = 0.6f;

    public MarkOfSacrificeMobEffect() {
        super(MobEffectCategory.HARMFUL, 0xe90e48);
    }

    @Override
    public void onUserHurt(LivingEntity user, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, MobEffectContext context) {
        if (canceled.get() || !EBDamageSources.isMagic(source)) return;
        amount.set(amount.get() * (1 + (1 + context.getEffect().getAmplifier()) * DAMAGE_INCREASE_PER_LEVEL));
        user.removeEffect(this);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }
}
