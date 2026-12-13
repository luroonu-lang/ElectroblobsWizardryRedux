package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.content.spell.necromancy.Possession;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    /// A possessing player can't use items. The client already takes over the use key (see [Possession]), but a
    /// modified client could still send the packet, so the server checks too.
    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
    private void EBWIZARDRY$blockItemUseWhilePossessing(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (Possession.isPossessing(player)) cir.setReturnValue(InteractionResult.PASS);
    }
}
