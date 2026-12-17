package com.binaris.wizardry.content.spell.lightning;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/// Fires an arc of lightning at the target, which then jumps to up to [#SECONDARY_MAX_TARGETS] nearby enemies, each of
/// which can jump again to up to [#TERTIARY_MAX_TARGETS] more enemies.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry. [LightningWeb] reuses the chaining logic as a
/// continuous spell.
public class ChainLightning extends RaySpell {
    public static final SpellProperty<Float> PRIMARY_DAMAGE = SpellProperty.floatProperty("primary_damage", 10F);
    public static final SpellProperty<Float> SECONDARY_DAMAGE = SpellProperty.floatProperty("secondary_damage", 8F);
    public static final SpellProperty<Float> TERTIARY_DAMAGE = SpellProperty.floatProperty("tertiary_damage", 6F);
    public static final SpellProperty<Float> SECONDARY_RANGE = SpellProperty.floatProperty("secondary_range", 5F);
    public static final SpellProperty<Float> TERTIARY_RANGE = SpellProperty.floatProperty("tertiary_range", 5F);
    public static final SpellProperty<Integer> SECONDARY_MAX_TARGETS = SpellProperty.intProperty("secondary_max_targets", 5);
    /// Max number of tertiary targets *per secondary target*.
    public static final SpellProperty<Integer> TERTIARY_MAX_TARGETS = SpellProperty.intProperty("tertiary_max_targets", 2);

    public ChainLightning() {
        this.aimAssist(0.6f);
        this.soundValues(1, 1.7f, 0.2f);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        // Anything can be hit by the initial arc because the caster controls where it goes. If they hit an ally,
        // it's their problem! The chained arcs, on the other hand, respect the ally designation system.
        if (!(entityHit.getEntity() instanceof LivingEntity target)) return false;
        chain(ctx, origin, target);
        return true;
    }

    /// Electrocutes the primary target and propagates the lightning to secondary and tertiary targets.
    protected void chain(CastContext ctx, Vec3 origin, LivingEntity target) {
        float potency = ctx.modifiers().getFactor(SpellModifiers.POTENCY);

        electrocute(ctx, origin, target, property(PRIMARY_DAMAGE) * potency);

        List<LivingEntity> secondaryTargets = EntityUtil.getLivingWithinRadius(property(SECONDARY_RANGE),
                target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), ctx.world());
        secondaryTargets.remove(target);
        secondaryTargets.removeIf(e -> !e.isAlive() || !AllyDesignation.isValidTarget(ctx.caster(), e));
        int maxSecondary = property(SECONDARY_MAX_TARGETS);
        if (secondaryTargets.size() > maxSecondary) secondaryTargets = secondaryTargets.subList(0, maxSecondary);

        for (LivingEntity secondary : secondaryTargets) {
            electrocute(ctx, centre(target), secondary, property(SECONDARY_DAMAGE) * potency);

            List<LivingEntity> tertiaryTargets = EntityUtil.getLivingWithinRadius(property(TERTIARY_RANGE),
                    secondary.getX(), secondary.getY() + secondary.getBbHeight() / 2, secondary.getZ(), ctx.world());
            tertiaryTargets.remove(target);
            tertiaryTargets.removeAll(secondaryTargets);
            tertiaryTargets.removeIf(e -> !e.isAlive() || !AllyDesignation.isValidTarget(ctx.caster(), e));
            int maxTertiary = property(TERTIARY_MAX_TARGETS);
            if (tertiaryTargets.size() > maxTertiary) tertiaryTargets = tertiaryTargets.subList(0, maxTertiary);

            for (LivingEntity tertiary : tertiaryTargets) {
                electrocute(ctx, centre(secondary), tertiary, property(TERTIARY_DAMAGE) * potency);
            }
        }
    }

    /// Damages a single target and spawns the arc between `origin` and the target.
    protected void electrocute(CastContext ctx, Vec3 origin, LivingEntity target, float damage) {
        if (!ctx.world().isClientSide) {
            DamageSource source = ctx.caster() != null
                    ? MagicDamageSource.causeDirectMagicDamage(ctx.caster(), EBDamageSources.SHOCK)
                    : target.damageSources().magic();
            target.hurt(source, damage);
        } else {
            spawnArc(ctx, origin, target);
            ParticleBuilder.spawnShockParticles(ctx.world(), target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ());
        }
    }

    /// Client only: spawns the lightning arc particle from `origin` to `target`.
    protected void spawnArc(CastContext ctx, Vec3 origin, LivingEntity target) {
        ParticleBuilder.create(EBParticles.LIGHTNING)
                .entity(ctx.caster())
                .pos(ctx.caster() != null ? origin.subtract(ctx.caster().position()) : origin)
                .target(target)
                .spawn(ctx.world());
    }

    protected static Vec3 centre(LivingEntity entity) {
        return entity.position().add(0, entity.getBbHeight() / 2, 0);
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.LIGHTNING, SpellTypes.ATTACK, SpellAction.POINT, 25, 5, 50)
                .add(DefaultProperties.RANGE, 10F)
                .add(PRIMARY_DAMAGE, 10F)
                .add(SECONDARY_DAMAGE, 8F)
                .add(TERTIARY_DAMAGE, 6F)
                .add(SECONDARY_RANGE, 5F)
                .add(TERTIARY_RANGE, 5F)
                .add(SECONDARY_MAX_TARGETS, 5)
                .add(TERTIARY_MAX_TARGETS, 2)
                .build();
    }
}
