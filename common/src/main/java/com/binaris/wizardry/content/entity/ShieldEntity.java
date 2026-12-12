package com.binaris.wizardry.content.entity;

import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Invisible barrier that floats in front of a player casting [com.binaris.wizardry.content.spell.healing.Shield].
/// Projectiles collide with it (and bounce off, since [#hurt] always fails) and melee attacks aimed at the caster hit
/// it instead. The shield follows its owner every tick on both sides (the owner's id is synced) and removes itself as
/// soon as the owner stops using a casting item, or after its [#setLifetime] runs out. It is never saved to disk.
public class ShieldEntity extends Entity {
    private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(ShieldEntity.class, EntityDataSerializers.INT);
    /// Ticks left for a shield that isn't tied to a held casting item (e.g. one raised by the auto-shield amulet).
    /// Negative means the shield lasts while its owner keeps using a casting item.
    private int lifetime = -1;

    public ShieldEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public ShieldEntity(Level level, Player owner) {
        this(EBEntities.SHIELD.get(), level);
        this.entityData.set(OWNER_ID, owner.getId());
        followOwner(owner, 1);
    }

    public void setLifetime(int lifetime) {
        this.lifetime = lifetime;
    }

    @Nullable
    public Player getOwner() {
        Entity entity = level().getEntity(entityData.get(OWNER_ID));
        return entity instanceof Player player ? player : null;
    }

    private void followOwner(Player owner, double distance) {
        Vec3 look = owner.getLookAngle();
        this.moveTo(owner.getX() + look.x * distance, owner.getY() + 1 + look.y * distance,
                owner.getZ() + look.z * distance, owner.getYHeadRot(), owner.getXRot());
    }

    @Override
    public void tick() {
        Player owner = getOwner();

        if (owner == null || !owner.isAlive()) {
            if (!level().isClientSide) this.discard();
            return;
        }

        followOwner(owner, 0.3);

        if (level().isClientSide) return;

        if (lifetime >= 0) {
            if (lifetime-- == 0) this.discard();
        } else if (!owner.isUsingItem() || !(owner.getUseItem().getItem() instanceof ICastItem)) {
            this.discard();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        // The shield moves itself every tick, so ignore the (laggy) server position updates
        if (getOwner() == null) {
            this.setPos(x, y, z);
            this.setRot(yRot, xRot);
        }
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float damage) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile && !level().isClientSide) {
            level().playSound(null, direct.getX(), direct.getY(), direct.getZ(), EBSounds.ENTITY_SHIELD_DEFLECT.get(),
                    SoundSource.PLAYERS, 0.3f, 1.3f);
        }
        super.hurt(source, damage);
        return false;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public @NotNull SoundSource getSoundSource() {
        return SoundSource.PLAYERS;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(OWNER_ID, -1);
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
    }
}
