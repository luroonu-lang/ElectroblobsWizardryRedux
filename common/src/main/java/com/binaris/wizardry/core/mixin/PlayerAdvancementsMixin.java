package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.content.HandbookProgress;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Tells the wizard's handbook when the player completes or loses an advancement, since sections of it are unlocked by
/// advancements (see [HandbookProgress]).
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsMixin {
    @Shadow
    private ServerPlayer player;

    /// Vanilla grants the rewards exactly once, at the moment the advancement is completed
    @Inject(method = "award", at = @At(value = "INVOKE", target = "Lnet/minecraft/advancements/AdvancementRewards;grant(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private void EBWIZARDRY$onAdvancementDone(Advancement advancement, String criterionKey, CallbackInfoReturnable<Boolean> cir) {
        HandbookProgress.onAdvancementCompleted(player, advancement);
    }

    @Inject(method = "revoke", at = @At("RETURN"))
    private void EBWIZARDRY$onRevoke(Advancement advancement, String criterionKey, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) HandbookProgress.sync(player, false);
    }
}
