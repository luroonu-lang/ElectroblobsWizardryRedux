package com.binaris.wizardry.content.spell.necromancy;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.content.entity.construct.WitheringTotemConstruct;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.ConstructRangedSpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.NotNull;

/// Conjures a withering totem 1.2 blocks above the targeted point.
public class WitheringTotem extends ConstructRangedSpell<WitheringTotemConstruct> {
    /// The most damage the totem's final explosion can deal.
    public static final SpellProperty<Float> MAX_EXPLOSION_DAMAGE = SpellProperty.floatProperty("max_explosion_damage", 10F);

    public WitheringTotem() {
        super(WitheringTotemConstruct::new, false);
    }

    @Override
    protected void addConstructExtras(CastContext ctx, WitheringTotemConstruct construct, Direction side) {
        construct.setPos(construct.getX(), construct.getY() + 1.2, construct.getZ());
        construct.syncPotency();
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.NECROMANCY, SpellTypes.CONSTRUCT, SpellAction.POINT, 50, 20, 200)
                .add(DefaultProperties.RANGE, 8F)
                .add(DefaultProperties.DURATION, 600)
                .add(DefaultProperties.EFFECT_RADIUS, 6)
                .add(DefaultProperties.MAX_TARGETS, 1)
                .add(DefaultProperties.DAMAGE, 1F)
                .add(MAX_EXPLOSION_DAMAGE, 10F)
                .add(DefaultProperties.EFFECT_DURATION, 120)
                .add(DefaultProperties.EFFECT_STRENGTH, 0)
                .build();
    }
}
