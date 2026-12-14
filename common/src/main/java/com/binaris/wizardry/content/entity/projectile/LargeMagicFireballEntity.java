package com.binaris.wizardry.content.entity.projectile;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.projectile.MagicProjectileEntity;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

/// The bigger version of [MagicFireballEntity] shot by the Greater Fireball spell: it hits like a fireball and then
/// explodes (terrain damage and fire only if the shooter is allowed to damage blocks).
public class LargeMagicFireballEntity extends MagicProjectileEntity {
    public static final SpellProperty<Float> EXPLOSION_POWER = SpellProperty.floatProperty("explosion_power", 1F);
    /// Multiplies the explosion power (the caster's blast modifier).
    public float blastMultiplier = 1.0f;

    public LargeMagicFireballEntity(EntityType<LargeMagicFireballEntity> entityType, Level level) {
        super(entityType, level);
    }

    public LargeMagicFireballEntity(Level level) {
        super(EBEntities.LARGE_MAGIC_FIREBALL.get(), level);
    }

    @Override
    public int getLifeTime() {
        return 16;
    }

    @Override
    public float getDamage(@NotNull EntityHitResult result) {
        return Spells.GREATER_FIREBALL.property(DefaultProperties.DAMAGE);
    }

    @Override
    public ResourceKey<DamageType> getDamageType(@NotNull EntityHitResult result) {
        return EBDamageSources.FIRE;
    }

    @Override
    public void onHitTargetExtraEffects(@NotNull EntityHitResult result) {
        // Burns like a regular magic fireball
        result.getEntity().setSecondsOnFire(Spells.FIREBALL.property(DefaultProperties.EFFECT_DURATION));
    }

    @Override
    protected void onHit(@NotNull HitResult result) {
        super.onHit(result);

        if (!level().isClientSide) {
            Entity owner = getOwner();
            boolean terrainDamage = owner instanceof LivingEntity living && EntityUtil.canDamageBlocks(living, level());
            float power = Spells.GREATER_FIREBALL.property(EXPLOSION_POWER) * blastMultiplier;
            level().explode(this, getX(), getY(), getZ(), power, terrainDamage,
                    terrainDamage ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
            this.discard();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) return;

        for (int i = 0; i < 5; i++) {
            double dx = (random.nextDouble() - 0.5) * this.getBbWidth();
            double dy = (random.nextDouble() - 0.5) * this.getBbHeight() + this.getBbHeight() / 2;
            double dz = (random.nextDouble() - 0.5) * this.getBbWidth();
            double v = 0.06;
            ParticleBuilder.create(EBParticles.MAGIC_FIRE)
                    .pos(this.position().add(dx - this.getDeltaMovement().x / 2, dy, dz - this.getDeltaMovement().z / 2))
                    .velocity(-v * dx, -v * dy, -v * dz)
                    .scale(this.getBbWidth() * 2)
                    .time(10)
                    .spawn(this.level());
        }
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        blastMultiplier = tag.contains("blastMultiplier") ? tag.getFloat("blastMultiplier") : 1;
    }

    @Override
    public boolean save(@NotNull CompoundTag tag) {
        tag.putFloat("blastMultiplier", blastMultiplier);
        return super.save(tag);
    }

    @Override
    public boolean canCollideWith(@NotNull Entity entity) {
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
