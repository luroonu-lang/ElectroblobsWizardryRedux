package com.binaris.wizardry.content.spell.necromancy;

import com.binaris.wizardry.api.content.data.ISpellVar;
import com.binaris.wizardry.api.content.data.SpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.content.spell.abstr.BuffSpell;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import org.jetbrains.annotations.NotNull;

/// Gives the caster the soul siphon effect (see [com.binaris.wizardry.content.effect.SoulSiphonMobEffect]): for a while,
/// the creatures they kill refill their wand, up to [#MANA_LIMIT] mana per cast.
public class SoulSiphon extends BuffSpell {
    public static final SpellProperty<Integer> MANA_PER_KILL = SpellProperty.intProperty("mana_per_kill", 4);
    public static final SpellProperty<Integer> MANA_LIMIT = SpellProperty.intProperty("mana_limit", 60);
    /// How much mana the current cast can still give back. Not saved: logging out ends the siphoning.
    public static final ISpellVar<Integer> REMAINING_MANA = new SpellVar<>(VarPersistence.NEVER);

    public SoulSiphon() {
        super(0.3f, 0.1f, 0.4f, EBMobEffects.SOUL_SIPHON);
    }

    @Override
    public boolean canCastByEntity() {
        return false; // NPCs have no wand to refill
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        if (!super.cast(ctx)) return false;
        if (!ctx.world().isClientSide) {
            int limit = (int) (property(MANA_LIMIT) * ctx.modifiers().getFactor(SpellModifiers.POTENCY));
            Services.OBJECT_DATA.getSpellManagerData(ctx.caster()).setVariable(REMAINING_MANA, limit);
        }
        return true;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.NECROMANCY, SpellTypes.BUFF, SpellAction.POINT_UP, 30, 0, 600)
                .add(getEffectDurationProperty(EBMobEffects.SOUL_SIPHON.get()), 600)
                .add(getEffectStrengthProperty(EBMobEffects.SOUL_SIPHON.get()), 0)
                .add(MANA_PER_KILL)
                .add(MANA_LIMIT)
                .build();
    }
}
