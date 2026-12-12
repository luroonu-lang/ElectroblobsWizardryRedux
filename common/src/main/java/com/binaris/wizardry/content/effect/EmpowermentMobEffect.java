package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.api.content.event.SpellCastEvent;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.content.spell.healing.EmpoweringPresence;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.level.Level;

/// Spells cast while empowered get extra potency: [EmpoweringPresence#POTENCY_PER_LEVEL] for each level of the effect.
/// Empowering Presence itself is not boosted, so the effect can't be stacked exponentially.
public class EmpowermentMobEffect extends MagicMobEffect {
    public EmpowermentMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x8367bd);
    }

    @Override
    public void onSpellPreCast(SpellCastEvent.Pre event, MobEffectContext context) {
        if (event.getSpell() instanceof EmpoweringPresence) return;
        float perLevel = Spells.EMPOWERING_PRESENCE.property(EmpoweringPresence.POTENCY_PER_LEVEL);
        event.getModifiers().multiply(SpellModifiers.POTENCY, 1 + perLevel * (context.getEffect().getAmplifier() + 1));
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, 0.03, 0).time(20).color(0.5f, 0.4f, 0.75f).spawn(world);
    }
}
