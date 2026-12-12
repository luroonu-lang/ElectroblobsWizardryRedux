package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.entity.living.SpiritWolf;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class SummonSpiritWolf extends SpiritSummonSpell<SpiritWolf> {

    public SummonSpiritWolf() {
        super("spiritWolfUUID");
    }

    @Override
    protected SpiritWolf createCreature(Level level, Player caster, SpellModifiers modifiers) {
        SpiritWolf wolf = new SpiritWolf(EBEntities.SPIRIT_WOLF.get(), level);
        wolf.setTame(true);
        wolf.setOwnerUUID(caster.getUUID());

        // Potency gives the wolf more strength AND more health
        float potency = modifiers.getFactor(SpellModifiers.POTENCY);
        wolf.getAttribute(Attributes.ATTACK_DAMAGE).addPermanentModifier(new AttributeModifier(SpellModifiers.POTENCY,
                potency - 1, AttributeModifier.Operation.MULTIPLY_TOTAL));
        wolf.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(SpellModifiers.POTENCY,
                (potency - 1) * 1.5f, AttributeModifier.Operation.MULTIPLY_TOTAL));
        wolf.setHealth(wolf.getMaxHealth());
        return wolf;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.EARTH, SpellTypes.MINION, SpellAction.SUMMON, 25, 0, 100)
                .add(DefaultProperties.SUMMON_RADIUS, 2)
                .build();
    }
}
