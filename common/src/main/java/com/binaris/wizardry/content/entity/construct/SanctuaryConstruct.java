package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.construct.ScaledConstructEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/// A circle of holy ground that undead creatures can't stand on: any undead enemy inside is pushed back out towards
/// the edge and set alight for [DefaultProperties#EFFECT_DURATION] seconds. It doesn't hurt anything else, and it
/// doesn't stop arrows, so a skeleton can still shoot in from outside.
public class SanctuaryConstruct extends ScaledConstructEntity {
    /// Speed at which undead creatures are pushed out.
    private static final double PUSH_SPEED = 0.45;

    public SanctuaryConstruct(EntityType<?> type, Level world) {
        super(type, world);
        this.setBaseSize(Spells.SANCTUARY.property(DefaultProperties.EFFECT_RADIUS) * 2, 3);
    }

    public SanctuaryConstruct(Level world) {
        this(EBEntities.SANCTUARY.get(), world);
    }

    private double getRadius() {
        return getBbWidth() / 2;
    }

    @Override
    public void tick() {
        super.tick();
        double radius = getRadius();

        if (level().isClientSide) {
            // A shimmering golden ring around the edge, and a few motes rising inside
            for (int i = 0; i < 3; i++) {
                float angle = random.nextFloat() * Mth.TWO_PI;
                ParticleBuilder.create(EBParticles.SPARKLE)
                        .pos(getX() + radius * Mth.cos(angle), getY() + 0.1, getZ() + radius * Mth.sin(angle))
                        .velocity(0, 0.03, 0).time(30).color(1, 0.9f, 0.5f).spawn(level());
            }
            if (random.nextInt(3) == 0) {
                double r = random.nextDouble() * radius;
                float angle = random.nextFloat() * Mth.TWO_PI;
                ParticleBuilder.create(EBParticles.SPARKLE).pos(getX() + r * Mth.cos(angle), getY(), getZ() + r * Mth.sin(angle))
                        .velocity(0, 0.05, 0).time(40).color(1, 1, 0.8f).spawn(level());
            }
            return;
        }

        int burnSeconds = Spells.SANCTUARY.property(DefaultProperties.EFFECT_DURATION);
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox())) {
            if (target.getMobType() != MobType.UNDEAD || !isValidTarget(target)) continue;

            Vec3 out = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
            if (out.horizontalDistanceSqr() > radius * radius) continue; // In the box's corners, outside the circle
            if (out.lengthSqr() < 1.0E-4) out = new Vec3(1, 0, 0);
            out = out.normalize().scale(PUSH_SPEED);

            target.setDeltaMovement(out.x, Math.max(target.getDeltaMovement().y, 0.1), out.z);
            target.hurtMarked = true;
            if (!target.isOnFire()) target.setSecondsOnFire(burnSeconds);
        }
    }
}
