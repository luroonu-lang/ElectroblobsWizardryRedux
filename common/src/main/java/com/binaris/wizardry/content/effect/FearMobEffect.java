package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/// Frightened creatures can't attack and run away from whoever scared them. The avoid distance grows with the
/// amplifier. Target selection is blocked in `MobMixin`, like [MindTrickMobEffect].
///
/// The 1.12.2 version kept the scarer's UUID in the entity's NBT. Here it's kept in memory only, since the effect is
/// short-lived; after a restart the creature still can't attack but won't flee until it's scared again.
public class FearMobEffect extends MagicMobEffect {
    private static final double BASE_AVOID_DISTANCE = 16;
    private static final double AVOID_DISTANCE_PER_LEVEL = 4;
    private static final int RUN_AWAY_INTERVAL = 50;

    private static final Map<LivingEntity, UUID> FEAR_SOURCES = new WeakHashMap<>();

    public FearMobEffect() {
        super(MobEffectCategory.HARMFUL, 0xbd0100);
    }

    /// Records who the given creature is afraid of. Call this before adding the effect.
    public static void setFearSource(LivingEntity target, LivingEntity source) {
        FEAR_SOURCES.put(target, source.getUUID());
    }

    /// Finds a random position away from `scarer` and sends `target` there, unless it's already heading somewhere far
    /// enough away.
    ///
    /// @return true if a new path was set
    public static boolean runAway(PathfinderMob target, LivingEntity scarer, double distance) {
        if (target.distanceTo(scarer) >= distance) return false;

        Vec3 destination = DefaultRandomPos.getPosAway(target, (int) distance, (int) (distance / 2), scarer.position());
        if (destination == null) return false;

        // Don't change direction every time unless the current path leads back towards the scarer
        boolean repath = true;
        Path path = target.getNavigation().getPath();
        if (path != null && !path.isDone()) {
            Node end = path.getEndNode();
            if (end != null) repath = scarer.distanceToSqr(end.x, end.y, end.z) < distance * distance;
        }

        MindTrickMobEffect.forgetTarget(target);
        return repath && target.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.25);
    }

    @Override
    public void addAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(entity, attributes, amplifier);
        if (entity instanceof Mob mob) MindTrickMobEffect.forgetTarget(mob);
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.removeAttributeModifiers(entity, attributes, amplifier);
        // Also called when the effect is re-applied, in which case the source must be kept
        if (!entity.hasEffect(this)) FEAR_SOURCES.remove(entity);
    }

    @Override
    public void onTick(LivingEntity user, Level level, MobEffectContext context) {
        if (level.isClientSide || !(user instanceof PathfinderMob creature)) return;
        if (user.tickCount % RUN_AWAY_INTERVAL != 0) return;

        LivingEntity scarer = getFearSource(creature, (ServerLevel) level);
        if (scarer == null) return;

        double distance = BASE_AVOID_DISTANCE + AVOID_DISTANCE_PER_LEVEL * context.getEffect().getAmplifier();
        runAway(creature, scarer, distance);
    }

    private static @Nullable LivingEntity getFearSource(LivingEntity target, ServerLevel level) {
        UUID uuid = FEAR_SOURCES.get(target);
        if (uuid == null) return null;
        Entity entity = level.getEntity(uuid);
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        if (world.random.nextInt(4) == 0) ParticleBuilder.create(EBParticles.DARK_MAGIC).pos(x, y, z).color(0.9f, 0.1f, 0).spawn(world);
    }
}
