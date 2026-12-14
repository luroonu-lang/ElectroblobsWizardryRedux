package com.binaris.wizardry.content.spell.lightning;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.entity.construct.StormcloudConstruct;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.ConstructRangedSpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Summons a storm cloud five blocks above the targeted floor, which strikes the creatures under it with lightning.
public class Stormcloud extends ConstructRangedSpell<StormcloudConstruct> {
    public Stormcloud() {
        super(StormcloudConstruct::new, false);
        this.floor(true);
    }

    @Override
    protected boolean spawnConstruct(CastContext ctx, Vec3 vec3, @Nullable Direction side) {
        return super.spawnConstruct(ctx, vec3.add(0, 5, 0), side);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.LIGHTNING, SpellTypes.CONSTRUCT, SpellAction.POINT, 60, 10, 150)
                .add(DefaultProperties.DURATION, 600)
                .add(DefaultProperties.RANGE, 10F)
                .add(DefaultProperties.DAMAGE, 8F)
                .add(DefaultProperties.EFFECT_RADIUS, 3)
                .build();
    }
}
