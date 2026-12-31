package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.api.content.event.EBLivingDeathEvent;
import com.binaris.wizardry.api.content.event.EBLivingHurtEvent;
import com.binaris.wizardry.api.content.event.EBLivingTick;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.client.ScreenOverlays;
import com.binaris.wizardry.content.effect.FrostStepEffect;
import com.binaris.wizardry.content.effect.WindWingsMobEffect;
import com.binaris.wizardry.content.spell.necromancy.Possession;
import com.binaris.wizardry.core.event.WizardryEventBus;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.core.networking.MagicEffectSync;
import com.binaris.wizardry.core.networking.s2c.MagicEffectSyncS2C;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique
    LivingEntity livingEntity = (LivingEntity) (Object) this;

    @Unique
    boolean eventCanceled = false;

    @Unique
    private boolean EBWIZARDRY$wasFallFlying = false;

    @Inject(at = @At("HEAD"), method = "tick")
    public void EBWIZARDRY$tick(CallbackInfo ci) {
        WizardryEventBus.fireEvent(new EBLivingTick(livingEntity, livingEntity.level()));
    }

    /// Players possessing a creature that jumps high (a slime or a rabbit, for example) jump higher too.
    @Inject(method = "getJumpPower", at = @At("RETURN"), cancellable = true)
    private void EBWIZARDRY$possessedJumpPower(CallbackInfoReturnable<Float> cir) {
        if (!(livingEntity instanceof Player player)) return;
        float multiplier = Possession.getJumpMultiplier(player);
        if (multiplier != 1) cir.setReturnValue(cir.getReturnValue() * multiplier);
    }

    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    public void EBWIZARDRY$livingCanBeAffected(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        if (!(livingEntity instanceof Player player)) return;

        if (ArtifactChannel.isEquipped(player, EBItems.AMULET_ICE_IMMUNITY.get()))
            if (effect.getEffect() == EBMobEffects.FROST.get()) cir.setReturnValue(false);

        if (ArtifactChannel.isEquipped(player, EBItems.AMULET_WITHER_IMMUNITY.get()))
            if (effect.getEffect() == MobEffects.WITHER) cir.setReturnValue(false);
    }

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/WalkAnimationState;setSpeed(F)V", shift = At.Shift.AFTER), cancellable = true)
    public void EBWIZARDRY$livingEntityHurtCancel(DamageSource source, float f, CallbackInfoReturnable<Boolean> cir) {
        if (eventCanceled) {
            cir.setReturnValue(false);
            eventCanceled = false;
        }
    }

    @ModifyVariable(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/WalkAnimationState;setSpeed(F)V", shift = At.Shift.BEFORE), argsOnly = true, ordinal = 0)
    private float EBWIZARDRY$livingEntityHurtAmount(float amount, DamageSource source) {
        EBLivingHurtEvent event = new EBLivingHurtEvent(livingEntity, source, amount);
        WizardryEventBus.fireEvent(event);
        eventCanceled = event.isCanceled();
        return event.getAmount();
    }


    /// Frost halves the height of jumps and, from level 2, stops them. Has to run after vanilla sets the jump velocity.
    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void EBWIZARDRY$frostJump(CallbackInfo ci) {
        MobEffectInstance frost = livingEntity.getEffect(EBMobEffects.FROST.get());
        if (frost == null) return;
        livingEntity.setDeltaMovement(livingEntity.getDeltaMovement().multiply(1, frost.getAmplifier() == 0 ? 0.5 : 0, 1));
    }

    /// Frost already slows its victims, so the powder snow slowness it would cause isn't added on top.
    @Inject(method = "tryAddFrost", at = @At("HEAD"), cancellable = true)
    private void EBWIZARDRY$weakenFrostSlowdown(CallbackInfo ci) {
        if (livingEntity.hasEffect(EBMobEffects.FROST.get())) ci.cancel();
    }

    @Inject(method = "die", at = @At("HEAD"))
    public void EBWIZARDRY$LivingEntityDie(DamageSource damageSource, CallbackInfo ci) {
        // Server players are fired from ServerPlayerMixin; this guards against firing twice if their die ever calls super
        if (livingEntity instanceof ServerPlayer) return;
        WizardryEventBus.fireEvent(new EBLivingDeathEvent(livingEntity, damageSource));
    }

    @Inject(method = "shouldDropLoot", at = @At(value = "RETURN"), cancellable = true)
    public void EBWIZARDRY$dropLoot(CallbackInfoReturnable<Boolean> cir) {
        if (livingEntity instanceof Mob mob) {
            if (Services.OBJECT_DATA.isMinion(mob)) cir.setReturnValue(false);
        }
    }

    @Inject(method = "shouldDropExperience", at = @At(value = "RETURN"), cancellable = true)
    public void EBWIZARDRY$dropExperience(CallbackInfoReturnable<Boolean> cir) {
        if (livingEntity instanceof Mob mob) {
            if (Services.OBJECT_DATA.isMinion(mob)) cir.setReturnValue(false);
        }
    }

    @Inject(method = "onEffectAdded", at = @At("TAIL"))
    private void EBWIZARDRY$syncMagicEffectAdded(MobEffectInstance instance, Entity source, CallbackInfo ci) {
        // This already includes the needed checks in the method
        MagicEffectSync.sendToTracking(livingEntity, instance, MagicEffectSyncS2C.Action.ADD);
        // Only reached on the client side, so the client class is never loaded on a dedicated server
        if (livingEntity.level().isClientSide && ScreenOverlays.blinksOnApply(instance.getEffect())) {
            ScreenOverlays.playBlinkEffect(livingEntity);
        }
    }

    @Inject(method = "onEffectUpdated", at = @At("TAIL"))
    private void EBWIZARDRY$syncMagicEffectUpdated(MobEffectInstance instance, boolean same, Entity source, CallbackInfo ci) {
        // This already includes the needed checks in the method
        MagicEffectSync.sendToTracking(livingEntity, instance, MagicEffectSyncS2C.Action.ADD);
    }

    @Inject(method = "onEffectRemoved", at = @At("TAIL"))
    private void EBWIZARDRY$syncMagicEffectRemoved(MobEffectInstance instance, CallbackInfo ci) {
        // This already includes the needed checks in the method
        MagicEffectSync.sendToTracking(livingEntity, instance, MagicEffectSyncS2C.Action.REMOVE);
    }


    // Removes the vanilla effect particles in case any effect asks for that
    @Redirect(method = "tickEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void EBWIZARDRY$hideVanillaEffectParticles(Level level, ParticleOptions options,
                                                      double x, double y, double z, double vx, double vy, double vz) {
        if (level.isClientSide && MagicMobEffect.hidesVanillaParticles(livingEntity)) return;
        level.addParticle(options, x, y, z, vx, vy, vz);
    }

    @Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    public boolean EBWIZARDRY$avoidDamageOnFrost(LivingEntity living, DamageSource entity, float ev) {
        if (living.hasEffect(EBMobEffects.FROST.get())) {
            return false;
        }
        return living.hurt(entity, ev);
    }

    @Inject(method = "onChangedBlock", at = @At("HEAD"))
    public void EBWIZARDRY$frostStep(BlockPos pos, CallbackInfo ci) {
        if (livingEntity.hasEffect(EBMobEffects.FROST_STEP.get())) {
            FrostStepEffect.onEntityMoved(livingEntity, livingEntity.level(), pos,
                    livingEntity.getEffect(EBMobEffects.FROST_STEP.get()).getAmplifier());
        }
    }

    @Redirect(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isNoGravity()Z"))
    private boolean EBWIZARDRY$flightIgnoresGravity(LivingEntity entity) {
        if (EntityUtil.isCasting(entity, Spells.FLIGHT)) return true;
        return entity.isNoGravity();
    }

    @Inject(method = "updateFallFlying", at = @At("HEAD"))
    private void EBWIZARDRY$rememberFallFlying(CallbackInfo ci) {
        EBWIZARDRY$wasFallFlying = livingEntity.isFallFlying();
    }

    /// Vanilla stops the glide of anything without an elytra in the chest slot; this keeps a glide on wind wings going
    /// under the same conditions it keeps an elytra glide going, see [WindWingsMobEffect].
    @Inject(method = "updateFallFlying", at = @At("TAIL"))
    private void EBWIZARDRY$keepWindWingsGlide(CallbackInfo ci) {
        if (EBWIZARDRY$wasFallFlying && !livingEntity.level().isClientSide && livingEntity instanceof Player player
                && WindWingsMobEffect.canKeepGliding(player)) {
            player.startFallFlying();
        }
    }
}
