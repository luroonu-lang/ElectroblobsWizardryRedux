package com.binaris.wizardry.content.spell.lightning;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.EntityCastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/// Calls down [#LIGHTNING_BOLTS] lightning bolts around the caster (who must be under the open sky). Each bolt arcs to
/// nearby enemies, which can arc again to more enemies, like [ChainLightning].
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry. Everything is decided on the server and the particles are
/// sent to clients, so every player sees the bolts and arcs in the same place.
public class Thunderstorm extends Spell {
    public static final SpellProperty<Integer> LIGHTNING_BOLTS = SpellProperty.intProperty("lightning_bolts", 10);
    public static final SpellProperty<Float> SECONDARY_DAMAGE = SpellProperty.floatProperty("secondary_damage", 10F);
    public static final SpellProperty<Float> TERTIARY_DAMAGE = SpellProperty.floatProperty("tertiary_damage", 8F);
    public static final SpellProperty<Float> SECONDARY_RANGE = SpellProperty.floatProperty("secondary_range", 10F);
    public static final SpellProperty<Float> TERTIARY_RANGE = SpellProperty.floatProperty("tertiary_range", 10F);
    public static final SpellProperty<Integer> SECONDARY_MAX_TARGETS = SpellProperty.intProperty("secondary_max_targets", 12);
    /// Max number of tertiary targets *per secondary target*.
    public static final SpellProperty<Integer> TERTIARY_MAX_TARGETS = SpellProperty.intProperty("tertiary_max_targets", 3);

    /// Bolts never land closer to the caster than this fraction of the effect radius.
    private static final float CENTRE_RADIUS_FRACTION = 0.5f;

    public Thunderstorm() {
        this.soundValues(1, 1.7f, 0.2f);
    }

    @Override
    public boolean requiresPacket() {
        return false;
    }

    @Override
    public boolean canCastByEntity() {
        return true;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        return doCasting(ctx, ctx.caster());
    }

    @Override
    public boolean cast(EntityCastContext ctx) {
        return doCasting(ctx, ctx.caster());
    }

    private boolean doCasting(CastContext ctx, LivingEntity caster) {
        Level world = ctx.world();
        if (!world.canSeeSky(caster.blockPosition())) return false;
        if (world.isClientSide) return true;

        float potency = ctx.modifiers().getFactor(SpellModifiers.POTENCY);
        double maxRadius = property(DefaultProperties.EFFECT_RADIUS);
        float blast = ctx.modifiers().getFactor(SpellModifiers.BLAST);

        for (int i = 0; i < property(LIGHTNING_BOLTS); i++) {
            double radius = maxRadius * CENTRE_RADIUS_FRACTION
                    + world.random.nextDouble() * maxRadius * (1 - CENTRE_RADIUS_FRACTION) * blast;
            float angle = world.random.nextFloat() * (float) Math.PI * 2;
            double x = caster.getX() + radius * Mth.cos(angle);
            double z = caster.getZ() + radius * Mth.sin(angle);

            Integer y = BlockUtil.getNearestFloor(world, BlockPos.containing(x, caster.getY(), z), (int) maxRadius);
            if (y == null) continue;

            LightningBoltSpell.strike(world, new Vec3(x, y, z), caster, Spells.LIGHTNING_BOLT.property(DefaultProperties.DAMAGE) * potency);
            chain(ctx, caster, new Vec3(x, y, z), potency);
        }

        return true;
    }

    private void chain(CastContext ctx, LivingEntity caster, Vec3 strike, float potency) {
        Level world = ctx.world();

        List<LivingEntity> secondaryTargets = EntityUtil.getLivingWithinRadius(property(SECONDARY_RANGE),
                strike.x, strike.y + 1, strike.z, world);
        secondaryTargets.removeIf(e -> !AllyDesignation.isValidTarget(caster, e));
        int maxSecondary = property(SECONDARY_MAX_TARGETS);
        if (secondaryTargets.size() > maxSecondary) secondaryTargets = secondaryTargets.subList(0, maxSecondary);

        for (LivingEntity secondary : secondaryTargets) {
            ParticleBuilder.create(EBParticles.LIGHTNING).pos(strike).target(secondary).allowServer(true).spawn(world);
            shockParticles(world, secondary);
            playSound(world, secondary, 0, -1);
            secondary.hurt(MagicDamageSource.causeDirectMagicDamage(caster, EBDamageSources.SHOCK),
                    property(SECONDARY_DAMAGE) * potency);

            List<LivingEntity> tertiaryTargets = EntityUtil.getLivingWithinRadius(property(TERTIARY_RANGE),
                    secondary.getX(), secondary.getY() + secondary.getBbHeight() / 2, secondary.getZ(), world);
            tertiaryTargets.removeAll(secondaryTargets);
            tertiaryTargets.removeIf(e -> !AllyDesignation.isValidTarget(caster, e));
            int maxTertiary = property(TERTIARY_MAX_TARGETS);
            if (tertiaryTargets.size() > maxTertiary) tertiaryTargets = tertiaryTargets.subList(0, maxTertiary);

            for (LivingEntity tertiary : tertiaryTargets) {
                ParticleBuilder.create(EBParticles.LIGHTNING).entity(secondary).pos(0, secondary.getBbHeight() / 2, 0)
                        .target(tertiary).allowServer(true).spawn(world);
                shockParticles(world, tertiary);
                playSound(world, tertiary, 0, -1);
                tertiary.hurt(MagicDamageSource.causeDirectMagicDamage(caster, EBDamageSources.SHOCK),
                        property(TERTIARY_DAMAGE) * potency);
            }
        }
    }

    /// Server-side version of [ParticleBuilder#spawnShockParticles], which only works on the client.
    private static void shockParticles(Level world, LivingEntity target) {
        double x = target.getX(), y = target.getY() + target.getBbHeight() / 2, z = target.getZ();
        for (int i = 0; i < 8; i++) {
            ParticleBuilder.create(EBParticles.SPARK).pos(x + world.random.nextDouble() - 0.5,
                    y + world.random.nextDouble() - 0.5, z + world.random.nextDouble() - 0.5).allowServer(true).spawn(world);
        }
        if (world instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 8, 0.25, 0.25, 0.25, 0);
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.LIGHTNING, SpellTypes.ATTACK, SpellAction.POINT_UP, 100, 20, 250)
                .add(DefaultProperties.EFFECT_RADIUS, 10)
                .add(LIGHTNING_BOLTS, 10)
                .add(SECONDARY_DAMAGE, 10F)
                .add(TERTIARY_DAMAGE, 8F)
                .add(SECONDARY_RANGE, 10F)
                .add(TERTIARY_RANGE, 10F)
                .add(SECONDARY_MAX_TARGETS, 12)
                .add(TERTIARY_MAX_TARGETS, 3)
                .build();
    }
}
