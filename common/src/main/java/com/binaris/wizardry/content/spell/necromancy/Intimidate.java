package com.binaris.wizardry.content.spell.necromancy;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.effect.FearMobEffect;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.AreaEffectSpell;
import com.binaris.wizardry.content.spell.abstr.BuffSpell;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Frightens nearby creatures, which stop attacking and run away from the caster (see [FearMobEffect]).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Intimidate extends AreaEffectSpell {
    public Intimidate() {
        this.alwaysSucceed(true);
    }

    @Override
    public boolean canCastByLocation() {
        return false; // There's no one to be afraid of
    }

    @Override
    protected boolean affectEntity(CastContext ctx, Vec3 origin, LivingEntity target, int targetCount) {
        if (ctx.caster() == null || !(target instanceof PathfinderMob)) return true;

        if (!ctx.world().isClientSide) {
            int bonusAmplifier = BuffSpell.getStandardBonusAmplifier(ctx.modifiers().getFactor(SpellModifiers.POTENCY));
            FearMobEffect.setFearSource(target, ctx.caster());
            target.addEffect(new MobEffectInstance(EBMobEffects.FEAR.get(),
                    (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION)),
                    property(DefaultProperties.EFFECT_STRENGTH) + bonusAmplifier), ctx.caster());
        }
        return true;
    }

    @Override
    protected void spawnParticleEffect(CastContext ctx, Vec3 origin, double radius) {
        if (ctx.caster() != null) origin = ctx.caster().getEyePosition(1);

        for (int i = 0; i < 30; i++) {
            double x = origin.x - 1 + ctx.world().random.nextDouble() * 2;
            double y = origin.y - 0.25 + ctx.world().random.nextDouble() * 0.5;
            double z = origin.z - 1 + ctx.world().random.nextDouble() * 2;
            ParticleBuilder.create(EBParticles.DARK_MAGIC).pos(x, y, z).color(0.9f, 0.1f, 0).spawn(ctx.world());
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.NECROMANCY, SpellTypes.ALTERATION, SpellAction.SUMMON, 20, 0, 100)
                .add(DefaultProperties.EFFECT_RADIUS, 8)
                .add(DefaultProperties.EFFECT_DURATION, 600)
                .add(DefaultProperties.EFFECT_STRENGTH, 0)
                .build();
    }
}
