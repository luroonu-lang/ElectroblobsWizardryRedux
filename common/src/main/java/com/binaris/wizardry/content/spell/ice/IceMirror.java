package com.binaris.wizardry.content.spell.ice;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.sorcery.Decoy;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import org.jetbrains.annotations.NotNull;

/// Like [Decoy], but the copy is an [com.binaris.wizardry.content.entity.living.IceMirror]: it only lasts a few seconds
/// and is better at fooling mobs, and when something hits it (or it melts away) it shatters into frost around it.
public class IceMirror extends Decoy {
    @Override
    protected com.binaris.wizardry.content.entity.living.Decoy createDecoy(CastContext ctx) {
        return new com.binaris.wizardry.content.entity.living.IceMirror(ctx.world(), ctx.caster(), property(DECOY_LIFETIME),
                ctx.modifiers().getFactor(SpellModifiers.POTENCY));
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.ICE, SpellTypes.UTILITY, SpellAction.SUMMON, 45, 10, 200)
                .add(DECOY_LIFETIME, 100)
                .add(MOB_TRICK_CHANCE, 0.75f)
                .add(DefaultProperties.DAMAGE, 4f)
                .add(DefaultProperties.EFFECT_RADIUS, 3)
                .add(DefaultProperties.EFFECT_DURATION, 100)
                .add(DefaultProperties.EFFECT_STRENGTH, 1)
                .build();
    }
}
