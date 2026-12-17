package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/// Paralysed mobs have their AI switched off for as long as the effect lasts (see [#updateNoAi(Mob)]). Paralysed players can't move (handled
/// client-side in `LocalPlayerMixin`).
public class ParalysisMobEffect extends MagicMobEffect {
    public ParalysisMobEffect() {
        super(MobEffectCategory.HARMFUL, 0);
        hideVanillaParticles();
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, "6f2b0d5e-3a1c-4b8e-9d7f-2c4a6b8d0e1f", -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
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

    /// Entity tag marking a mob whose AI was switched off by one of these effects.
    private static final String HELD_TAG = "ebwizardry.held";
    /// Entity tag marking a held mob that already had no AI before (set by a command or a map maker), so it's kept.
    private static final String HAD_NO_AI_TAG = "ebwizardry.had_no_ai";

    /// Switches the mob's AI off while it has any effect that holds it in place (paralysis, frozen solid or petrified), and back to
    /// what it was once none is left. Vanilla has already added or removed the effect from the map when the hooks above
    /// run. Entity tags are saved with the mob, so this also works across restarts.
    public static void updateNoAi(Mob mob) {
        boolean held = mob.hasEffect(EBMobEffects.PARALYSIS.get()) || mob.hasEffect(EBMobEffects.FROZEN_SOLID.get())
                || mob.hasEffect(EBMobEffects.PETRIFIED.get());
        boolean wasHeld = mob.getTags().contains(HELD_TAG);

        if (held && !wasHeld) {
            mob.addTag(HELD_TAG);
            if (mob.isNoAi()) mob.addTag(HAD_NO_AI_TAG);
            mob.setNoAi(true);
        } else if (!held && wasHeld) {
            mob.removeTag(HELD_TAG);
            mob.setNoAi(mob.removeTag(HAD_NO_AI_TAG));
        }
    }
}
