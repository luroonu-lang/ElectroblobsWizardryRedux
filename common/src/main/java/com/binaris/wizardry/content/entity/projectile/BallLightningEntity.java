package com.binaris.wizardry.content.entity.projectile;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.projectile.MagicProjectileEntity;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;

/// A slow, crackling orb of lightning that drifts straight ahead (no gravity, no drag) and passes through creatures.
/// Every [#ZAP_INTERVAL] ticks it zaps the [DefaultProperties#MAX_TARGETS] nearest enemies within
/// [DefaultProperties#EFFECT_RADIUS] for [DefaultProperties#DAMAGE]. It fizzles out when it hits a block or after
/// [#LIFETIME] ticks, so a creature that stays next to it the whole way takes at most six zaps.
public class BallLightningEntity extends MagicProjectileEntity {
    public static final int LIFETIME = 60;
    public static final int ZAP_INTERVAL = 10;

    public BallLightningEntity(EntityType<BallLightningEntity> entityType, Level level) {
        super(entityType, level);
    }

    public BallLightningEntity(Level level) {
        super(EBEntities.BALL_LIGHTNING.get(), level);
    }

    @Override
    public void tick() {
        super.tick();

        // Cancels out the drag applied by ThrowableProjectile
        this.setDeltaMovement(this.getDeltaMovement().scale(1 / 0.99));

        if (level().isClientSide) {
            for (int i = 0; i < 3; i++) {
                ParticleBuilder.create(EBParticles.SPARK, random, getX(), getY() + getBbHeight() / 2, getZ(), 0.4).spawn(level());
            }
            ParticleBuilder.create(EBParticles.SPHERE).pos(getX(), getY() + getBbHeight() / 2, getZ()).scale(0.6f)
                    .color(0.6f, 0.8f, 1).time(2).spawn(level());
            return;
        }

        if (tickCount % ZAP_INTERVAL == 0) zap();
    }

    private void zap() {
        double radius = Spells.BALL_LIGHTNING.property(DefaultProperties.EFFECT_RADIUS);
        int maxTargets = Spells.BALL_LIGHTNING.property(DefaultProperties.MAX_TARGETS);
        float damage = Spells.BALL_LIGHTNING.property(DefaultProperties.DAMAGE) * damageMultiplier;
        Vec3 centre = position().add(0, getBbHeight() / 2, 0);

        List<LivingEntity> targets = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius),
                        e -> e.isAlive() && isValidTarget(e) && e.distanceToSqr(centre) <= radius * radius)
                .stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(centre))).limit(maxTargets).toList();
        if (targets.isEmpty()) return;

        for (LivingEntity target : targets) {
            target.hurt(getOwner() == null ? damageSources().magic()
                    : MagicDamageSource.causeIndirectMagicDamage(this, getOwner(), EBDamageSources.SHOCK), damage);
            if (level() instanceof ServerLevel server) {
                // A line of sparks to show where the zap went
                Vec3 to = target.position().add(0, target.getBbHeight() / 2, 0);
                for (int i = 0; i <= 6; i++) {
                    Vec3 point = centre.lerp(to, i / 6.0);
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z, 1, 0.05, 0.05, 0.05, 0);
                }
            }
        }
        level().playSound(null, getX(), getY(), getZ(), EBSounds.ENTITY_BALL_LIGHTNING_ZAP.get(), SoundSource.NEUTRAL,
                0.6f, 1.2f + random.nextFloat() * 0.3f);
    }

    @Override
    public int getLifeTime() {
        return LIFETIME;
    }

    /// Passing straight through a creature does nothing: only the zaps hurt, so the two can't be stacked.
    @Override
    protected void onHitEntity(@NotNull EntityHitResult result) {
    }

    @Override
    public float getDamage(@NotNull EntityHitResult result) {
        return 0;
    }

    @Override
    public ResourceKey<DamageType> getDamageType(@NotNull EntityHitResult result) {
        return EBDamageSources.SHOCK;
    }

    @Override
    public @NotNull SoundEvent getSoundEvent(HitResult result) {
        return EBSounds.ENTITY_BALL_LIGHTNING_ZAP.get();
    }

    @Override
    public boolean doOverpenetration() {
        return true;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }
}
