package com.binaris.wizardry.content.spell.lightning;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Continuous version of [ChainLightning]: while the caster keeps channelling, a web of lightning links the target
/// with nearby enemies, damaging all of them every [#DAMAGE_INTERVAL] ticks.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class LightningWeb extends ChainLightning {
    /// Ticks between each damage pulse while channelling.
    private static final int DAMAGE_INTERVAL = 10;
    private static final float BEAM_R = 0.2f, BEAM_G = 0.6f, BEAM_B = 1f;

    public LightningWeb() {
        super();
        this.soundValues(1, 1, 0);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (entityHit.getEntity() instanceof LivingEntity target) {
            // The client draws the web every tick, the server only deals damage once per interval
            if (ctx.world().isClientSide || ctx.castingTicks() % DAMAGE_INTERVAL == 0) {
                chain(ctx, origin, target);
            }
        }
        return true;
    }

    @Override
    protected void electrocute(CastContext ctx, Vec3 origin, LivingEntity target, float damage) {
        if (!ctx.world().isClientSide) {
            DamageSource source = ctx.caster() != null
                    ? MagicDamageSource.causeDirectMagicDamage(ctx.caster(), EBDamageSources.SHOCK)
                    : target.damageSources().magic();
            EntityUtil.attackEntityWithoutKnockback(target, source, damage);
            return;
        }

        Vec3 relative = ctx.caster() != null ? origin.subtract(ctx.caster().position()) : origin;
        ParticleBuilder.create(EBParticles.BEAM).entity(ctx.caster()).pos(relative).target(target)
                .color(BEAM_R, BEAM_G, BEAM_B).spawn(ctx.world());

        if (ctx.castingTicks() % 3 == 0) spawnArc(ctx, origin, target);

        for (int i = 0; i < 5; i++) {
            ParticleBuilder.create(EBParticles.SPARK, target).spawn(ctx.world());
        }
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        if (!ctx.world().isClientSide) return true;

        // The arc does not reach full range when it has a free end
        double freeRange = 0.8 * ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));

        if (ctx.caster() != null) {
            Vec3 relative = origin.subtract(ctx.caster().position());
            ParticleBuilder.create(EBParticles.BEAM).entity(ctx.caster()).pos(relative).length(freeRange)
                    .color(BEAM_R, BEAM_G, BEAM_B).spawn(ctx.world());
            if (ctx.castingTicks() % 4 == 0) {
                ParticleBuilder.create(EBParticles.LIGHTNING).entity(ctx.caster()).pos(relative).length(freeRange)
                        .spawn(ctx.world());
            }
        } else {
            Vec3 end = origin.add(direction.scale(freeRange));
            ParticleBuilder.create(EBParticles.BEAM).pos(origin).target(end)
                    .color(BEAM_R, BEAM_G, BEAM_B).spawn(ctx.world());
            if (ctx.castingTicks() % 4 == 0) {
                ParticleBuilder.create(EBParticles.LIGHTNING).pos(origin).target(end).spawn(ctx.world());
            }
        }
        return true;
    }

    @Override
    protected void playSound(Level world, LivingEntity entity, int castTicks, int duration) {
        this.playSoundLoop(world, entity, castTicks);
    }

    @Override
    protected void playSound(Level world, double x, double y, double z, int ticksInUse, int duration) {
        this.playSoundLoop(world, x, y, z, ticksInUse, duration);
    }

    @Override
    public boolean isInstantCast() {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.LIGHTNING, SpellTypes.ATTACK, SpellAction.POINT, 15, 15, 70)
                .add(DefaultProperties.RANGE, 10F)
                .add(PRIMARY_DAMAGE, 5F)
                .add(SECONDARY_DAMAGE, 4F)
                .add(TERTIARY_DAMAGE, 3F)
                .add(SECONDARY_RANGE, 5F)
                .add(TERTIARY_RANGE, 5F)
                .add(SECONDARY_MAX_TARGETS, 5)
                .add(TERTIARY_MAX_TARGETS, 2)
                .build();
    }
}
