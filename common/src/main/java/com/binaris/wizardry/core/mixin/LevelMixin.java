package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.content.effect.SlowTimeMobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(Level.class)
public abstract class LevelMixin {
    /// Slow time: entities near a user of the effect skip most of their ticks (replaces 1.12's Entity#updateBlocked).
    @Inject(method = "guardEntityTick", at = @At("HEAD"), cancellable = true)
    private void wizardry$slowTime(Consumer<Entity> consumer, Entity entity, CallbackInfo ci) {
        if (!((Level) (Object) this).isClientSide && SlowTimeMobEffect.isTickBlocked(entity)) ci.cancel();
    }
}
