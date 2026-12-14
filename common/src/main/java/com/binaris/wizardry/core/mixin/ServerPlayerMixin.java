package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.api.content.event.EBItemTossEvent;
import com.binaris.wizardry.api.content.event.EBLivingDeathEvent;
import com.binaris.wizardry.content.item.artifact.ResurrectionAmulet;
import com.binaris.wizardry.core.event.WizardryEventBus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    /// Amulet of the immortal: the resurrection wand held back from the death drops, between the start and the end
    /// of `die`.
    @Unique
    @Nullable
    private ResurrectionAmulet.KeptWand EBWIZARDRY$keptWand;

    @Inject(method = "drop*", at = @At("HEAD"), cancellable = true)
    public void EBWIZARDRY$drop(ItemStack itemStack, boolean bl, boolean bl2, CallbackInfoReturnable<ItemEntity> cir) {
        boolean result = WizardryEventBus.fireEvent(new EBItemTossEvent((Player) (Object) this, itemStack));
        if (result) cir.cancel();
    }

    /// ServerPlayer overrides `die` without calling the LivingEntity one that `LivingEntityMixin` hooks, so player
    /// deaths are fired here (Forge's LivingDeathEvent, which 1.12 used, covers players too).
    @Inject(method = "die", at = @At("HEAD"))
    public void EBWIZARDRY$die(DamageSource damageSource, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        WizardryEventBus.fireEvent(new EBLivingDeathEvent(player, damageSource));

        // Amulet of the immortal: keep the resurrection wand out of the death drops
        EBWIZARDRY$keptWand = ResurrectionAmulet.takeOutWand(player);
    }

    @Inject(method = "die", at = @At("RETURN"))
    public void EBWIZARDRY$afterDie(DamageSource damageSource, CallbackInfo ci) {
        if (EBWIZARDRY$keptWand == null) return;
        ResurrectionAmulet.afterDeath((ServerPlayer) (Object) this, EBWIZARDRY$keptWand);
        EBWIZARDRY$keptWand = null;
    }

    @Inject(method = "restoreFrom", at = @At("RETURN"))
    public void EBWIZARDRY$restoreFrom(ServerPlayer that, boolean keepEverything, CallbackInfo ci) {
        ResurrectionAmulet.onRespawn((ServerPlayer) (Object) this, that, keepEverything);
    }
}
