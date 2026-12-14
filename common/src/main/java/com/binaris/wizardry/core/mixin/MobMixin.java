package com.binaris.wizardry.core.mixin;

import com.binaris.wizardry.content.effect.MindControlMobEffect;
import com.binaris.wizardry.content.effect.MindTrickMobEffect;
import com.binaris.wizardry.content.effect.MirageMobEffect;
import com.binaris.wizardry.content.effect.MuffleMobEffect;
import com.binaris.wizardry.content.spell.necromancy.Possession;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobMixin {
    /// Mind-tricked or frightened mobs can't choose a new attack target (clearing it is still allowed), muffled
    /// creatures can't be noticed from behind, creatures under a mirage can't be targeted at all, possessing players are left alone by mobs that wouldn't attack the
    /// possessed creature, and mind-controlled mobs only target their controller's enemies.
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void wizardry$controlTargeting(@Nullable LivingEntity target, CallbackInfo ci) {
        if (target == null) return;
        Mob mob = (Mob) (Object) this;
        if (MindTrickMobEffect.isTargetingBlocked(mob) || MuffleMobEffect.isHiddenFrom(mob, target)
                || Possession.isDisguisedFrom(mob, target) || MirageMobEffect.hasMirage(target) || !MindControlMobEffect.onSetTarget(mob, target)) ci.cancel();
    }
}
