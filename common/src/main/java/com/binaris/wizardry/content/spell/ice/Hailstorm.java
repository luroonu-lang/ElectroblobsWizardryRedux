package com.binaris.wizardry.content.spell.ice;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.entity.construct.HailstormConstruct;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.ConstructRangedSpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Summons a hailstorm where the caster is aiming, which rains shards of ice down at an angle.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry, where it is cast at range like a sigil.
public class Hailstorm extends ConstructRangedSpell<HailstormConstruct> {
    public Hailstorm() {
        super(HailstormConstruct::new, false);
        this.floor(true);
    }

    @Override
    protected boolean spawnConstruct(CastContext ctx, Vec3 vec3, @Nullable Direction side) {
        return super.spawnConstruct(ctx, offsetRainConstruct(ctx, vec3, side, 3, 5), side);
    }

    @Override
    protected void addConstructExtras(CastContext ctx, HailstormConstruct construct, Direction side) {
        if (ctx.caster() != null) {
            construct.setYRot(ctx.caster().getYHeadRot());
        } else {
            construct.setYRot(side.toYRot());
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.ICE, SpellTypes.ATTACK, SpellAction.POINT, 75, 20, 300)
                .add(DefaultProperties.RANGE, 20F)
                .add(DefaultProperties.DURATION, 120)
                .add(DefaultProperties.EFFECT_RADIUS, 2)
                .build();
    }
}
