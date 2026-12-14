package com.binaris.wizardry.content.entity.projectile;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.projectile.MagicProjectileEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

/// A wide spinning disc of lightning that flies straight (no gravity, no drag), cuts through every creature in its
/// path and only stops when it hits a block or its 30-tick lifetime runs out.
public class LightningDiscEntity extends MagicProjectileEntity {

    public LightningDiscEntity(EntityType<LightningDiscEntity> entityType, Level level) {
        super(entityType, level);
    }

    public LightningDiscEntity(Level level) {
        super(EBEntities.LIGHTNING_DISC.get(), level);
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide) {
            for (int i = 0; i < 8; i++) {
                ParticleBuilder.create(EBParticles.SPARK).pos(getX() + random.nextFloat() * 2 - 1, getY(),
                        getZ() + random.nextFloat() * 2 - 1).spawn(level());
            }
        }

        // Cancels out the drag applied by ThrowableProjectile
        this.setDeltaMovement(this.getDeltaMovement().scale(1 / 0.99));
    }

    @Override
    public int getLifeTime() {
        return 30;
    }

    @Override
    public float getDamage(@NotNull EntityHitResult result) {
        return Spells.LIGHTNING_DISC.property(DefaultProperties.DAMAGE);
    }

    @Override
    public ResourceKey<DamageType> getDamageType(@NotNull EntityHitResult result) {
        return EBDamageSources.SHOCK;
    }

    @Override
    public @NotNull SoundEvent getSoundEvent(HitResult result) {
        return EBSounds.ENTITY_LIGHTNING_DISC_HIT.get();
    }

    @Override
    public float getSeekingStrength() {
        return Spells.LIGHTNING_DISC.property(DefaultProperties.SEEKING_STRENGTH);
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
