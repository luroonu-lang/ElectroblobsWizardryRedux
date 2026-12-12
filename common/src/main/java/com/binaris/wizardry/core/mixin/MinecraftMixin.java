package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.api.content.event.EBClientTickEvent;
import com.binaris.wizardry.client.effect.SixthSenseHighlighter;
import com.binaris.wizardry.core.event.WizardryEventBus;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    public void EBWIZARDRY$clientTick(CallbackInfo ci) {
        Minecraft minecraft = ((Minecraft) (Object) this);
        WizardryEventBus.fireEvent(new EBClientTickEvent(minecraft));
    }

    /// Sixth sense: nearby creatures get the glowing outline, which shows through walls.
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    public void EBWIZARDRY$sixthSenseGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && SixthSenseHighlighter.shouldHighlight(entity)) cir.setReturnValue(true);
    }
}
