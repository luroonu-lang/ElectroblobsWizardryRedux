package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.content.effect.MuffleMobEffect;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    /// Muffled creatures make no sound (ambient, hurt, step sounds and so on).
    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("HEAD"), cancellable = true)
    private void wizardry$muffle(SoundEvent sound, float volume, float pitch, CallbackInfo ci) {
        if (MuffleMobEffect.isMuffled((Entity) (Object) this)) ci.cancel();
    }
}
