package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.content.effect.TransienceMobEffect;
import com.binaris.wizardry.content.spell.healing.Transience;
import com.binaris.wizardry.core.ArtifactEffectContext;
import com.binaris.wizardry.core.IArtifactEffect;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.concurrent.atomic.AtomicBoolean;

public class TransienceAmuletEffect implements IArtifactEffect {
    @Override
    public void onUserHurt(LivingEntity user, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, ArtifactEffectContext context) {
        if (user.level().isClientSide || TransienceMobEffect.isTransient(user)) return;
        if (user.getHealth() <= 6 && user.level().random.nextFloat() < 0.25f) {
            Transience.applyTransience(user, 300);
        }
    }
}
