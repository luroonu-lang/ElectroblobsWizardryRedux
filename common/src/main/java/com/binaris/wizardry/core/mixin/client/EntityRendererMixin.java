package com.binaris.wizardry.core.mixin.client;

import com.binaris.wizardry.content.effect.MirageMobEffect;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    /// Mirage: draws the creature somewhere near where it really is.
    @Inject(method = "getRenderOffset", at = @At("RETURN"), cancellable = true)
    private void wizardry$mirageOffset(Entity entity, float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        Vec3 offset = MirageMobEffect.getRenderOffset(entity);
        if (offset != Vec3.ZERO) cir.setReturnValue(cir.getReturnValue().add(offset));
    }
}
