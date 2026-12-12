package com.binaris.wizardry.core.mixin.client;

import com.binaris.wizardry.client.effect.PossessedPlayerRender;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    /// Possession: draw the possessed creature instead of the player.
    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void wizardry$renderPossessee(AbstractClientPlayer player, float yaw, float partialTicks, PoseStack poseStack,
                                          MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (PossessedPlayerRender.render(player, yaw, partialTicks, poseStack, buffers, light)) ci.cancel();
    }
}
