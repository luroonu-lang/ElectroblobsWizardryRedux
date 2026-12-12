package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.concurrent.atomic.AtomicBoolean;

/// Creatures that hit the user from nearby are frostbitten (see [FrostMobEffect]).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class IceShroudMobEffect extends MagicMobEffect {
    /// Attackers further away than this, such as archers, are not affected.
    private static final double MAX_ATTACKER_DISTANCE = 10;

    public IceShroudMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x52f1ff);
        hideVanillaParticles();
    }

    @Override
    public void onUserHurt(LivingEntity user, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, MobEffectContext context) {
        if (user.level().isClientSide || !(source.getEntity() instanceof LivingEntity attacker) || attacker == user) return;
        if (attacker.distanceTo(user) >= MAX_ATTACKER_DISTANCE) return;

        attacker.addEffect(new MobEffectInstance(EBMobEffects.FROST.get(),
                Spells.ICE_SHROUD.property(DefaultProperties.EFFECT_DURATION),
                Spells.ICE_SHROUD.property(DefaultProperties.EFFECT_STRENGTH)), user);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        float brightness = 0.5f + (world.random.nextFloat() / 2);
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).color(brightness, brightness + 0.1f, 1.0f).gravity(true).spawn(world);
        ParticleBuilder.create(EBParticles.SNOW).pos(x, y, z).spawn(world);
    }
}
