package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.entity.living.AbstractWizard;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.EBTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/// Mind-controlled mobs fight for whoever controls them: they only target creatures the controller is allowed to
/// attack, and look for a new one when they have none. Retargeting is hooked into `Mob#setTarget` in `MobMixin`
/// (replacing the 1.12.2 `LivingSetAttackTargetEvent` handler). If the controller has the Ring of the Psychic, the
/// control can spread to nearby creatures.
///
/// The controller's UUID is kept in the creature's entity tags, which are saved with it like 1.12's entity NBT, so the
/// control carries on after a restart. If the controller can't be found, the creature acts like it's under mind trick.
public class MindControlMobEffect extends MagicMobEffect {
    private static final int RETARGET_INTERVAL = 50;
    private static final double SPREAD_RADIUS = 3;

    private static final String CONTROLLER_TAG = "ebwizardry.mind_controller";

    public MindControlMobEffect() {
        super(MobEffectCategory.HARMFUL, 0x320b44);
        hideVanillaParticles();
    }

    /// Whether the given entity can be mind controlled (not a player, wizard, boss or blacklisted creature).
    public static boolean canControl(Entity target) {
        return target instanceof Mob && !(target instanceof Npc) && !(target instanceof AbstractWizard)
                && target.canChangeDimensions() // False for the ender dragon and the wither, like 1.12's isNonBoss
                && !target.getType().is(EBTags.MIND_CONTROL_BLACKLIST);
    }

    /// Puts the target under the controller's command for the given number of ticks.
    public static void startControlling(Mob target, LivingEntity controller, int duration) {
        if (target.level().isClientSide) return;
        EntityUtil.setUUIDTag(target, CONTROLLER_TAG, controller.getUUID());
        target.addEffect(new MobEffectInstance(EBMobEffects.MIND_CONTROL.get(), duration, 0), controller);
    }

    /// Finds the closest creature within the target's follow range that the controller may attack, and makes the target
    /// attack it.
    ///
    /// @return true if a new target was found and set
    public static boolean findMindControlTarget(Mob target, LivingEntity controller) {
        double range = target.getAttributeValue(Attributes.FOLLOW_RANGE);
        List<LivingEntity> candidates = EntityUtil.getLivingWithinRadius(range, target.getX(), target.getY(), target.getZ(), target.level());
        candidates.remove(target);
        candidates.removeIf(e -> e == target.getVehicle() || e instanceof ArmorStand || !AllyDesignation.isValidTarget(controller, e));

        LivingEntity closest = null;
        for (LivingEntity candidate : candidates) {
            if (closest == null || target.distanceToSqr(candidate) < target.distanceToSqr(closest)) closest = candidate;
        }

        if (closest == null) return false;
        target.setTarget(closest);
        return true;
    }

    /// Called by `MobMixin` when a controlled mob tries to target something.
    ///
    /// @return true if the attempt should go ahead, false if it was replaced (or blocked)
    public static boolean onSetTarget(Mob mob, LivingEntity newTarget) {
        if (!mob.hasEffect(EBMobEffects.MIND_CONTROL.get()) || !canControl(mob) || mob.level().isClientSide) return true;

        LivingEntity controller = getController(mob);
        // Already a valid target: nothing to do
        if (controller != null && AllyDesignation.isValidTarget(controller, newTarget)) return true;
        // Otherwise pick a valid one instead, or none at all (like mind trick)
        if (controller == null || !findMindControlTarget(mob, controller)) mob.setTarget(null);
        return false;
    }

    private static @Nullable LivingEntity getController(LivingEntity entity) {
        UUID uuid = EntityUtil.getUUIDTag(entity, CONTROLLER_TAG);
        if (uuid == null || !(entity.level() instanceof ServerLevel level)) return null;
        Entity controller = level.getEntity(uuid);
        return controller instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    @Override
    public void onTick(LivingEntity user, Level level, MobEffectContext context) {
        if (level.isClientSide || !(user instanceof Mob mob) || user.tickCount % RETARGET_INTERVAL != 0) return;

        LivingEntity controller = getController(mob);

        // Mobs normally target players on their own; this covers the case where they have no target at all
        if (mob.getTarget() == null || !mob.getTarget().isAlive()) {
            if (controller == null || !findMindControlTarget(mob, controller)) mob.setTarget(null);
        }

        // Ring of the Psychic: the control spreads to nearby creatures, for the remaining time only so it can't go on forever
        if (controller instanceof Player player && ArtifactChannel.isEquipped(player, EBItems.RING_MIND_CONTROL.get())) {
            int remaining = context.getEffect().getDuration();
            EntityUtil.getEntitiesWithinRadius(SPREAD_RADIUS, mob.getX(), mob.getY(), mob.getZ(), level, Mob.class).stream()
                    .filter(e -> e != mob && !e.hasEffect(this) && level.random.nextInt(10) == 0)
                    .filter(MindControlMobEffect::canControl)
                    .filter(e -> AllyDesignation.isValidTarget(player, e))
                    .forEach(e -> startControlling(e, player, remaining));
        }
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity entity, @NotNull AttributeMap attributes, int amplifier) {
        super.removeAttributeModifiers(entity, attributes, amplifier);
        // Also called when the effect is re-applied, in which case the control carries on
        if (entity.hasEffect(this)) return;
        EntityUtil.setUUIDTag(entity, CONTROLLER_TAG, null);
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.setLastHurtByMob(null);
        }
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }
}
