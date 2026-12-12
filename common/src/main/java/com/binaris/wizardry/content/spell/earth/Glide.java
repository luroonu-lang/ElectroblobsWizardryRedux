package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// While channelled, slows the caster's fall to [#FALL_SPEED] and lets them glide in the direction they're looking.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Glide extends Spell {
    /// Maximum horizontal speed the spell accelerates the caster to.
    public static final SpellProperty<Float> SPEED = SpellProperty.floatProperty("speed", 0.4F);
    public static final SpellProperty<Float> FALL_SPEED = SpellProperty.floatProperty("fall_speed", 0.1F);
    public static final SpellProperty<Float> ACCELERATION = SpellProperty.floatProperty("acceleration", 0.1F);

    @Override
    public boolean isInstantCast() {
        return false;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level world = ctx.world();

        if (caster.getDeltaMovement().y < -0.1 && !caster.isInWater()) {
            // Potency has to apply to the acceleration as well as the speed, otherwise vanilla's drag would cancel it
            float speed = ctx.modifiers().get(SpellModifiers.POTENCY, property(SPEED));
            float acceleration = ctx.modifiers().get(SpellModifiers.POTENCY, property(ACCELERATION));

            Vec3 motion = caster.getDeltaMovement();
            caster.setDeltaMovement(motion.x, -property(FALL_SPEED), motion.z);

            if (Math.abs(motion.x) < speed && Math.abs(motion.z) < speed) {
                Vec3 look = caster.getLookAngle();
                caster.push(look.x * acceleration, 0, look.z * acceleration);
            }

            if (!EBServerConfig.REPLACE_VANILLA_FALL_DAMAGE.get()) caster.fallDistance = 0;
        }

        if (world.isClientSide) {
            double x = caster.getX() - 0.25 + world.random.nextDouble() / 2;
            double y = caster.getY() + world.random.nextDouble();
            double z = caster.getZ() - 0.25 + world.random.nextDouble() / 2;
            ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, -0.1, 0).time(15).color(1f, 1f, 1f).spawn(world);

            x = caster.getX() - 0.25 + world.random.nextDouble() / 2;
            y = caster.getY() + world.random.nextDouble();
            z = caster.getZ() - 0.25 + world.random.nextDouble() / 2;
            ParticleBuilder.create(EBParticles.LEAF).pos(x, y, z).time(20).spawn(world);
        }

        this.playSound(world, caster, ctx.castingTicks(), -1);
        return true;
    }

    /// The glide sound loops while the spell is channelled, ending with the vanilla toast sound like in the original.
    @Override
    protected SoundEvent[] getLoopSounds() {
        return new SoundEvent[]{EBSounds.SPELL_GLIDE.get(), EBSounds.SPELL_GLIDE.get(), SoundEvents.UI_TOAST_OUT};
    }

    @Override
    protected void playSound(Level world, LivingEntity entity, int castTicks, int duration) {
        this.playSoundLoop(world, entity, castTicks);
    }

    @Override
    protected void playSound(Level world, double x, double y, double z, int ticksInUse, int duration) {
        this.playSoundLoop(world, x, y, z, ticksInUse, duration);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.EARTH, SpellTypes.UTILITY, SpellAction.POINT_DOWN, 5, 0, 0)
                .add(SPEED, 0.4F)
                .add(FALL_SPEED, 0.1F)
                .add(ACCELERATION, 0.1F)
                .build();
    }
}
