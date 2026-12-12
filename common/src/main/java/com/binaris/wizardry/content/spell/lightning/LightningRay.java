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
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Continuous stream of lightning that damages the target every [#DAMAGE_INTERVAL] ticks while channelling.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class LightningRay extends RaySpell {
    /// Ticks between each damage pulse while channelling.
    private static final int DAMAGE_INTERVAL = 10;

    public LightningRay() {
        this.aimAssist(0.6f);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof LivingEntity target)) return true;

        if (!ctx.world().isClientSide) {
            if (ctx.castingTicks() % DAMAGE_INTERVAL == 0) {
                DamageSource source = ctx.caster() != null
                        ? MagicDamageSource.causeDirectMagicDamage(ctx.caster(), EBDamageSources.SHOCK)
                        : target.damageSources().magic();
                EntityUtil.attackEntityWithoutKnockback(target, source,
                        ctx.modifiers().get(SpellModifiers.POTENCY, property(DefaultProperties.DAMAGE)));
            }
            return true;
        }

        if (ctx.castingTicks() % 3 == 0) {
            ParticleBuilder.create(EBParticles.LIGHTNING).entity(ctx.caster())
                    .pos(ctx.caster() != null ? origin.subtract(ctx.caster().position()) : origin)
                    .target(target).spawn(ctx.world());
        }
        for (int i = 0; i < 5; i++) {
            ParticleBuilder.create(EBParticles.SPARK, target).spawn(ctx.world());
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        if (ctx.world().isClientSide && ctx.castingTicks() % 4 == 0) {
            // The arc does not reach full range when it has a free end
            double freeRange = 0.8 * ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));

            if (ctx.caster() != null) {
                ParticleBuilder.create(EBParticles.LIGHTNING).entity(ctx.caster())
                        .pos(origin.subtract(ctx.caster().position())).length(freeRange).spawn(ctx.world());
            } else {
                ParticleBuilder.create(EBParticles.LIGHTNING).pos(origin)
                        .target(origin.add(direction.scale(freeRange))).spawn(ctx.world());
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
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.LIGHTNING, SpellTypes.ATTACK, SpellAction.POINT, 5, 0, 0)
                .add(DefaultProperties.RANGE, 10F)
                .add(DefaultProperties.DAMAGE, 3F)
                .build();
    }
}
