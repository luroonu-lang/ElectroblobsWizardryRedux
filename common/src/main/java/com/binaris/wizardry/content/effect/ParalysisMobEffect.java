package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/// Paralysed mobs have their AI switched off for as long as the effect lasts (see [#updateNoAi(Mob)]). Paralysed players can't move (handled
/// client-side in `LocalPlayerMixin`).
public class ParalysisMobEffect extends MagicMobEffect {
    public ParalysisMobEffect() {
        super(MobEffectCategory.HARMFUL, 0);
        hideVanillaParticles();
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        ParticleBuilder.create(EBParticles.SPARK).pos(x, y, z).spawn(world);
    }

    // Called by vanilla on the server when the effect is added and when it expires or is removed

    @Override
    public void addAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(entity, attributes, amplifier);
        if (entity instanceof Mob mob) updateNoAi(mob);
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.removeAttributeModifiers(entity, attributes, amplifier);
        if (entity instanceof Mob mob) updateNoAi(mob);
    }

    /// Switches the mob's AI off while it has any effect that holds it in place (paralysis or frozen solid), and back on
    /// once none is left. Vanilla has already added or removed the effect from the map when the hooks above run.
    public static void updateNoAi(Mob mob) {
        mob.setNoAi(mob.hasEffect(EBMobEffects.PARALYSIS.get()) || mob.hasEffect(EBMobEffects.FROZEN_SOLID.get()));
    }
}
