package com.binaris.wizardry.content.spell.ice;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.effect.FrozenSolidMobEffect;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Freezes the target mob solid (see [FrozenSolidMobEffect]).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class IceStatue extends RaySpell {
    public IceStatue() {
        this.soundValues(1, 1.4f, 0.4f);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!ctx.world().isClientSide && entityHit.getEntity() instanceof LivingEntity target) {
            int duration = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION));
            if (FrozenSolidMobEffect.freeze(target, duration, ctx.caster())) {
                ctx.world().playSound(null, target.getX(), target.getY(), target.getZ(), EBSounds.SPELL_ICE_STATUE_FREEZE.get(),
                        SoundSource.PLAYERS, getVolume(), getPitch() + getPitchVariation() * (ctx.world().random.nextFloat() - 0.5f));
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
        return true;
    }

    @Override
    protected void playSound(Level world, double x, double y, double z, int ticksInUse, int duration) {
        world.playSound(null, x, y, z, EBSounds.SPELL_ICE_STATUE_SHOOT.get(), SoundSource.PLAYERS, getVolume(),
                getPitch() + getPitchVariation() * (world.random.nextFloat() - 0.5f));
    }

    @Override
    protected void spawnParticle(CastContext ctx, double x, double y, double z, double vx, double vy, double vz) {
        float brightness = 0.5f + ctx.world().random.nextFloat() * 0.5f;
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).time(12 + ctx.world().random.nextInt(8))
                .color(brightness, brightness + 0.1f, 1.0f).spawn(ctx.world());
        ParticleBuilder.create(EBParticles.SNOW).pos(x, y, z).time(20 + ctx.world().random.nextInt(10)).spawn(ctx.world());
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.ICE, SpellTypes.ATTACK, SpellAction.POINT, 15, 0, 40)
                .add(DefaultProperties.RANGE, 10F)
                .add(DefaultProperties.EFFECT_DURATION, 400)
                .build();
    }
}
