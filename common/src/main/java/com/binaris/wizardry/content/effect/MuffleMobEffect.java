package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/// Silences the sounds the user makes (hooked into `Entity#playSound` and `Player#playSound` by `EntityMixin` and
/// `PlayerMixin`), and mobs can only notice the user if they are in front of them (hooked into `Mob#setTarget` by
/// `MobMixin`).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class MuffleMobEffect extends MagicMobEffect {
    /// Half the width of the arc in front of a mob in which it can still notice a muffled creature (144 degrees in
    /// total).
    private static final double DETECTION_HALF_ANGLE = 0.4 * Math.PI;

    public MuffleMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x4464d9);
    }

    // No particles of its own, like in 1.12
    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }

    /// Whether the given entity's sounds should be silenced.
    public static boolean isMuffled(Entity entity) {
        return entity instanceof LivingEntity living && living.hasEffect(EBMobEffects.MUFFLE.get());
    }

    /// Whether the mob fails to notice the target because it's muffled and not in front of the mob.
    public static boolean isHiddenFrom(Mob mob, LivingEntity target) {
        if (!target.hasEffect(EBMobEffects.MUFFLE.get())) return false;

        Vec3 direction = target.getEyePosition().subtract(mob.getEyePosition());
        double length = direction.length();
        if (length < 1.0E-4) return false;
        double angle = Math.acos(direction.dot(mob.getLookAngle()) / length);
        return angle > DETECTION_HALF_ANGLE;
    }
}
