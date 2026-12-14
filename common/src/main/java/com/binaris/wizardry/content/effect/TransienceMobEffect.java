package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.api.content.event.EBPlayerBreakBlockEvent;
import com.binaris.wizardry.api.content.event.EBPlayerInteractEntityEvent;
import com.binaris.wizardry.api.content.event.EBPlayerUseBlockEvent;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.concurrent.atomic.AtomicBoolean;

/// Transient creatures are out of phase with the world: they can't be hurt (except by the void and `/kill`), they can't
/// hurt anything, and transient players can't use or break blocks or interact with entities.
public class TransienceMobEffect extends MagicMobEffect {
    public TransienceMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xffe89b);
        hideVanillaParticles();
    }

    public static boolean isTransient(LivingEntity entity) {
        return entity.hasEffect(EBMobEffects.TRANSIENCE.get());
    }

    @Override
    public void onUserHurt(LivingEntity user, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, MobEffectContext context) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) canceled.set(true);
    }

    @Override
    public void onHurtEntity(LivingEntity user, LivingEntity damagedEntity, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, MobEffectContext context) {
        canceled.set(true);
    }

    public static void onPlayerUseBlock(EBPlayerUseBlockEvent event) {
        if (isTransient(event.getPlayer())) event.setCanceled(true);
    }

    public static void onPlayerBreakBlock(EBPlayerBreakBlockEvent event) {
        if (isTransient(event.getPlayer())) event.setCanceled(true);
    }

    public static void onPlayerInteractEntity(EBPlayerInteractEntityEvent event) {
        if (isTransient(event.getPlayer())) event.setCanceled(true);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        ParticleBuilder.create(EBParticles.DUST).pos(x, y, z).color(0.8f, 0.8f, 1.0f).shaded(true).spawn(world);
    }
}
