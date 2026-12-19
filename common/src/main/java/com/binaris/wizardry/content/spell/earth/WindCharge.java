package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Blasts a gust of air out in front of the caster. The recoil throws the caster the opposite way to where they're
/// looking, always with some lift, and resets their fall distance, so it doubles as a jump and as a way to break a
/// fall: looking straight down throws them about five blocks up. Creatures caught in a cone in front of the caster are
/// knocked back a little: [DefaultProperties#RANGE] is how far the gust reaches and [DefaultProperties#KNOCKBACK] how
/// hard it pushes, in vanilla [LivingEntity#knockback] units, before potency.
///
/// Like [Leap], the push is applied on both sides (the cast is mirrored to the caster's client), since players move
/// themselves on their own client.
public class WindCharge extends Spell {
    /// Speed of the recoil, in blocks per tick, before potency.
    public static final SpellProperty<Float> RECOIL_SPEED = SpellProperty.floatProperty("recoil_speed", 1.0F);
    /// Smallest upward share of the recoil, so the caster is always lifted, even when looking straight ahead or up.
    public static final SpellProperty<Float> MIN_LIFT = SpellProperty.floatProperty("min_lift", 0.5F);

    /// Cosine of the half-angle of the cone in front of the caster (45 degrees).
    private static final double CONE_COS = Math.cos(Math.toRadians(45));

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level world = ctx.world();
        Vec3 look = caster.getLookAngle();
        float potency = ctx.modifiers().getFactor(SpellModifiers.POTENCY);

        Vec3 recoil = look.reverse();
        recoil = new Vec3(recoil.x, Math.max(recoil.y, property(MIN_LIFT)), recoil.z).scale(property(RECOIL_SPEED) * potency);
        caster.setDeltaMovement(recoil);
        if (!EBServerConfig.REPLACE_VANILLA_FALL_DAMAGE.get()) caster.resetFallDistance();

        if (!world.isClientSide) knockBackCone(ctx, caster, look, potency);
        else spawnParticles(world, caster, look);

        this.playSound(world, caster, ctx.castingTicks(), -1);
        return true;
    }

    private void knockBackCone(PlayerCastContext ctx, Player caster, Vec3 look, float potency) {
        float range = property(DefaultProperties.RANGE);
        Vec3 eyes = caster.getEyePosition();

        for (LivingEntity target : EntityUtil.getLivingWithinRadius(range, eyes.x, eyes.y, eyes.z, ctx.world())) {
            if (!AllyDesignation.isValidTarget(caster, target)) continue;

            Vec3 toTarget = target.getBoundingBox().getCenter().subtract(eyes);
            if (toTarget.lengthSqr() < 1.0E-4 || toTarget.normalize().dot(look) < CONE_COS) continue;

            // knockback() pushes away from the given direction, hence the minus signs
            target.knockback(property(DefaultProperties.KNOCKBACK) * potency, -look.x, -look.z);
            // Player movement is handled by their client, this sends them the new velocity
            target.hurtMarked = true;
        }
    }

    private static void spawnParticles(Level world, Player caster, Vec3 look) {
        Vec3 eyes = caster.getEyePosition();

        // The gust, spreading out in front of the caster
        for (int i = 0; i < 16; i++) {
            double spread = 0.15;
            Vec3 velocity = look.add(world.random.nextGaussian() * spread, world.random.nextGaussian() * spread,
                    world.random.nextGaussian() * spread).scale(0.4 + world.random.nextDouble() * 0.4);
            world.addParticle(ParticleTypes.CLOUD, eyes.x + look.x, eyes.y + look.y - 0.2, eyes.z + look.z,
                    velocity.x, velocity.y, velocity.z);
        }

        // The recoil, a puff where the caster was standing
        for (int i = 0; i < 8; i++) {
            world.addParticle(ParticleTypes.POOF, caster.getX() + world.random.nextGaussian() * 0.3, caster.getY(),
                    caster.getZ() + world.random.nextGaussian() * 0.3, 0, 0.05, 0);
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.NOVICE, Elements.EARTH, SpellTypes.UTILITY, SpellAction.POINT, 10, 0, 30)
                .add(RECOIL_SPEED)
                .add(MIN_LIFT)
                .add(DefaultProperties.RANGE, 4.0F)
                .add(DefaultProperties.KNOCKBACK, 0.8F)
                .build();
    }
}
