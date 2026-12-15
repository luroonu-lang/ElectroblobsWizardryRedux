package com.binaris.wizardry.content.spell.fire;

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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/// Makes the block the caster aims at explode, hurting every creature within the blast radius. The damage falls off by
/// 4 points per block of distance from the centre of the block.
///
/// Like in 1.12.2, the ray passes through creatures, so aiming at a mob detonates the ground behind it.
public class Detonate extends RaySpell {
    public Detonate() {
        this.soundValues(4, 0.7f, 0.14f);
        this.ignoreLivingEntities(true);
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        Vec3 centre = Vec3.atCenterOf(blockHit.getBlockPos());

        if (ctx.world().isClientSide) {
            ctx.world().addParticle(ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y, centre.z, 0, 0, 0);
            return true;
        }

        List<LivingEntity> targets = EntityUtil.getLivingWithinRadius(ctx.modifiers().get(SpellModifiers.BLAST, property(DefaultProperties.BLAST_RADIUS)),
                centre.x, centre.y, centre.z, ctx.world());

        for (LivingEntity target : targets) {
            // The distance itself, not its square: with the square, nothing more than 1.7 blocks away was hurt
            float damage = Math.max(property(DefaultProperties.DAMAGE) - (float) Math.sqrt(target.distanceToSqr(centre)) * 4, 0);
            if (damage <= 0) continue;

            DamageSource source = ctx.caster() != null ? MagicDamageSource.causeDirectMagicDamage(ctx.caster(), EBDamageSources.BLAST)
                    : target.damageSources().magic();
            target.hurt(source, damage * ctx.modifiers().getFactor(SpellModifiers.POTENCY));
        }
        return true;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        return false;
    }

    @Override
    protected void spawnParticle(CastContext ctx, double x, double y, double z, double vx, double vy, double vz) {
        ctx.world().addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.FIRE, SpellTypes.ATTACK, SpellAction.POINT, 45, 0, 50)
                .add(DefaultProperties.RANGE, 16F)
                .add(DefaultProperties.DAMAGE, 12F)
                .add(DefaultProperties.BLAST_RADIUS, 3F)
                .build();
    }
}
