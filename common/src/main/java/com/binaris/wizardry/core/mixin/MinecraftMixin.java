package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.api.content.event.EBClientTickEvent;
import com.binaris.wizardry.client.PossessionClientHandler;
import com.binaris.wizardry.client.effect.SixthSenseHighlighter;
import com.binaris.wizardry.content.spell.necromancy.Possession;
import com.binaris.wizardry.core.event.WizardryEventBus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public HitResult hitResult;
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

    /// Possession: the use key shoots the possessed creature's projectile instead of using items.
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void EBWIZARDRY$possessionUse(CallbackInfo ci) {
        if (player != null && Possession.onClientUseInput(player)) ci.cancel();
    }

    /// Possession: blocks can't be broken, and the ones without collision don't get in the way of an attack.
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void EBWIZARDRY$possessionAttack(CallbackInfoReturnable<Boolean> cir) {
        if (player == null || hitResult == null || hitResult.getType() != HitResult.Type.BLOCK || !Possession.isBlockBreakingBlocked(player)) return;

        HitResult target = PossessionClientHandler.findAttackTarget((Minecraft) (Object) this, player);
        if (target != null) {
            hitResult = target; // Vanilla attacks it
        } else {
            player.swing(InteractionHand.MAIN_HAND);
            cir.setReturnValue(false);
        }
    }

    /// Possession: holding the attack key doesn't break blocks. The method still has to run, because it's also what lets
    /// the player attack again after a miss or after closing a screen (the chat, for example).
    @ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
    private boolean EBWIZARDRY$possessionContinueAttack(boolean leftClick) {
        return leftClick && (player == null || !Possession.isBlockBreakingBlocked(player));
    }
}
