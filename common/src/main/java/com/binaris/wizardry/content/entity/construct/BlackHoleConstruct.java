package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.content.entity.construct.ScaledConstructEntity;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Pulls every valid living target within twice its height towards its centre and damages those that get within two
/// blocks. The 1.12 Charm of the Black Hole (sucking in blocks) is not ported yet.
public class BlackHoleConstruct extends ScaledConstructEntity {
    private static final double SUCTION_STRENGTH = 0.075;
    private static final int RAY_COUNT = 30;

    /// Per-ray random values used by the renderer (purely visual, so each side rolls its own).
    public int[] randomiser = new int[RAY_COUNT];
    public int[] randomiser2 = new int[RAY_COUNT];

    public BlackHoleConstruct(EntityType<?> type, Level level) {
        super(type, level);
        for (int i = 0; i < RAY_COUNT; i++) {
            randomiser[i] = random.nextInt(10);
            randomiser2[i] = random.nextInt(10);
        }
        // Here rather than in the other constructor so the client, which uses this one, gets the same size
        float radius = Spells.BLACK_HOLE.property(DefaultProperties.EFFECT_RADIUS);
        this.setBaseSize(radius * 2, radius);
    }

    public BlackHoleConstruct(Level level) {
        this(EBEntities.BLACK_HOLE.get(), level);
    }

    @Override
    public void tick() {
        super.tick();

        // Finishes 40 ticks before the end so the particles disappear at the same time as the construct
        if (level().isClientSide && this.tickCount + 40 < this.lifetime) {
            for (int i = 0; i < 5; i++) {
                level().addParticle(ParticleTypes.PORTAL, getX(), getY(), getZ(), (random.nextDouble() - 0.5D) * 4.0D,
                        (random.nextDouble() - 0.5D) * 4.0D - 1, (random.nextDouble() - 0.5D) * 4.0D);
            }
        }

        if (this.lifetime - this.tickCount == 75) {
            this.playSound(EBSounds.ENTITY_BLACK_HOLE_VANISH.get(), 1.5f, 1.0f);
        } else if (this.tickCount % 80 == 1 && this.tickCount + 80 < this.lifetime) {
            this.playSound(EBSounds.ENTITY_BLACK_HOLE_AMBIENT.get(), 1.5f, 1.0f);
        }

        if (level().isClientSide) return;

        double radius = 2 * getBbHeight();

        for (LivingEntity target : EntityUtil.getLivingWithinRadius(radius, getX(), getY(), getZ(), level())) {
            if (!this.isValidTarget(target)) continue;

            // If the target can't be moved, it isn't sucked in but is still damaged if it gets too close
            if (!(target instanceof Player player && (player.isCreative() || player.isSpectator()))) {
                Vec3 motion = target.getDeltaMovement();
                // Cancels gravity so targets float towards the centre
                double vy = target.isNoGravity() ? motion.y : motion.y + 0.08;
                target.setDeltaMovement(pull(getX(), target.getX(), motion.x), pull(getY(), target.getY(), vy),
                        pull(getZ(), target.getZ(), motion.z));
                // Player motion is handled on that player's client, so it needs syncing
                target.hurtMarked = true;
            }

            if (this.distanceTo(target) <= 2) {
                MagicDamageSource.causeMagicDamage(this, target, 2 * damageMultiplier, EBDamageSources.MAGIC);
            }
        }
    }

    private static double pull(double centre, double position, double velocity) {
        if (centre > position && velocity < 1) return velocity + SUCTION_STRENGTH;
        if (centre < position && velocity > -1) return velocity - SUCTION_STRENGTH;
        return velocity;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getIntArray("randomiser").length == RAY_COUNT) randomiser = tag.getIntArray("randomiser");
        if (tag.getIntArray("randomiser2").length == RAY_COUNT) randomiser2 = tag.getIntArray("randomiser2");
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("randomiser", randomiser);
        tag.putIntArray("randomiser2", randomiser2);
    }
}
