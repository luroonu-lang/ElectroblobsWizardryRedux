package com.binaris.wizardry.content.entity.living;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/// An invulnerable copy of its caster created by the Decoy spell. It wanders around aimlessly, wears copies of the
/// caster's equipment and is drawn with the caster's look (see `DecoyRenderer`). It vanishes when its lifetime runs out
/// or its caster dies or leaves.
public class Decoy extends PathfinderMob {
    private static final EntityDataAccessor<Integer> CASTER_ID = SynchedEntityData.defineId(Decoy.class, EntityDataSerializers.INT);
    private static final byte DESPAWN_EVENT = 101;
    @Nullable
    private UUID casterUUID;
    private int lifetime = 600;

    public Decoy(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public Decoy(Level level, LivingEntity caster, int lifetime) {
        this(EBEntities.DECOY.get(), level, caster, lifetime);
    }

    protected Decoy(EntityType<? extends PathfinderMob> type, Level level, LivingEntity caster, int lifetime) {
        this(type, level);
        this.casterUUID = caster.getUUID();
        this.entityData.set(CASTER_ID, caster.getId());
        this.lifetime = lifetime;

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setItemSlot(slot, caster.getItemBySlot(slot).copy());
            this.setDropChance(slot, 0);
        }

        // Ignores the show names setting, since that would let players spot decoys easily: player decoys always show
        // their caster's name and other decoys show nothing
        if (caster instanceof Player) {
            this.setCustomName(caster.getName());
            this.setCustomNameVisible(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.25D).add(Attributes.MAX_HEALTH, 20.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CASTER_ID, -1);
    }

    @Override
    protected void registerGoals() {
        // Decoys just wander around aimlessly, watching anything living
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, LivingEntity.class, 6.0F));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Nullable
    public LivingEntity getCaster() {
        return level().getEntity(entityData.get(CASTER_ID)) instanceof LivingEntity living ? living : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        LivingEntity caster = getCaster();

        // After a reload the entity id is stale, so find the caster again by UUID
        if (caster == null && casterUUID != null && level() instanceof ServerLevel server
                && server.getEntity(casterUUID) instanceof LivingEntity living) {
            this.entityData.set(CASTER_ID, living.getId());
            caster = living;
        }

        if (caster == null || !caster.isAlive() || this.tickCount > lifetime) vanish();
    }

    /// Removes the decoy, with a puff of particles on the client.
    protected void vanish() {
        level().broadcastEntityEvent(this, DESPAWN_EVENT);
        this.discard();
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id != DESPAWN_EVENT) {
            super.handleEntityEvent(id);
            return;
        }

        for (int i = 0; i < 20; i++) {
            ParticleBuilder.create(EBParticles.DUST)
                    .pos(getX() + (random.nextDouble() - 0.5) * getBbWidth(), getY() + random.nextDouble() * getBbHeight(),
                            getZ() + (random.nextDouble() - 0.5) * getBbWidth())
                    .time(40).color(0.2f, 1.0f, 0.8f).shaded(true).spawn(level());
        }
    }

    @Override
    public boolean isInvulnerableTo(@NotNull DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isCrouching() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public int getExperienceReward() {
        return 0;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (casterUUID != null) tag.putUUID("CasterUUID", casterUUID);
        tag.putInt("Lifetime", lifetime);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("CasterUUID")) casterUUID = tag.getUUID("CasterUUID");
        if (tag.contains("Lifetime")) lifetime = tag.getInt("Lifetime");
    }
}
