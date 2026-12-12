package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.entity.living.SpiritHorse;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class SummonSpiritHorse extends SpiritSummonSpell<SpiritHorse> {

    public SummonSpiritHorse() {
        super("spiritHorseUUID");
    }

    @Override
    protected SpiritHorse createCreature(Level level, Player caster, SpellModifiers modifiers) {
        SpiritHorse horse = new SpiritHorse(EBEntities.SPIRIT_HORSE.get(), level);
        horse.randomizeSpiritAttributes();
        horse.tameWithName(caster);
        horse.equipSaddle(null);

        float potency = modifiers.getFactor(SpellModifiers.POTENCY);
        horse.getAttribute(Attributes.MOVEMENT_SPEED).addPermanentModifier(new AttributeModifier(SpellModifiers.POTENCY,
                potency - 1, AttributeModifier.Operation.MULTIPLY_TOTAL));
        // Jump strength increases ridiculously fast, so the effect of the modifier is reduced by 75%
        horse.getAttribute(Attributes.JUMP_STRENGTH).addPermanentModifier(new AttributeModifier(SpellModifiers.POTENCY,
                (potency - 1) * 0.25f, AttributeModifier.Operation.MULTIPLY_TOTAL));
        return horse;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.EARTH, SpellTypes.MINION, SpellAction.SUMMON, 50, 10, 150)
                .add(DefaultProperties.SUMMON_RADIUS, 2)
                .build();
    }
}
