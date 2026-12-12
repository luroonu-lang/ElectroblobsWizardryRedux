package com.binaris.wizardry.content.spell.healing;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.living.ISpellCaster;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.AreaEffectSpell;
import com.binaris.wizardry.content.spell.abstr.BuffSpell;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Gives the caster and nearby allied spell casters the empowerment effect, which increases the potency of their spells
/// (see [com.binaris.wizardry.content.effect.EmpowermentMobEffect]).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class EmpoweringPresence extends AreaEffectSpell {
    /// The fraction by which potency is increased per level of the empowerment effect.
    public static final SpellProperty<Float> POTENCY_PER_LEVEL = SpellProperty.floatProperty("potency_per_level", 0.15F);

    public EmpoweringPresence() {
        this.alwaysSucceed(true);
        this.targetAllies(true);
    }

    @Override
    protected boolean affectEntity(CastContext ctx, Vec3 origin, LivingEntity target, int targetCount) {
        // Only useful for spell casters
        if (!(target instanceof Player) && !(target instanceof ISpellCaster)) return false;

        if (!ctx.world().isClientSide) {
            int bonusAmplifier = BuffSpell.getStandardBonusAmplifier(ctx.modifiers().getFactor(SpellModifiers.POTENCY));
            target.addEffect(new MobEffectInstance(EBMobEffects.EMPOWERMENT.get(),
                    (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION)),
                    property(DefaultProperties.EFFECT_STRENGTH) + bonusAmplifier));
        }
        return true;
    }

    @Override
    protected void spawnParticle(Level world, double x, double y, double z) {
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, 0.03, 0).time(50).color(0.5f, 0.4f, 0.75f).spawn(world);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.HEALING, SpellTypes.BUFF, SpellAction.POINT_UP, 30, 20, 60)
                .add(DefaultProperties.EFFECT_RADIUS, 5)
                .add(DefaultProperties.EFFECT_DURATION, 900)
                .add(DefaultProperties.EFFECT_STRENGTH, 0)
                .add(POTENCY_PER_LEVEL, 0.15F)
                .build();
    }
}
