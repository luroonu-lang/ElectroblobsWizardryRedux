package com.binaris.wizardry.core.mixin.client;

import com.binaris.wizardry.client.effect.PossessedPlayerRender;
import com.binaris.wizardry.content.effect.MirageMobEffect;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    /// Possession: draw the possessed creature instead of the player.
    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void wizardry$renderPossessee(AbstractClientPlayer player, float yaw, float partialTicks, PoseStack poseStack,
                                          MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (PossessedPlayerRender.render(player, yaw, partialTicks, poseStack, buffers, light)) ci.cancel();
    }

    /// Mirage while crouching: PlayerRenderer skips the super call that `EntityRendererMixin` hooks into.
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), cancellable = true)
    private void wizardry$mirageOffsetCrouching(AbstractClientPlayer player, float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        if (!player.isCrouching()) return;
        Vec3 offset = MirageMobEffect.getRenderOffset(player);
        if (offset != Vec3.ZERO) cir.setReturnValue(cir.getReturnValue().add(offset));
    }
}
