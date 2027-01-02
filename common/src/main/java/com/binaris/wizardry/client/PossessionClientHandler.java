package com.binaris.wizardry.client;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.event.EBClientTickEvent;
import com.binaris.wizardry.api.content.util.RayTracer;
import com.binaris.wizardry.content.spell.necromancy.Possession;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/// Client side of [Possession]: animates the bodies of possessing players and finds what they're attacking.
public final class PossessionClientHandler {
    /// How long a body keeps its attacking pose (raised arms, a drawn bow...) after an attack, in ticks.
    private static final int ATTACK_POSE_TICKS = 20;

    /// The age at which each body leaves its attacking pose.
    private static final Map<Mob, Integer> ATTACK_POSE_ENDS = new WeakHashMap<>();

    private PossessionClientHandler() {
    }

    /// Runs after every player has moved, so the distance they covered this tick is known.
    public static void onClientTick(EBClientTickEvent event) {
        Minecraft minecraft = event.getMinecraft();
        if (minecraft.level == null || minecraft.isPaused()) return;

        for (AbstractClientPlayer player : minecraft.level.players()) {
            Mob body = Possession.getLivePossessee(player);
            if (body == null || body.level() != player.level()) continue;
            tickBody(player, body);

            // In first person they would cover the whole screen
            if (player != minecraft.getCameraEntity() || !minecraft.options.getCameraType().isFirstPerson()) {
                ParticleBuilder.create(EBParticles.DARK_MAGIC, player).color(0.1f, 0, 0.3f).spawn(player.level());
            }
        }
    }

    /// Ticks the body where the player is, like the game does with any other creature on the client, so every creature
    /// plays its own animations: walking, flapping, hopping, squishing, swimming...
    private static void tickBody(Player player, Mob body) {
        copyMovement(player, body);
        body.setPos(player.getX(), player.getY(), player.getZ()); // Moves the bounding box too
        Vec3 movement = player.position().subtract(player.xo, player.yo, player.zo);
        body.setDeltaMovement(movement);
        body.setInvisible(player.isInvisible());
        body.noPhysics = true; // It isn't really there, so it mustn't push anyone

        animateAttack(player, body);
        // The server tells rabbits when to hop
        if (body instanceof Rabbit rabbit && movement.horizontalDistanceSqr() > 1.0E-4 && rabbit.getJumpCompletion(0) == 0) {
            rabbit.handleEntityEvent(EntityEvent.JUMP);
        }

        body.tickCount++;
        body.tick();
    }

    private static void animateAttack(Player player, Mob body) {
        if (player.swinging && player.swingTime == 0) { // The swing started this tick
            body.handleEntityEvent(EntityEvent.START_ATTACKING); // Iron golems, ravagers and hoglins
            ATTACK_POSE_ENDS.put(body, body.tickCount + ATTACK_POSE_TICKS);
        }

        boolean attacking = body.tickCount < ATTACK_POSE_ENDS.getOrDefault(body, 0);
        body.setAggressive(attacking);
        if (body instanceof PolarBear bear) bear.setStanding(attacking);
        if (body instanceof Vex vex) vex.setIsCharging(attacking);
    }

    /// Gives the body the player's position and rotation, both current and previous, as renderers interpolate them.
    public static void copyMovement(Player player, Mob body) {
        body.setPosRaw(player.getX(), player.getY(), player.getZ());
        body.xo = player.xo;
        body.yo = player.yo;
        body.zo = player.zo;
        body.setYRot(player.getYRot());
        body.yRotO = player.yRotO;
        body.setXRot(player.getXRot());
        body.xRotO = player.xRotO;
        body.yBodyRot = player.yBodyRot;
        body.yBodyRotO = player.yBodyRotO;
        body.yHeadRot = player.yHeadRot;
        body.yHeadRotO = player.yHeadRotO;
        body.setOnGround(player.onGround());
    }

    /// Small creatures see from so low that grass and flowers, which a possessing player can't break, would stop most of
    /// their attacks.
    ///
    /// @return the creature the player is aiming at, ignoring blocks without collision, or null if there is none
    public static @Nullable EntityHitResult findAttackTarget(Minecraft minecraft, Player player) {
        double reach = minecraft.gameMode != null && minecraft.gameMode.hasFarPickRange() ? 6 : 3; // The same as vanilla
        Vec3 eyes = player.getEyePosition();
        HitResult hit = RayTracer.rayTrace(player.level(), player, eyes, eyes.add(player.getLookAngle().scale(reach)), 0, false,
                Entity.class, entity -> entity == player || entity.isSpectator() || !entity.isPickable());
        return hit instanceof EntityHitResult entityHit ? entityHit : null;
    }
}
