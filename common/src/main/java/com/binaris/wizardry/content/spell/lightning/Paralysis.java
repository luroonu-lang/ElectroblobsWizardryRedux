package com.binaris.wizardry.content.spell.lightning;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.event.EBLivingHurtEvent;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.effect.AerialPrisonMobEffect;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Shocks the target and paralyses it. Paralysed creatures snap out of it if they take damage that would bring them to
/// [#CRITICAL_HEALTH] or less. Players are paralysed for a shorter time.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Paralysis extends RaySpell {
    public static final SpellProperty<Float> CRITICAL_HEALTH = SpellProperty.floatProperty("critical_health", 4F);
    public static final SpellProperty<Float> PLAYER_EFFECT_DURATION_MULTIPLIER = SpellProperty.floatProperty("player_effect_duration_multiplier", 0.5F);
    /// Small offset that keeps the scorch mark from z-fighting with the block.
    private static final double ANTI_Z_FIGHTING_OFFSET = 0.005;

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof LivingEntity target)) return false;

        if (ctx.world().isClientSide) {
            Vec3 pos = ctx.caster() != null ? origin.subtract(ctx.caster().position()) : origin;
            ParticleBuilder.create(EBParticles.BEAM).entity(ctx.caster()).color(0.2f, 0.6f, 1).pos(pos).target(target).spawn(ctx.world());
            ParticleBuilder.create(EBParticles.LIGHTNING).entity(ctx.caster()).pos(pos).target(target).spawn(ctx.world());
            return false;
        }

        DamageSource source = ctx.caster() != null
                ? MagicDamageSource.causeDirectMagicDamage(ctx.caster(), EBDamageSources.SHOCK)
                : target.damageSources().magic();
        target.hurt(source, ctx.modifiers().get(SpellModifiers.POTENCY, property(DefaultProperties.DAMAGE)));

        float durationMultiplier = target instanceof Player ? property(PLAYER_EFFECT_DURATION_MULTIPLIER) : 1;
        int duration = (int) (ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION)) * durationMultiplier);
        target.addEffect(new MobEffectInstance(EBMobEffects.PARALYSIS.get(), duration, 0));

        // Like the original, returning false makes the beam continue to the miss endpoint visually
        return false;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        if (ctx.world().isClientSide && ctx.world().getBlockState(blockHit.getBlockPos()).isSolid()) {
            Vec3 vec = blockHit.getLocation().add(Vec3.atLowerCornerOf(blockHit.getDirection().getNormal()).scale(ANTI_Z_FIGHTING_OFFSET));
            ParticleBuilder.create(EBParticles.SCORCH).pos(vec).face(blockHit.getDirection()).color(0.4f, 0.8f, 1).spawn(ctx.world());
        }
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        if (ctx.world().isClientSide) {
            Vec3 endpoint = origin.add(direction.scale(ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE))));
            ParticleBuilder.create(EBParticles.LIGHTNING).time(4).pos(origin).target(endpoint).scale(0.5f).spawn(ctx.world());
            ParticleBuilder.create(EBParticles.BEAM).color(0.2f, 0.6f, 1).time(4).pos(origin).target(endpoint).spawn(ctx.world());
        }
        return true;
    }

    /// Paralysed creatures snap out of it when damage would take them to critical health, unless an aerial prison holds
    /// them.
    public static void onLivingHurt(EBLivingHurtEvent event) {
        if (event.isCanceled()) return;
        LivingEntity entity = event.getDamagedEntity();
        if (entity.hasEffect(EBMobEffects.PARALYSIS.get()) && !AerialPrisonMobEffect.isImprisoned(entity)
                && entity.getHealth() - event.getAmount() <= Spells.PARALYSIS.property(CRITICAL_HEALTH)) {
            entity.removeEffect(EBMobEffects.PARALYSIS.get());
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.LIGHTNING, SpellTypes.ALTERATION, SpellAction.POINT, 20, 10, 60)
                .add(DefaultProperties.RANGE, 10F)
                .add(DefaultProperties.DAMAGE, 4F)
                .add(DefaultProperties.EFFECT_DURATION, 100)
                .add(CRITICAL_HEALTH, 4F)
                .add(PLAYER_EFFECT_DURATION_MULTIPLIER, 0.5F)
                .build();
    }
}
