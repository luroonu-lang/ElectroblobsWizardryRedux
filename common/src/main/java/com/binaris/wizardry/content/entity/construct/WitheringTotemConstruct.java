package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.necromancy.WitheringTotem;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/// Drains health from the nearest enemies with withering beams. When it vanishes it explodes, dealing a fifth of the
/// health it drained (up to a cap) to everything around it and withering them. It grows and turns redder the more it
/// drains; the renderer reads [#getHealthDrained()].
public class WitheringTotemConstruct extends TotemConstruct {
    private static final EntityDataAccessor<Float> HEALTH_DRAINED = SynchedEntityData.defineId(WitheringTotemConstruct.class, EntityDataSerializers.FLOAT);

    public WitheringTotemConstruct(EntityType<?> type, Level world) {
        super(type, world);
    }

    public WitheringTotemConstruct(Level world) {
        this(EBEntities.WITHERING_TOTEM.get(), world);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(HEALTH_DRAINED, 0f);
    }

    public float getHealthDrained() {
        return entityData.get(HEALTH_DRAINED);
    }

    public void addHealthDrained(float health) {
        entityData.set(HEALTH_DRAINED, getHealthDrained() + health);
    }

    @Override
    protected int getBaseEffectRadius() {
        return Spells.WITHERING_TOTEM.property(DefaultProperties.EFFECT_RADIUS);
    }

    @Override
    protected int getBaseMaxTargets() {
        return Spells.WITHERING_TOTEM.property(DefaultProperties.MAX_TARGETS);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return EBSounds.ENTITY_WITHERING_TOTEM_AMBIENT.get();
    }

    @Override
    protected int getParticleColour() {
        return 0xf575f5;
    }

    @Override
    protected int getParticleFade() {
        return 0x382366;
    }

    @Override
    protected void tickTotem(double radius, int maxTargets) {
        List<LivingEntity> nearby = EntityUtil.getLivingWithinRadius(radius, getX(), getY(), getZ(), level());
        nearby.removeIf(e -> !isValidTarget(e) || !isLiving(e));
        nearby.sort(Comparator.comparingDouble(e -> e.distanceToSqr(this)));

        int targetsRemaining = maxTargets;

        while (!nearby.isEmpty() && targetsRemaining > 0) {
            LivingEntity target = nearby.remove(0);

            if (!level().isClientSide && shouldDamage(target)) {
                float damage = Spells.WITHERING_TOTEM.property(DefaultProperties.DAMAGE);
                if (EntityUtil.attackEntityWithoutKnockback(target,
                        MagicDamageSource.causeIndirectMagicDamage(this, getCaster(), EBDamageSources.WITHER), damage)) {
                    addHealthDrained(damage);
                }
            }

            targetsRemaining--;

            if (level().isClientSide) {
                Vec3 centre = getBoundingBox().getCenter();
                Vec3 pos = target.getBoundingBox().getCenter();

                ParticleBuilder.create(EBParticles.BEAM).pos(centre).target(target)
                        .color(0.1f + 0.2f * random.nextFloat(), 0, 0.3f).spawn(level());

                for (int i = 0; i < 3; i++) {
                    ParticleBuilder.create(EBParticles.DUST, random, pos.x, pos.y, pos.z, 0.3, false)
                            .velocity(pos.subtract(centre).normalize().scale(-0.1)).color(0x0c0024).fade(0x610017).spawn(level());
                }
            }
        }
    }

    @Override
    public void despawn() {
        double radius = getEffectRadius();

        if (!level().isClientSide) {
            List<LivingEntity> nearby = EntityUtil.getLivingWithinRadius(radius, getX(), getY(), getZ(), level());
            nearby.removeIf(e -> !isValidTarget(e));

            float damage = Math.min(getHealthDrained() * 0.2f, Spells.WITHERING_TOTEM.property(WitheringTotem.MAX_EXPLOSION_DAMAGE));

            for (LivingEntity target : nearby) {
                if (EntityUtil.attackEntityWithoutKnockback(target,
                        MagicDamageSource.causeIndirectMagicDamage(this, getCaster(), EBDamageSources.MAGIC), damage)) {
                    target.addEffect(new MobEffectInstance(MobEffects.WITHER,
                            Spells.WITHERING_TOTEM.property(DefaultProperties.EFFECT_DURATION),
                            Spells.WITHERING_TOTEM.property(DefaultProperties.EFFECT_STRENGTH)));
                }
            }

            this.playSound(EBSounds.ENTITY_WITHERING_TOTEM_EXPLODE.get(), 1, 1);
        } else {
            ParticleBuilder.create(EBParticles.SPHERE).pos(getBoundingBox().getCenter()).scale((float) radius)
                    .color(0xbe1a53).fade(0x210f4a).spawn(level());
        }

        super.despawn();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(HEALTH_DRAINED, tag.getFloat("healthDrained"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("healthDrained", getHealthDrained());
    }
}
