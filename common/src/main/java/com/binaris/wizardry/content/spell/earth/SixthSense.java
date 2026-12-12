package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.effect.MobEffectInstance;
import org.jetbrains.annotations.NotNull;

/// Lets the caster sense nearby creatures through walls for a while. Range upgrades increase the effect's amplifier,
/// which widens the radius (see [com.binaris.wizardry.client.effect.SixthSenseHighlighter]).
///
/// The 1.12.2 version also applied a screen shader; that isn't ported yet.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class SixthSense extends Spell {
    public SixthSense() {
        this.soundValues(1, 1.1f, 0.2f);
    }

    @Override
    public boolean requiresPacket() {
        return false;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        if (!ctx.world().isClientSide) {
            int duration = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION));
            int amplifier = (int) ((ctx.modifiers().getFactor(SpellModifiers.RANGE) - 1) / EBServerConfig.RANGE_INCREASE_PER_LEVEL.get());
            ctx.caster().addEffect(new MobEffectInstance(EBMobEffects.SIXTH_SENSE.get(), duration, Math.max(0, amplifier)));
        }
        this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
        return true;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.EARTH, SpellTypes.BUFF, SpellAction.POINT_UP, 20, 0, 100)
                .add(DefaultProperties.EFFECT_DURATION, 400)
                .add(DefaultProperties.EFFECT_RADIUS, 20)
                .build();
    }
}
