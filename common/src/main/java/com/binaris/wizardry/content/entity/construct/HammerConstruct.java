package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.construct.MagicConstructEntity;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.item.LightningHammerItem;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.lightning.LightningHammer;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.core.networking.ScreenShakeHelper;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/// The lightning hammer: it falls from the sky (or is thrown), hurts whatever it falls on, and when it lands calls
/// down a lightning bolt and keeps zapping the creatures around it until its lifetime runs out.
///
/// Its caster can pick it up with an empty main hand while wearing the ring of the hammer, getting a
/// [LightningHammerItem] that lasts for the rest of the hammer's lifetime.
public class HammerConstruct extends MagicConstructEntity {
    private static final EntityDataAccessor<Boolean> SPIN = SynchedEntityData.defineId(HammerConstruct.class, EntityDataSerializers.BOOLEAN);

    public HammerConstruct(EntityType<?> type, Level world) {
        super(type, world);
        this.noPhysics = false;
        this.noCulling = true;
    }

    public HammerConstruct(Level world) {
        this(EBEntities.LIGHTNING_HAMMER.get(), world);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SPIN, false);
    }

    public boolean isSpinning() {
        return entityData.get(SPIN);
    }

    public void setSpinning(boolean spin) {
        entityData.set(SPIN, spin);
    }

    @Override
    public void tick() {
        // MagicConstructEntity discards without calling despawn(), which plays the explosion here
        if (lifetime != -1 && tickCount > lifetime) {
            despawn();
            return;
        }

        super.tick();

        if (level().isClientSide && tickCount % 3 == 0) {
            ParticleBuilder.create(EBParticles.SPARK)
                    .pos(getX() - 0.5 + random.nextDouble(), getY() + 2 * random.nextDouble(), getZ() - 0.5 + random.nextDouble())
                    .spawn(level());
        }

        xRotO = getXRot();
        setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.98));

        if (onGround()) {
            setDeltaMovement(getDeltaMovement().multiply(0.7, -0.5, 0.7));
            setXRot(0);
            xRotO = 0;
            if (!level().isClientSide) setSpinning(false);

            if (!level().isClientSide) attackNearby();

        } else {
            if (isSpinning()) setXRot(getXRot() + 15);

            if (!level().isClientSide) {
                float damage = Spells.LIGHTNING_HAMMER.property(DefaultProperties.DIRECT_DAMAGE) * damageMultiplier;
                List<Entity> collided = level().getEntities(this, getBoundingBox(), e -> e instanceof LivingEntity);
                for (Entity entity : collided) {
                    entity.hurt(MagicDamageSource.causeIndirectMagicDamage(this, getCaster(), EBDamageSources.SHOCK), damage);
                }
            }
        }
    }

    /// Zaps the closest creatures around the landed hammer, each on its own timer.
    private void attackNearby() {
        double range = Spells.LIGHTNING_HAMMER.property(DefaultProperties.EFFECT_RADIUS);
        List<LivingEntity> targets = EntityUtil.getLivingWithinRadius(range, getX(), getY() + 1, getZ(), level());

        int maxTargets = Spells.LIGHTNING_HAMMER.property(LightningHammer.SECONDARY_MAX_TARGETS);
        while (targets.size() > maxTargets) targets.remove(targets.size() - 1);

        int interval = Math.max(1, Spells.LIGHTNING_HAMMER.property(LightningHammer.ATTACK_INTERVAL));
        float damage = Spells.LIGHTNING_HAMMER.property(DefaultProperties.SPLASH_DAMAGE) * damageMultiplier;

        for (LivingEntity target : targets) {
            if (target instanceof ArmorStand || !isValidTarget(target) || target.tickCount % interval != 0) continue;

            ParticleBuilder.create(EBParticles.LIGHTNING).pos(getX(), getY() + getBbHeight() - 0.1, getZ())
                    .target(target).allowServer(true).spawn(level());
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, target.getX(), target.getY() + target.getBbHeight(), target.getZ(),
                        8, 0.5, 0.5, 0.5, 0);
            }

            target.playSound(EBSounds.ENTITY_HAMMER_ATTACK.get(), 1, random.nextFloat() * 0.4f + 1.5f);

            LivingEntity caster = getCaster();
            if (caster != null) {
                EntityUtil.attackEntityWithoutKnockback(target, MagicDamageSource.causeIndirectMagicDamage(this, caster, EBDamageSources.SHOCK), damage);
                Vec3 push = target.position().subtract(position()).normalize();
                target.knockback(0.4, -push.x, -push.z);
            } else {
                target.hurt(damageSources().magic(), damage);
            }
        }
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, @NotNull DamageSource source) {
        if (level().isClientSide) {
            BlockState state = level().getBlockState(BlockPos.containing(getX(), getY() - 0.5, getZ()));
            if (!state.isAir()) {
                for (int i = 0; i < 40; i++) {
                    double x = getX() - 1 + 2 * random.nextDouble();
                    double z = getZ() - 1 + 2 * random.nextDouble();
                    level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), x, getY(), z, x - getX(), 0, z - getZ());
                }
            }
        } else {
            // Only when it really fell from the sky, rather than the block under it being broken
            if (fallDistance > 10) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level());
                if (bolt != null) {
                    bolt.moveTo(getX(), getY(), getZ());
                    level().addFreshEntity(bolt);
                }
                ScreenShakeHelper.sendScreenShakeNear(level(), position(), 10, 6F, 6);
            }
            playSound(EBSounds.ENTITY_HAMMER_LAND.get(), 1, 0.6f);
        }
        return false;
    }

    @Override
    public void despawn() {
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 0, 0, 0);
        } else {
            playSound(EBSounds.ENTITY_HAMMER_EXPLODE.get(), 1, 1);
        }
        super.despawn();
    }

    @Override
    public @NotNull InteractionResult interact(@NotNull Player player, @NotNull InteractionHand hand) {
        if (player == getCaster() && hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty() && tickCount > 10
                && ArtifactChannel.isEquipped(player, EBItems.RING_HAMMER.get())) {
            if (!level().isClientSide) {
                ItemStack hammer = LightningHammerItem.create(level(), lifetime == -1 ? -1 : lifetime - tickCount, damageMultiplier);
                player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.interact(player, hand);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSpinning(tag.getBoolean("Spin"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Spin", isSpinning());
    }
}
