package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.construct.ScaledConstructEntity;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/// A dark cloud that hangs over an area and strikes the creatures below it with lightning every so often.
///
/// With Lokenzen's ring (ring of the stormcloud) it drifts towards the nearest target and each strike adds two
/// seconds to its lifetime, as the ring's description says. (The 1.12 code took the two seconds off instead.)
///
/// Strikes are timed by each target's own tick count so they don't all get hit at once. The lightning particle is
/// sent from the server, so it lines up with the damage.
public class StormcloudConstruct extends ScaledConstructEntity {
    private static final int STRIKE_INTERVAL = 150;

    public StormcloudConstruct(EntityType<?> type, Level world) {
        super(type, world);
        this.setBaseSize(Spells.STORMCLOUD.property(DefaultProperties.EFFECT_RADIUS) * 2, 2);
    }

    public StormcloudConstruct(Level world) {
        this(EBEntities.STORMCLOUD.get(), world);
    }

    @Override
    protected boolean shouldScaleHeight() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 motion = getDeltaMovement();
        this.move(MoverType.SELF, new Vec3(motion.x, 0, motion.z));

        if (level().isClientSide) {
            // Keeps the cloud density the same whatever the size
            float areaFactor = (getBbWidth() * getBbWidth()) / 36;
            for (int i = 0; i < 2 * areaFactor; i++) {
                // Not ParticleBuilder.create(type, entity): that spreads particles over the width vertically too
                double x = getX() + (random.nextDouble() - 0.5) * getBbWidth();
                double y = getY() + random.nextDouble() * getBbHeight();
                double z = getZ() + (random.nextDouble() - 0.5) * getBbWidth();
                ParticleBuilder.create(EBParticles.CLOUD).pos(x, y, z).color(0.3f, 0.3f, 0.3f).shaded(true).spawn(level());
            }
            return;
        }

        boolean ringActive = getCaster() instanceof Player player && ArtifactChannel.isEquipped(player, EBItems.RING_STORMCLOUD.get());

        List<LivingEntity> targets = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(0, -10, 0));
        targets.removeIf(t -> !isValidTarget(t));

        float damage = Spells.STORMCLOUD.property(DefaultProperties.DAMAGE) * damageMultiplier;

        for (LivingEntity target : targets) {
            if (target.tickCount % STRIKE_INTERVAL != 0) continue;

            EntityUtil.attackEntityWithoutKnockback(target, MagicDamageSource.causeIndirectMagicDamage(this, getCaster(), EBDamageSources.SHOCK), damage);

            ParticleBuilder.create(EBParticles.LIGHTNING).pos(target.getX(), getY() + getBbHeight() / 2, target.getZ())
                    .target(target).scale(2).allowServer(true).spawn(level());

            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, target.getX(), target.getY() + target.getBbHeight(), target.getZ(),
                        8, 0.5, 0.5, 0.5, 0);
            }

            target.playSound(EBSounds.ENTITY_STORMCLOUD_THUNDER.get(), 1, 1.6f);
            target.playSound(EBSounds.ENTITY_STORMCLOUD_ATTACK.get(), 1, 1);

            if (ringActive && lifetime > 0) setLifetime(lifetime + 40);
        }

        if (ringActive) {
            EntityUtil.getLivingWithinRadius(getBbWidth() * 3, getX(), getY(), getZ(), level()).stream()
                    .filter(this::isValidTarget)
                    .min(Comparator.comparingDouble(this::distanceToSqr))
                    .ifPresent(e -> {
                        Vec3 vel = e.position().subtract(position()).normalize().scale(0.2);
                        setDeltaMovement(vel.x, 0, vel.z);
                    });
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }
}
