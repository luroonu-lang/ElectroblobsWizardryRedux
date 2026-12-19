package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/// A second jump in mid-air: a gust from below gives the caster [#LIFT_SPEED] of upward speed. It only works while
/// airborne (on the ground it fails and costs nothing), and unlike [WindCharge] it doesn't reset the fall distance, so it
/// can't be used to cancel a long fall.
///
/// Like [Leap], the push is applied on both sides, since players move themselves on their own client.
public class Updraft extends Spell {
    /// Upward speed given, in blocks per tick, before potency (a normal jump is 0.42).
    public static final SpellProperty<Float> LIFT_SPEED = SpellProperty.floatProperty("lift_speed", 0.6F);

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        if (caster.onGround() || caster.isInWater() || caster.isInLava() || caster.getAbilities().flying || caster.isPassenger()) {
            return false;
        }

        double lift = property(LIFT_SPEED) * ctx.modifiers().getFactor(SpellModifiers.POTENCY);
        caster.setDeltaMovement(caster.getDeltaMovement().x, Math.max(caster.getDeltaMovement().y, lift), caster.getDeltaMovement().z);

        if (ctx.world().isClientSide) spawnParticles(ctx.world(), caster);
        this.playSound(ctx.world(), caster, ctx.castingTicks(), -1);
        return true;
    }

    private static void spawnParticles(Level world, Player caster) {
        for (int i = 0; i < 12; i++) {
            world.addParticle(ParticleTypes.CLOUD, caster.getX() + world.random.nextGaussian() * 0.3, caster.getY(),
                    caster.getZ() + world.random.nextGaussian() * 0.3, 0, -0.1, 0);
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.NOVICE, Elements.EARTH, SpellTypes.UTILITY, SpellAction.POINT_UP, 5, 0, 20)
                .add(LIFT_SPEED)
                .build();
    }
}
