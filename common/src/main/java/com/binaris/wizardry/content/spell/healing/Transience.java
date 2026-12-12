package com.binaris.wizardry.content.spell.healing;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

/// Makes the caster transient and invisible for a while: immune to damage but unable to affect the world (see
/// [com.binaris.wizardry.content.effect.TransienceMobEffect]).
///
/// The 1.12.2 version also applied a screen shader; that isn't ported yet.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Transience extends Spell {
    @Override
    public boolean cast(PlayerCastContext ctx) {
        if (ctx.caster().hasEffect(EBMobEffects.TRANSIENCE.get())) return false;

        if (!ctx.world().isClientSide) {
            int duration = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION));
            applyTransience(ctx.caster(), duration);
            this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), duration);
        }
        return true;
    }

    /// Gives the entity transience plus invisibility (without particles) for the given number of ticks.
    public static void applyTransience(LivingEntity entity, int duration) {
        entity.addEffect(new MobEffectInstance(EBMobEffects.TRANSIENCE.get(), duration, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, duration, 0, false, false));
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.HEALING, SpellTypes.BUFF, SpellAction.POINT_UP, 50, 15, 100)
                .add(DefaultProperties.EFFECT_DURATION, 400)
                .build();
    }
}
