package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/// Slows down time for every entity around the user: they only get to tick once every few ticks (once every 6 ticks
/// at strength I, 4 more per level), or not at all if the user wears the Charm of Time Stop. Players and other users of
/// the effect are not affected.
///
/// The 1.12.2 version set `Entity#updateBlocked`, which doesn't exist any more; instead the server skips the ticks in
/// `LevelMixin` (`Level#guardEntityTick`), and client-side interpolation smooths out the movement. The time-slowing
/// shader is not ported.
public class SlowTimeMobEffect extends MagicMobEffect {
    /// Entities whose tick is skipped, and the game time of the tick to skip. Server side only.
    private static final Map<Entity, Long> BLOCKED_TICKS = new WeakHashMap<>();

    public SlowTimeMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x5be3bb);
    }

    /// Called by `LevelMixin`: whether the given entity should skip this tick.
    public static boolean isTickBlocked(Entity entity) {
        Long blockedTick = BLOCKED_TICKS.get(entity);
        return blockedTick != null && blockedTick == entity.level().getGameTime();
    }

    @Override
    public void onTick(LivingEntity host, Level level, MobEffectContext context) {
        int strength = context.getEffect().getAmplifier();
        boolean stopTime = host instanceof Player player && ArtifactChannel.isEquipped(player, EBItems.CHARM_STOP_TIME.get());
        int interval = strength * 4 + 6;
        double radius = Spells.SLOW_TIME.property(DefaultProperties.EFFECT_RADIUS);

        List<Entity> targets = EntityUtil.getEntitiesWithinRadius(radius, host.getX(), host.getY(), host.getZ(), level, Entity.class);
        targets.removeIf(target -> target == host || target instanceof Player
                || (target instanceof LivingEntity living && living.hasEffect(this)) // Other users are unaffected
                || target == host.getVehicle() || host.hasPassenger(target)
                || (target instanceof AbstractArrow && target.isInWall()));

        if (!level.isClientSide) {
            // Decided for the next tick so every entity gets the same treatment, whatever order they tick in
            if (stopTime || (host.tickCount + 1) % interval != 0) {
                long nextTick = level.getGameTime() + 1;
                targets.forEach(target -> BLOCKED_TICKS.put(target, nextTick));
            }
            return;
        }

        if (host.tickCount % 2 != 0) return;
        for (Entity target : targets) {
            int lifetime = 15;
            double dx = (level.random.nextDouble() - 0.5) * 2 * target.getBbWidth();
            double dy = (level.random.nextDouble() - 0.5) * 2 * target.getBbWidth();
            double dz = (level.random.nextDouble() - 0.5) * 2 * target.getBbWidth();
            double y = target instanceof Projectile ? target.getY() + dy : target.getY() + target.getBbHeight() / 2 + dy;
            ParticleBuilder.create(EBParticles.DUST).pos(target.getX() + dx, y, target.getZ() + dz)
                    .velocity(-dx / lifetime, -dy / lifetime, -dz / lifetime).color(0x5be3bb).time(lifetime).spawn(level);
        }
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }
}
