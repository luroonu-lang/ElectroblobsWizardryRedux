package com.binaris.wizardry.client.effect;

import com.binaris.wizardry.client.PossessionClientHandler;
import com.binaris.wizardry.content.spell.necromancy.Possession;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Mob;

/// Draws a possessing player as the creature they are possessing. Called from `PlayerRendererMixin`. Ported from the
/// 1.12.2 `RenderPossessingPlayer`.
public final class PossessedPlayerRender {
    private PossessedPlayerRender() {
    }

    /// @return true if the player was drawn as a creature, so the normal player rendering should be skipped
    public static boolean render(AbstractClientPlayer player, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light) {
        Mob possessee = Possession.getLivePossessee(player);
        if (possessee == null) return false;

        PossessionClientHandler.copyMovement(player, possessee);
        possessee.hurtTime = player.hurtTime;
        // So the body swings its arms (or whatever it attacks with) when the player attacks
        possessee.swinging = player.swinging;
        possessee.swingTime = player.swingTime;
        possessee.attackAnim = player.attackAnim;
        possessee.oAttackAnim = player.oAttackAnim;

        EntityRenderer<? super Mob> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(possessee);
        renderer.render(possessee, yaw, partialTicks, poseStack, buffers, light);
        return true;
    }
}
