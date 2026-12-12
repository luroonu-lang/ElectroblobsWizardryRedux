package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.BuffSpell;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import org.jetbrains.annotations.NotNull;

/// Gives the caster the slow time effect (see [com.binaris.wizardry.content.effect.SlowTimeMobEffect]), which slows
/// down every entity around them.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class SlowTime extends BuffSpell {
    public SlowTime() {
        super(0.2f, 0.8f, 0.8f, EBMobEffects.SLOW_TIME);
        soundValues(0.6f, 1.5f, 0);
    }

    @Override
    public boolean canCastByEntity() {
        return false;
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.SORCERY, SpellTypes.ALTERATION, SpellAction.POINT_UP, 100, 15, 200)
                .add(getEffectDurationProperty(EBMobEffects.SLOW_TIME.get()), 300)
                .add(getEffectStrengthProperty(EBMobEffects.SLOW_TIME.get()), 0)
                .add(DefaultProperties.EFFECT_RADIUS, 8)
                .build();
    }
}
