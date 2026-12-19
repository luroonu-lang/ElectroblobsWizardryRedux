package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.content.entity.construct.WindBarrierConstruct;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.ConstructSpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Raises a [WindBarrierConstruct] a couple of blocks in front of the caster, facing the way they're looking, which
/// bounces enemy projectiles back and pushes enemies away for a few seconds. Cast from a dispenser, it stands in front
/// of the dispenser, facing out of it.
public class WindBarrier extends ConstructSpell<WindBarrierConstruct> {
    /// How far in front of the caster the wall stands.
    public static final SpellProperty<Float> DISTANCE = SpellProperty.floatProperty("distance", 2.0F);

    public WindBarrier() {
        super(WindBarrierConstruct::new, false);
    }

    @Override
    protected void addConstructExtras(CastContext ctx, WindBarrierConstruct construct, @Nullable Direction side) {
        Vec3 facing;
        if (ctx.caster() != null) {
            // From the yaw rather than the look vector, which has no horizontal part when looking straight up or down
            facing = Vec3.directionFromRotation(0, ctx.caster().getYRot());
        } else if (side != null && side.getAxis().isHorizontal()) {
            facing = Vec3.atLowerCornerOf(side.getNormal());
        } else {
            return;
        }

        construct.setPos(construct.position().add(facing.scale(property(DISTANCE))));
        construct.setYRot((float) Math.toDegrees(Mth.atan2(-facing.x, facing.z)));
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.EARTH, SpellTypes.DEFENCE, SpellAction.THRUST, 25, 0, 240)
                .add(DefaultProperties.DURATION, 120)
                .add(DISTANCE)
                .build();
    }
}
