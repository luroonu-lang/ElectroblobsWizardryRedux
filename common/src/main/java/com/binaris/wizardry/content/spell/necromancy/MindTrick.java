package com.binaris.wizardry.content.spell.necromancy;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Makes a mob forget its target and leaves it unable to pick another until it's attacked (see
/// [com.binaris.wizardry.content.effect.MindTrickMobEffect]). Players get nausea instead.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class MindTrick extends RaySpell {
    public MindTrick() {
        this.soundValues(0.7f, 1, 0.4f);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof LivingEntity target)) return false;

        if (!ctx.world().isClientSide) {
            int duration = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION));
            if (target instanceof Player) {
                target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, 0), ctx.caster());
            } else if (target instanceof Mob) {
                target.addEffect(new MobEffectInstance(EBMobEffects.MIND_TRICK.get(), duration, 0), ctx.caster());
            }
        } else {
            for (int i = 0; i < 10; i++) {
                ParticleBuilder.create(EBParticles.DARK_MAGIC, ctx.world().random, target.getX(),
                        target.getEyeY(), target.getZ(), 0.25, false).color(0.8f, 0.2f, 1.0f).spawn(ctx.world());
            }
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.NOVICE, Elements.NECROMANCY, SpellTypes.ATTACK, SpellAction.POINT, 10, 0, 40)
                .add(DefaultProperties.RANGE, 8F)
                .add(DefaultProperties.EFFECT_DURATION, 300)
                .build();
    }
}
