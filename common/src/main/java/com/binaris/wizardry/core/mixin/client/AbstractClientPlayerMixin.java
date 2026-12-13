package com.binaris.wizardry.core.mixin.client;

import com.binaris.wizardry.client.ScreenOverlays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    /// Widens the field of view at the start of the blink effect, see [ScreenOverlays].
    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
    private void EBWIZARDRY$blinkFov(CallbackInfoReturnable<Float> cir) {
        if ((Object) this != Minecraft.getInstance().player) return;
        cir.setReturnValue(ScreenOverlays.modifyFov(cir.getReturnValueF()));
    }
}
