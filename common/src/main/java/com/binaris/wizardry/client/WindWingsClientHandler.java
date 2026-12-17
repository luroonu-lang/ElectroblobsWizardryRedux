package com.binaris.wizardry.client;

import com.binaris.wizardry.api.content.event.EBClientTickEvent;
import com.binaris.wizardry.content.effect.WindWingsMobEffect;
import com.binaris.wizardry.core.networking.c2s.ControlInputPacketC2S;
import com.binaris.wizardry.core.platform.Services;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;

/// Client side of [WindWingsMobEffect]. Pressing jump in mid-air starts a glide on wind wings, which vanilla only
/// does with an elytra on, and pressing it again while gliding asks the server for a boost.
public final class WindWingsClientHandler {
    private static boolean wasJumping = false;

    private WindWingsClientHandler() {
    }

    public static void onClientTick(EBClientTickEvent event) {
        LocalPlayer player = event.getMinecraft().player;
        if (player == null) {
            wasJumping = false;
            return;
        }

        boolean jumping = player.input.jumping;
        boolean pressed = jumping && !wasJumping;
        wasJumping = jumping;

        if (!pressed || !WindWingsMobEffect.hasWings(player)) return;

        if (player.isFallFlying()) {
            Services.NETWORK_HELPER.sendToServer(new ControlInputPacketC2S(ControlInputPacketC2S.ControlType.WIND_WINGS_BOOST));
        } else if (!player.getAbilities().flying && !player.isPassenger() && !player.onClimbable() && player.tryToStartFallFlying()) {
            // The command vanilla sends when it starts an elytra glide; the server checks it with tryToStartFallFlying
            player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        }
    }
}
