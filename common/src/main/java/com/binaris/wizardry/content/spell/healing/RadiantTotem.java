package com.binaris.wizardry.content.spell.healing;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.entity.construct.RadiantTotemConstruct;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.ConstructRangedSpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.NotNull;

/// Conjures a radiant totem 1.2 blocks above the targeted point.
public class RadiantTotem extends ConstructRangedSpell<RadiantTotemConstruct> {
    public RadiantTotem() {
        super(RadiantTotemConstruct::new, false);
    }

    @Override
    protected void addConstructExtras(CastContext ctx, RadiantTotemConstruct construct, Direction side) {
        construct.setPos(construct.getX(), construct.getY() + 1.2, construct.getZ());
        construct.syncPotency();
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.HEALING, SpellTypes.CONSTRUCT, SpellAction.POINT, 40, 15, 175)
                .add(DefaultProperties.RANGE, 8F)
                .add(DefaultProperties.DURATION, 600)
                .add(DefaultProperties.EFFECT_RADIUS, 6)
                .add(DefaultProperties.MAX_TARGETS, 1)
                .add(DefaultProperties.HEALTH, 1F)
                .add(DefaultProperties.DAMAGE, 1F)
                .build();
    }
}
