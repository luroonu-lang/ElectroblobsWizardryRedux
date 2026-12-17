package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.api.content.event.EBItemTossEvent;
import com.binaris.wizardry.content.effect.MuffleMobEffect;
import com.binaris.wizardry.content.effect.WindWingsMobEffect;
import com.binaris.wizardry.content.item.LightningHammerItem;
import com.binaris.wizardry.content.spell.necromancy.Possession;
import com.binaris.wizardry.core.event.WizardryEventBus;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.world.entity.player.Player.class)
public abstract class PlayerMixin {

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("RETURN"), cancellable = true)
    public void EBWIZARDRY$drop(ItemStack itemStack, boolean includeThrowerName, CallbackInfoReturnable<ItemEntity> cir) {
        boolean result = WizardryEventBus.fireEvent(new EBItemTossEvent((Player) (Object) this, itemStack));
        if (result) cir.cancel();
    }

    /// Player overrides Entity#playSound, so muffle needs hooking here too (see EntityMixin).
    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("HEAD"), cancellable = true)
    private void wizardry$muffle(SoundEvent sound, float volume, float pitch, CallbackInfo ci) {
        if (MuffleMobEffect.isMuffled((Player) (Object) this)) ci.cancel();
    }

    /// A possessing player takes the size of the possessed creature.
    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void wizardry$possessionDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Mob possessee = Possession.getLivePossessee((Player) (Object) this);
        if (possessee != null) cir.setReturnValue(possessee.getDimensions(possessee.getPose()));
    }

    /// ...and sees from its eyes.
    @Inject(method = "getStandingEyeHeight", at = @At("HEAD"), cancellable = true)
    private void wizardry$possessionEyeHeight(Pose pose, EntityDimensions dimensions, CallbackInfoReturnable<Float> cir) {
        Mob possessee = Possession.getLivePossessee((Player) (Object) this);
        if (possessee != null) cir.setReturnValue(possessee.getEyeHeight());
    }

    /// The lightning hammer's knockback and chaining need the attack meter, which `attack` resets before the target
    /// is hurt, so this runs first (on both sides, like 1.12's AttackEntityEvent).
    @Inject(method = "attack", at = @At("HEAD"))
    private void wizardry$lightningHammerAttack(Entity target, CallbackInfo ci) {
        LightningHammerItem.onPlayerAttack((Player) (Object) this, target);
    }

    /// Lets wind wings stand in for an elytra when the player starts gliding, see [WindWingsMobEffect].
    @Inject(method = "tryToStartFallFlying", at = @At("HEAD"), cancellable = true)
    private void EBWIZARDRY$startWindWingsGlide(CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player) (Object) this;
        if (WindWingsMobEffect.canStartGliding(player)) {
            player.startFallFlying();
            cir.setReturnValue(true);
        }
    }
}
