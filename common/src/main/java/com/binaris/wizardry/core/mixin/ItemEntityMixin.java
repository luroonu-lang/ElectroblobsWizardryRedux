package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.api.content.event.EBItemPickupEvent;
import com.binaris.wizardry.api.content.event.EBPlayerItemPickupEvent;
import com.binaris.wizardry.core.event.WizardryEventBus;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Unique
    private ItemEntity itemEntity = (ItemEntity) (Object) this;

    @Shadow
    public abstract ItemStack getItem();

    @Shadow private int pickupDelay;

    @Inject(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z", shift = At.Shift.BEFORE), cancellable = true)
    private void EBWIZARDRY$stackBeforePlayerTouch(Player entity, CallbackInfo ci) {
        if (WizardryEventBus.fireEvent(new EBItemPickupEvent(itemEntity, entity))) ci.cancel();
    }

    @Inject(method = "playerTouch", at = @At("TAIL"))
    private void EBWIZARDRY$stackAfterPlayerTouch(Player entity, CallbackInfo ci) {
        if (pickupDelay !=  0) return;
        WizardryEventBus.fireEvent(new EBPlayerItemPickupEvent(itemEntity, entity));
    }
}
