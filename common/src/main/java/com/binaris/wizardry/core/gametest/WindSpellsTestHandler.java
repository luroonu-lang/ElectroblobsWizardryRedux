package com.binaris.wizardry.core.gametest;

import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.content.entity.construct.WindBarrierConstruct;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/// Tests for the wind spells: wind charge, wind barrier and wings.
public final class WindSpellsTestHandler {
    /// Bottom centre of the barrier, which faces +z (yaw 0).
    private static final Vec3 BARRIER_POS = new Vec3(1.5, 1, 1.5);
    /// Where the test arrows start, in front of the barrier at mid height. Any further away, and they could start inside
    /// a block of the next test.
    private static final Vec3 ARROW_POS = new Vec3(1.5, 2.5, 4.5);
    /// Long enough for the arrows to reach the barrier, but not to reach the next test.
    private static final int ARROW_FLIGHT_TICKS = 6;
    /// High enough above the floor for the player to be in mid-air.
    private static final Vec3 AIR_POS = new Vec3(1.5, 6, 1.5);

    private WindSpellsTestHandler() {
    }

    /// An arrow from nobody in particular, flying at the front of the barrier, bounces back off it.
    static void barrierDeflectsArrow(GameTestHelper helper) {
        spawnBarrier(helper, null);
        Arrow arrow = spawnArrowTowardsBarrier(helper, null);

        helper.runAtTickTime(ARROW_FLIGHT_TICKS, () -> {
            GST.assertTrue(helper, "The arrow should be moving away from the barrier, but its velocity is " + arrow.getDeltaMovement(),
                    arrow.getDeltaMovement().z > 0);
            GST.assertTrue(helper, "The arrow should still be in front of the barrier, but it is at " + helper.relativeVec(arrow.position()),
                    helper.relativeVec(arrow.position()).z > BARRIER_POS.z);
            helper.succeed();
        });
    }

    /// An arrow shot by the barrier's caster goes straight through it.
    static void barrierLetsCasterArrowThrough(GameTestHelper helper) {
        // Off to the side, so the arrow doesn't hit it
        Zombie caster = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 1, 0.5));
        spawnBarrier(helper, caster);
        Arrow arrow = spawnArrowTowardsBarrier(helper, caster);

        helper.runAtTickTime(ARROW_FLIGHT_TICKS, () -> {
            GST.assertTrue(helper, "The caster's arrow should have gone through the barrier, but it is at " + helper.relativeVec(arrow.position()),
                    helper.relativeVec(arrow.position()).z < BARRIER_POS.z);
            helper.succeed();
        });
    }

    /// Wind charge cast looking straight down throws the caster upwards and breaks their fall.
    static void windChargeLaunchesCaster(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, AIR_POS);
        player.setXRot(90); // Straight down
        player.fallDistance = 10;

        Spells.WIND_CHARGE.cast(new PlayerCastContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, 0, new SpellModifiers()));

        GST.assertTrue(helper, "Wind charge should throw the caster upwards, but their velocity is " + player.getDeltaMovement(),
                player.getDeltaMovement().y > 0.9);
        if (!EBServerConfig.REPLACE_VANILLA_FALL_DAMAGE.get()) {
            GST.assertTrue(helper, "Wind charge should reset the caster's fall distance, but it is " + player.fallDistance,
                    player.fallDistance == 0);
        }
        helper.succeed();
    }

    /// With wind wings, a player in mid-air can start gliding without an elytra, and keeps gliding; without them, they can't.
    static void wingsAllowGliding(GameTestHelper helper) {
        Player withoutWings = GST.mockPlayer(helper, AIR_POS);
        GST.assertFalse(helper, "A player without an elytra or wind wings shouldn't be able to glide",
                withoutWings.tryToStartFallFlying());

        Player player = GST.mockPlayer(helper, AIR_POS);
        player.addEffect(new MobEffectInstance(EBMobEffects.WIND_WINGS.get(), 200));
        GST.assertTrue(helper, "A player with wind wings should be able to start gliding", player.tryToStartFallFlying());
        GST.assertTrue(helper, "A player with wind wings should be gliding once started", player.isFallFlying());

        // Runs LivingEntity.updateFallFlying, which would stop a glide without an elytra
        player.aiStep();
        GST.assertTrue(helper, "A player with wind wings should keep gliding", player.isFallFlying());

        player.removeEffect(EBMobEffects.WIND_WINGS.get());
        player.aiStep();
        GST.assertFalse(helper, "A player should stop gliding once the wind wings are gone", player.isFallFlying());
        helper.succeed();
    }

    private static void spawnBarrier(GameTestHelper helper, @Nullable LivingEntity caster) {
        WindBarrierConstruct barrier = new WindBarrierConstruct(helper.getLevel());
        barrier.setPos(helper.absoluteVec(BARRIER_POS));
        barrier.setYRot(0); // Facing +z
        barrier.setCaster(caster);
        barrier.setLifetime(200);
        helper.getLevel().addFreshEntity(barrier);
    }

    private static Arrow spawnArrowTowardsBarrier(GameTestHelper helper, @Nullable LivingEntity owner) {
        Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        arrow.setPos(helper.absoluteVec(ARROW_POS));
        arrow.setOwner(owner);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(0, 0, -1);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }
}
