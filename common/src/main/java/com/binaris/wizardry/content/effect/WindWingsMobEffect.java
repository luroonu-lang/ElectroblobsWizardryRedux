package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.ISpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.SpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/// Wind wings: the holder glides like with an elytra, without one, so whatever they wear on their chest stays there.
///
/// Gliding starts the elytra way, by pressing jump in mid-air. Vanilla only allows it with an elytra in the chest
/// slot, so `PlayerMixin` lets [#canStartGliding] stand in for that check when gliding starts and `LivingEntityMixin`
/// lets [#canKeepGliding] keep it going, on both loaders. The client sends the start itself, see
/// `WindWingsClientHandler`, as vanilla only sends it with an elytra on. From there, the flight is vanilla's.
///
/// While gliding, pressing jump again gives a gust of wind forwards ([#boost]), like a firework without the item or
/// the damage, once every [#BOOST_COOLDOWN] ticks. During the last [#WARNING_TICKS] ticks, the holder is warned with
/// particles and a sound every second that the wings are about to fade.
public class WindWingsMobEffect extends MagicMobEffect {
    /// Ticks before the effect ends from which the holder is warned.
    public static final int WARNING_TICKS = 100;
    /// Ticks between two boosts.
    public static final int BOOST_COOLDOWN = 35;
    /// Speed added in the direction the holder looks, in blocks per tick.
    private static final double BOOST_SPEED = 1.2;
    /// Boosts can't push the holder faster than this, in blocks per tick.
    private static final double MAX_BOOST_SPEED = 2.5;

    /// Ticks left before the holder can boost again.
    public static final ISpellVar<Integer> BOOST_COOLDOWN_KEY = new SpellVar<Integer>(VarPersistence.NEVER)
            .withTicker((player, ticks) -> ticks == null ? 0 : Math.max(ticks - 1, 0));

    public WindWingsMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xe6f4ff);
        particleInterval(4);
    }

    public static boolean hasWings(LivingEntity entity) {
        return entity.hasEffect(EBMobEffects.WIND_WINGS.get());
    }

    /// Whether the player can start gliding on wind wings: the checks vanilla makes before looking at the chest slot.
    public static boolean canStartGliding(Player player) {
        return hasWings(player) && !player.onGround() && !player.isFallFlying() && !player.isInWater()
                && !player.hasEffect(MobEffects.LEVITATION);
    }

    /// Whether the entity can keep gliding on wind wings: the checks vanilla makes before looking at the chest slot.
    public static boolean canKeepGliding(LivingEntity entity) {
        return hasWings(entity) && !entity.onGround() && !entity.isPassenger() && !entity.hasEffect(MobEffects.LEVITATION);
    }

    /// Called from the control input packet when a gliding player presses jump: pushes them forwards, unless the boost
    /// is still cooling down.
    public static void boost(ServerPlayer player) {
        if (!player.isFallFlying() || !hasWings(player)) return;

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        Integer cooldown = data.getVariable(BOOST_COOLDOWN_KEY);
        if (cooldown != null && cooldown > 0) return;
        data.setVariable(BOOST_COOLDOWN_KEY, BOOST_COOLDOWN);

        Vec3 look = player.getLookAngle();
        Vec3 motion = player.getDeltaMovement().add(look.scale(BOOST_SPEED));
        if (motion.length() > MAX_BOOST_SPEED) motion = motion.normalize().scale(MAX_BOOST_SPEED);
        player.setDeltaMovement(motion);
        // Player movement is handled by their client, this sends them the new velocity
        player.hurtMarked = true;

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), EBSounds.MISC_WIND_WINGS_BOOST.get(),
                SoundSource.PLAYERS, 1.0f, 0.9f + player.getRandom().nextFloat() * 0.2f);
        // Behind the player, where the gust comes from
        Vec3 behind = player.position().add(0, player.getBbHeight() / 2, 0).subtract(look);
        ((ServerLevel) player.level()).sendParticles(ParticleTypes.CLOUD, behind.x, behind.y, behind.z, 12, 0.3, 0.3, 0.3, 0.05);
    }

    @Override
    public void onTick(LivingEntity user, Level level, MobEffectContext context) {
        int remaining = context.getEffect().getDuration();
        if (remaining <= 0 || remaining > WARNING_TICKS || remaining % 20 != 0) return;

        if (!level.isClientSide) {
            // Higher and higher, as the wings fade
            float pitch = 0.8f + 0.6f * (1 - (float) remaining / WARNING_TICKS);
            level.playSound(null, user.getX(), user.getY(), user.getZ(), EBSounds.MISC_WIND_WINGS_FADE.get(),
                    SoundSource.PLAYERS, 0.8f, pitch);
            return;
        }

        // Feathers of air falling off the holder's back
        for (int i = 0; i < 12; i++) {
            double x = user.getX() + (level.random.nextDouble() - 0.5) * user.getBbWidth() * 2;
            double y = user.getY() + user.getBbHeight() * (0.5 + level.random.nextDouble() * 0.5);
            double z = user.getZ() + (level.random.nextDouble() - 0.5) * user.getBbWidth() * 2;
            ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, -0.05, 0).time(20)
                    .color(1, 0.75f, 0.6f).spawn(level);
        }
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, -0.02, 0).time(15)
                .color(0.9f, 0.95f, 1).spawn(world);
    }
}
