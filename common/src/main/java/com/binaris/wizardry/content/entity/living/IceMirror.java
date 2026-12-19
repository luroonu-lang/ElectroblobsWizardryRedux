package com.binaris.wizardry.content.entity.living;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.NotNull;

/// A short-lived [Decoy] made of ice by the Ice Mirror spell. Like a decoy it draws mobs away from its caster, but the
/// first time anyone other than its caster hits it, or when its time runs out, it shatters: creatures around it take
/// frost damage and are slowed by frost. It shatters only once, so it can't be farmed for damage.
public class IceMirror extends Decoy {
    private float damageMultiplier = 1;

    public IceMirror(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public IceMirror(Level level, LivingEntity caster, int lifetime, float damageMultiplier) {
        super(EBEntities.ICE_MIRROR.get(), level, caster, lifetime);
        this.damageMultiplier = damageMultiplier;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && tickCount % 3 == 0) {
            ParticleBuilder.create(EBParticles.SNOW)
                    .pos(getX() + (random.nextDouble() - 0.5) * getBbWidth(), getY() + random.nextDouble() * getBbHeight(),
                            getZ() + (random.nextDouble() - 0.5) * getBbWidth())
                    .time(20).spawn(level());
        }
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        // Shatters when hit by anything but its own caster; the hit itself does nothing, the mirror is still invulnerable
        if (!level().isClientSide && source.getEntity() instanceof LivingEntity attacker && attacker != getCaster()) {
            vanish();
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void vanish() {
        if (isRemoved()) return;
        shatter();
        super.vanish();
    }

    private void shatter() {
        if (!(level() instanceof ServerLevel server)) return;

        LivingEntity caster = getCaster();
        float radius = Spells.ICE_MIRROR.property(DefaultProperties.EFFECT_RADIUS);
        float damage = Spells.ICE_MIRROR.property(DefaultProperties.DAMAGE) * damageMultiplier;
        int duration = Spells.ICE_MIRROR.property(DefaultProperties.EFFECT_DURATION);
        int strength = Spells.ICE_MIRROR.property(DefaultProperties.EFFECT_STRENGTH);

        for (LivingEntity target : EntityUtil.getLivingWithinRadius(radius, getX(), getY(), getZ(), server)) {
            if (target == this || target == caster || target instanceof Decoy) continue;
            if (caster != null && !AllyDesignation.isValidTarget(caster, target)) continue;

            target.hurt(MagicDamageSource.causeIndirectMagicDamage(this, caster, EBDamageSources.FROST), damage);
            target.addEffect(new MobEffectInstance(EBMobEffects.FROST.get(), duration, strength));
        }

        double y = getY() + getBbHeight() / 2;
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
                getX(), y, getZ(), 40, 0.4, 0.6, 0.4, 0.1);
        server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), y, getZ(), 30, radius / 2, 0.5, radius / 2, 0.05);
        server.playSound(null, getX(), getY(), getZ(), EBSounds.ENTITY_ICE_MIRROR_SHATTER.get(), SoundSource.PLAYERS, 1, 1);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("DamageMultiplier", damageMultiplier);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DamageMultiplier")) damageMultiplier = tag.getFloat("DamageMultiplier");
    }
}
