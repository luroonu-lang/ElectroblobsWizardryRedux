package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.content.spell.fire.Disintegration;
import com.binaris.wizardry.core.ArtifactEffectContext;
import com.binaris.wizardry.core.IArtifactEffect;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/// Ring of disintegration: creatures killed with fire magic burst into embers, like the ones the disintegration spell
/// leaves behind.
public class DisintegrationRingEffect implements IArtifactEffect {
    @Override
    public void onKillEntity(LivingEntity user, LivingEntity deadEntity, DamageSource source, ArtifactEffectContext context) {
        if (deadEntity.level().isClientSide || !source.is(EBDamageSources.FIRE)) return;
        Disintegration.spawnEmbers(deadEntity, user);
    }
}
