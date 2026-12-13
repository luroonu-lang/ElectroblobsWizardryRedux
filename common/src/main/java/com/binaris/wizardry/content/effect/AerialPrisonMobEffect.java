package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/// Aerial prison: the creature keeps rising for as long as it's moving up, then it's held still in mid-air and
/// paralysed (the paralysis effect turns mobs' AI off and blocks players' movement keys) until the effect ends.
///
/// Players move themselves on their own client, so for them the holding is done on the client and the server only
/// adds the paralysis; for everything else it's all done on the server.
public class AerialPrisonMobEffect extends MagicMobEffect {
    public AerialPrisonMobEffect() {
        super(MobEffectCategory.HARMFUL, 0x9fe6ff);
        hideVanillaParticles();
    }

    @Override
    public void onTick(LivingEntity user, Level level, MobEffectContext context) {
        int remaining = context.getEffect().getDuration();

        if (user instanceof Player) {
            // The server can't see the player's real velocity, so it paralyses them straight away; that only blocks
            // their movement keys, so they still rise from the spell's push
            if (!level.isClientSide) paralyse(user, remaining);
            else hold(user);
            return;
        }

        if (level.isClientSide || user.getDeltaMovement().y > 0) return; // Still rising

        hold(user);
        // Mobs are paralysed only at the top: with their AI off they wouldn't move at all, so they wouldn't rise
        paralyse(user, remaining);
    }

    /// Stops the entity in place, unless it's still moving up.
    private static void hold(LivingEntity entity) {
        if (entity.getDeltaMovement().y > 0) return;
        entity.setDeltaMovement(Vec3.ZERO);
        entity.resetFallDistance();
    }

    private static void paralyse(LivingEntity entity, int duration) {
        if (duration > 0 && !entity.hasEffect(EBMobEffects.PARALYSIS.get())) {
            entity.addEffect(new MobEffectInstance(EBMobEffects.PARALYSIS.get(), duration, 0, false, false));
        }
    }

    /// Whether the given entity is held by an aerial prison; [com.binaris.wizardry.content.spell.lightning.Paralysis]
    /// doesn't let damage break the paralysis while it is.
    public static boolean isImprisoned(LivingEntity entity) {
        return entity.hasEffect(EBMobEffects.AERIAL_PRISON.get());
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, -0.02, 0).time(12)
                .color(0.6f, 0.9f, 1).spawn(world);
    }
}
