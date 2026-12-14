package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Not from 1.12: an original master spell. The creature it's aimed at is thrown a few blocks up and held paralysed
/// in mid-air (see [com.binaris.wizardry.content.effect.AerialPrisonMobEffect]); when it ends, it falls. Cast by a
/// player without aiming at a creature, it does the same to the caster, who can then cast from up there.
///
/// Like greater telekinesis, players can't cast it at other players if the server doesn't let players move each
/// other, and players wearing the amulet of anchoring are immune.
public class AerialPrison extends RaySpell {
    /// How many blocks up the target is thrown before it's held.
    public static final SpellProperty<Float> LIFT_HEIGHT = SpellProperty.floatProperty("lift_height", 4F);
    /// The gravity of living entities, in blocks per tick squared.
    private static final double GRAVITY = 0.08;

    public AerialPrison() {
        this.soundValues(1, 1.2f, 0.2f);
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof LivingEntity target)) return false;
        Level level = ctx.world();

        if (!EntityUtil.canEntityBeMoved(ctx.caster(), target)) {
            if (!level.isClientSide && ctx.caster() instanceof Player player) {
                player.displayClientMessage(Component.translatable("spell.resist", target.getName(), this.getDescriptionFormatted()), true);
            }
            return false;
        }

        if (level.isClientSide) {
            if (ctx.caster() != null) {
                ParticleBuilder.create(EBParticles.BEAM).entity(ctx.caster()).pos(origin.subtract(ctx.caster().position()))
                        .target(target).color(0.6f, 0.9f, 1).spawn(level);
            }
            spawnBurst(level, target);
        } else {
            imprison(ctx, target);
            // Players move themselves, so the push has to be sent to them
            target.hurtMarked = true;
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return imprisonCaster(ctx);
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return imprisonCaster(ctx);
    }

    /// Not aimed at a creature: a player caster imprisons themselves. NPCs never do, they just missed.
    private boolean imprisonCaster(CastContext ctx) {
        if (!(ctx.caster() instanceof Player player)) return false;

        if (ctx.world().isClientSide) {
            // The player's own client moves them, so the push is given here
            lift(player, property(LIFT_HEIGHT));
            spawnBurst(ctx.world(), player);
        } else {
            player.addEffect(new MobEffectInstance(EBMobEffects.AERIAL_PRISON.get(), duration(ctx)), player);
        }
        return true;
    }

    private void imprison(CastContext ctx, LivingEntity target) {
        lift(target, property(LIFT_HEIGHT));
        target.addEffect(new MobEffectInstance(EBMobEffects.AERIAL_PRISON.get(), duration(ctx)), ctx.caster());
    }

    private int duration(CastContext ctx) {
        return (int) (property(DefaultProperties.EFFECT_DURATION) * ctx.modifiers().getFactor(SpellModifiers.DURATION));
    }

    /// Gives the entity the upward speed that takes it `height` blocks up (a bit less, because of air drag).
    private static void lift(LivingEntity entity, float height) {
        entity.setDeltaMovement(0, Math.sqrt(2 * GRAVITY * height), 0);
        entity.hasImpulse = true;
    }

    private static void spawnBurst(Level level, LivingEntity entity) {
        for (int i = 0; i < 15; i++) {
            ParticleBuilder.create(EBParticles.SPARKLE, entity).velocity(0, 0.1, 0).time(15).color(0.6f, 0.9f, 1).spawn(level);
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.SORCERY, SpellTypes.ALTERATION, SpellAction.POINT, 60, 20, 200)
                .add(DefaultProperties.RANGE, 16F)
                .add(DefaultProperties.EFFECT_DURATION, 120)
                .add(LIFT_HEIGHT, 4F)
                .build();
    }
}
