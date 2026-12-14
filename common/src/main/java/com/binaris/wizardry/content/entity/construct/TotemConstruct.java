package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.construct.ScaledConstructEntity;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.core.ClientSpellSoundManager;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;

/// Shared base for the withering and radiant totems: a small floating cube whose area of effect is a sphere around
/// it, wider with the blast modifier, while the entity itself stays 1x1. Each tick it locks onto a limited number of
/// creatures, one more for every tier of potency.
///
/// The damage multiplier is synced because the client also works out the targets, to draw the beams to them.
///
/// [com.binaris.wizardry.api.content.entity.construct.MagicConstructEntity#tick()] discards a construct when its
/// lifetime ends without calling [#despawn()], so this class checks the lifetime first and calls it, which is where
/// the totems do their last effect.
public abstract class TotemConstruct extends ScaledConstructEntity {
    private static final EntityDataAccessor<Float> POTENCY = SynchedEntityData.defineId(TotemConstruct.class, EntityDataSerializers.FLOAT);
    private static final int PERIMETER_PARTICLE_DENSITY = 6;

    protected TotemConstruct(EntityType<?> type, Level world) {
        super(type, world);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(POTENCY, 1f);
    }

    /// Syncs [#damageMultiplier] to clients. Called by the spell before the totem is added to the world.
    public void syncPotency() {
        this.entityData.set(POTENCY, damageMultiplier);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (POTENCY.equals(key)) this.damageMultiplier = this.entityData.get(POTENCY);
        super.onSyncedDataUpdated(key);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        syncPotency();
    }

    @Override
    protected boolean shouldScaleWidth() {
        return false;
    }

    @Override
    protected boolean shouldScaleHeight() {
        return false;
    }

    /// The radius of the area of effect before the blast modifier.
    protected abstract int getBaseEffectRadius();

    protected abstract int getBaseMaxTargets();

    protected abstract SoundEvent getAmbientSound();

    /// The colour and fade colour of the dust particles.
    protected abstract int getParticleColour();

    protected abstract int getParticleFade();

    /// The actual work of the totem, on both sides. `radius` already includes the blast modifier.
    protected abstract void tickTotem(double radius, int maxTargets);

    public double getEffectRadius() {
        return getBaseEffectRadius() * sizeMultiplier;
    }

    @Override
    public void tick() {
        if (lifetime != -1 && tickCount > lifetime) {
            despawn();
            return;
        }

        if (level().isClientSide && tickCount == 1) {
            ClientSpellSoundManager.playMovingSound(this, getAmbientSound(), SoundSource.PLAYERS, 1, 1, true);
        }

        super.tick();

        double radius = getEffectRadius();

        if (level().isClientSide) spawnParticles(radius);

        int maxTargets = getBaseMaxTargets() + (int) ((damageMultiplier - 1) / EBServerConfig.POTENCY_INCREASE_PER_TIER.get());
        tickTotem(radius, maxTargets);
    }

    private void spawnParticles(double radius) {
        ParticleBuilder.create(EBParticles.DUST, random, getX(), getY() + 0.2, getZ(), 0.3, false)
                .velocity(0, -0.02 - random.nextFloat() * 0.01, 0).color(getParticleColour()).fade(getParticleFade()).spawn(level());

        for (int i = 0; i < PERIMETER_PARTICLE_DENSITY; i++) {
            float angle = Mth.TWO_PI / PERIMETER_PARTICLE_DENSITY * (i + random.nextFloat());
            double x = getX() + radius * Mth.sin(angle);
            double z = getZ() + radius * Mth.cos(angle);

            Integer y = BlockUtil.getNearestSurface(level(), BlockPos.containing(x, getY(), z), Direction.UP, 5, true,
                    BlockUtil.SurfaceCriteria.COLLIDABLE);

            if (y != null) {
                ParticleBuilder.create(EBParticles.DUST).pos(x, y, z).velocity(0, 0.01, 0)
                        .color(getParticleColour()).fade(getParticleFade()).spawn(level());
            }
        }
    }

    protected static boolean isLiving(LivingEntity entity) {
        return !(entity instanceof ArmorStand);
    }

    /// Damage ticks are timed by each target's own tick count, once per invulnerability period.
    protected static boolean shouldDamage(LivingEntity target) {
        return target.invulnerableDuration > 0 && target.tickCount % target.invulnerableDuration == 1;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double d = 64 * getViewScale();
        return distance < d * d;
    }
}
