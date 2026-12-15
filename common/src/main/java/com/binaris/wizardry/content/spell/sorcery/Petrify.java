package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.content.effect.PetrifiedMobEffect;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Turns the target mob to stone (see [PetrifiedMobEffect]). It can't move or be hurt, and stays stone until something
/// breaks it out or, once the minimum duration has passed, it breaks out by itself in the dark.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Petrify extends RaySpell {
    /// How long the target stays stone at least, in ticks. More accurate than the usual effect duration, since in
    /// bright light it never breaks out by itself.
    public static final SpellProperty<Integer> MINIMUM_EFFECT_DURATION = SpellProperty.intProperty("minimum_effect_duration", 900);

    public Petrify() {
        this.soundValues(1, 1.1f, 0.2f);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!ctx.world().isClientSide && entityHit.getEntity() instanceof LivingEntity target) {
            int duration = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(MINIMUM_EFFECT_DURATION));
            PetrifiedMobEffect.petrify(target, duration, ctx.caster());
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return true;
    }

    @Override
    protected void spawnParticle(CastContext ctx, double x, double y, double z, double vx, double vy, double vz) {
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).time(12 + ctx.world().random.nextInt(8))
                .color(0.2f, 0.2f, 0.2f).spawn(ctx.world());
        ParticleBuilder.create(EBParticles.DARK_MAGIC).pos(x, y, z).color(0.1f, 0.1f, 0.1f).spawn(ctx.world());
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.SORCERY, SpellTypes.ATTACK, SpellAction.POINT, 40, 20, 100)
                .add(DefaultProperties.RANGE, 10F)
                .add(MINIMUM_EFFECT_DURATION, 900)
                .build();
    }
}
