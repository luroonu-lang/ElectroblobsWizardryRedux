package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/// Mobs can't target a creature under a mirage at all (hooked into `Mob#setTarget` by `MobMixin`), and everyone sees
/// it a few blocks away from where it really is, jumping to a new spot every couple of seconds (hooked into the
/// render offset by `EntityRendererMixin` and `PlayerRendererMixin`). It shows no particles, or they would give the
/// real position away.
///
/// 1.12 also drew the creature ghostly and see-through; here only the position changes.
public class MirageMobEffect extends MagicMobEffect {
    // Two prime numbers make the jumps look as random as possible
    private static final int BLINK_PERIOD_1 = 47;
    private static final int BLINK_PERIOD_2 = 71;
    private static final double MAX_OFFSET = 3;

    private static final Random RANDOM = new Random();

    public MirageMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xa378e6);
        hideVanillaParticles();
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        // None: they would show where the creature really is
    }

    public static boolean hasMirage(Entity entity) {
        return entity instanceof LivingEntity living && living.hasEffect(EBMobEffects.MIRAGE.get());
    }

    /// The offset the entity is drawn at, or zero if it has no mirage. Always the same between jumps; each client
    /// counts the entity's ticks from when it first saw it, so different players may see it in different places.
    public static Vec3 getRenderOffset(Entity entity) {
        if (!hasMirage(entity)) return Vec3.ZERO;
        RANDOM.setSeed(entity.tickCount / BLINK_PERIOD_1 + entity.tickCount / BLINK_PERIOD_2 + entity.getId() * 31L);
        return new Vec3((RANDOM.nextDouble() * 2 - 1) * MAX_OFFSET, (RANDOM.nextDouble() * 2 - 1) * MAX_OFFSET,
                (RANDOM.nextDouble() * 2 - 1) * MAX_OFFSET);
    }
}
