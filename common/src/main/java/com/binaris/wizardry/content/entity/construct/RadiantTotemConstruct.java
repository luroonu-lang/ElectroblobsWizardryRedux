package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/// Heals the nearest hurt allies (the caster included) with beams of light, slower than the healing aura, and uses
/// the targets left over to burn the nearest enemies with radiant damage.
public class RadiantTotemConstruct extends TotemConstruct {
    public RadiantTotemConstruct(EntityType<?> type, Level world) {
        super(type, world);
    }

    public RadiantTotemConstruct(Level world) {
        this(EBEntities.RADIANT_TOTEM.get(), world);
    }

    @Override
    protected int getBaseEffectRadius() {
        return Spells.RADIANT_TOTEM.property(DefaultProperties.EFFECT_RADIUS);
    }

    @Override
    protected int getBaseMaxTargets() {
        return Spells.RADIANT_TOTEM.property(DefaultProperties.MAX_TARGETS);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return EBSounds.ENTITY_RADIANT_TOTEM_AMBIENT.get();
    }

    @Override
    protected int getParticleColour() {
        return 0xffffff;
    }

    @Override
    protected int getParticleFade() {
        return 0xffec90;
    }

    @Override
    protected void tickTotem(double radius, int maxTargets) {
        LivingEntity caster = getCaster();

        List<LivingEntity> nearby = EntityUtil.getLivingWithinRadius(radius, getX(), getY(), getZ(), level());
        nearby.sort(Comparator.comparingDouble(e -> e.distanceToSqr(this)));

        List<LivingEntity> allies = nearby.stream()
                .filter(e -> e == caster || (caster != null && AllyDesignation.isAllied(caster, e)))
                .collect(Collectors.toList());
        nearby.removeAll(allies);

        int targetsRemaining = maxTargets;

        while (!allies.isEmpty() && targetsRemaining > 0) {
            LivingEntity ally = allies.remove(0);
            if (ally.getHealth() >= ally.getMaxHealth()) continue;

            if (!level().isClientSide && ally.tickCount % 8 == 0) {
                ally.heal(Spells.RADIANT_TOTEM.property(DefaultProperties.HEALTH));
            }
            targetsRemaining--;

            if (level().isClientSide) spawnBeam(ally);
        }

        while (!nearby.isEmpty() && targetsRemaining > 0) {
            LivingEntity target = nearby.remove(0);
            if (!isLiving(target) || !isValidTarget(target)) continue;

            if (!level().isClientSide && shouldDamage(target)) {
                // Like 1.12, potency gives more targets instead of more damage
                EntityUtil.attackEntityWithoutKnockback(target,
                        MagicDamageSource.causeIndirectMagicDamage(this, caster, EBDamageSources.RADIANT),
                        Spells.RADIANT_TOTEM.property(DefaultProperties.DAMAGE));
            }
            targetsRemaining--;

            if (level().isClientSide) spawnBeam(target);
        }
    }

    private void spawnBeam(LivingEntity target) {
        ParticleBuilder.create(EBParticles.BEAM).pos(position().add(0, getBbHeight() / 2, 0)).target(target)
                .color(1, 0.6f + 0.3f * random.nextFloat(), 0.2f).spawn(level());
    }

    @Override
    public void despawn() {
        if (!level().isClientSide) this.playSound(EBSounds.ENTITY_RADIANT_TOTEM_VANISH.get(), 1, 1);
        super.despawn();
    }
}
