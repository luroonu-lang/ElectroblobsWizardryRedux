package com.binaris.wizardry.content.spell.healing;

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
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.Direction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Calls down a beam of holy light on the block the caster is pointing at, damaging and burning everything around it.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class CelestialSmite extends RaySpell {
    public static final SpellProperty<Integer> BURN_DURATION = SpellProperty.intProperty("burn_duration", 10);
    /// Small offset that keeps the scorch mark from z-fighting with the ground.
    private static final double ANTI_Z_FIGHTING_OFFSET = 0.005;

    public CelestialSmite() {
        this.ignoreLivingEntities(true);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        Vec3 hit = blockHit.getLocation();

        if (!ctx.world().isClientSide) {
            double radius = ctx.modifiers().get(SpellModifiers.BLAST, property(DefaultProperties.EFFECT_RADIUS));
            float damage = ctx.modifiers().get(SpellModifiers.POTENCY, property(DefaultProperties.DAMAGE));

            for (LivingEntity target : EntityUtil.getLivingWithinRadius(radius, hit.x, hit.y, hit.z, ctx.world())) {
                DamageSource source = ctx.caster() == null ? target.damageSources().magic()
                        : MagicDamageSource.causeDirectMagicDamage(ctx.caster(), EBDamageSources.RADIANT);
                EntityUtil.attackEntityWithoutKnockback(target, source, damage);
                target.setSecondsOnFire(property(BURN_DURATION));
            }
        } else {
            ParticleBuilder.create(EBParticles.BEAM).pos(hit.x, ctx.world().getMaxBuildHeight(), hit.z).target(hit)
                    .scale(8).color(0xffbf00).time(10).spawn(ctx.world());
            ParticleBuilder.create(EBParticles.SPHERE).pos(hit).scale(4).color(0xfff098).spawn(ctx.world());

            if (blockHit.getDirection() == Direction.UP) {
                Vec3 vec = hit.add(0, ANTI_Z_FIGHTING_OFFSET, 0);
                ParticleBuilder.create(EBParticles.SCORCH).pos(vec).face(Direction.UP).scale(3).spawn(ctx.world());
            }
        }

        return true;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.HEALING, SpellTypes.ATTACK, SpellAction.POINT, 100, 25, 200)
                .add(DefaultProperties.RANGE, 40F)
                .add(DefaultProperties.EFFECT_RADIUS, 3)
                .add(DefaultProperties.DAMAGE, 8F)
                .add(BURN_DURATION, 10)
                .build();
    }
}
