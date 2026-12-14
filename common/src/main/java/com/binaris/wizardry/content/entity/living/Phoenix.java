package com.binaris.wizardry.content.entity.living;

import com.binaris.wizardry.api.content.entity.living.ISpellCaster;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.internal.EntityCastContext;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.content.entity.goal.AttackSpellGoal;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/// Fiery bird summoned by the Summon Phoenix spell. It hovers 2-3 blocks above the ground and attacks with
/// [Spells#FLAME_RAY] (7 seconds of fire, then 3 seconds of cooldown). Owner, lifetime and targeting are handled by the
/// minion system ([com.binaris.wizardry.content.spell.abstr.MinionSpell]).
public class Phoenix extends PathfinderMob implements ISpellCaster {
    private static final EntityDataAccessor<String> CONTINUOUS_SPELL = SynchedEntityData.defineId(Phoenix.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> SPELL_COUNTER = SynchedEntityData.defineId(Phoenix.class, EntityDataSerializers.INT);
    /// Entity id of the current target, so the client can draw the flame ray at it.
    private static final EntityDataAccessor<Integer> SPELL_TARGET_ID = SynchedEntityData.defineId(Phoenix.class, EntityDataSerializers.INT);
    private static final double AI_SPEED = 0.5;

    public Phoenix(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 30.0D)
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.MOVEMENT_SPEED, AI_SPEED);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CONTINUOUS_SPELL, Spells.NONE.getLocation().toString());
        this.entityData.define(SPELL_COUNTER, 0);
        this.entityData.define(SPELL_TARGET_ID, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new LookAtPlayerGoal(this, LivingEntity.class, 8.0F));
        // Can attack for 7 seconds, then must cool down for 3
        this.goalSelector.addGoal(1, new AttackSpellGoal<>(this, AI_SPEED, 15f, 60, 140));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
    }

    @Override
    public void aiStep() {
        // Makes the phoenix hover
        Integer floorLevel = BlockUtil.getNearestFloor(level(), blockPosition(), 4);
        double motionY;
        if (floorLevel == null || this.getY() - floorLevel > 3) motionY = -0.1;
        else if (this.getY() - floorLevel < 2) motionY = 0.1;
        else motionY = 0;
        this.setDeltaMovement(getDeltaMovement().x, motionY, getDeltaMovement().z);

        if (level().isClientSide) {
            for (int i = 0; i < 2; i++) {
                level().addParticle(ParticleTypes.FLAME, getX() + (random.nextDouble() - 0.5) * getBbWidth(),
                        getY() + getBbHeight() / 2 + random.nextDouble() * getBbHeight() / 2,
                        getZ() + (random.nextDouble() - 0.5) * getBbWidth(), 0, -0.1, 0);
            }
            if (tickCount == 1) spawnFlameBurst();
            castContinuousSpellOnClient();
        } else {
            if (random.nextInt(24) == 0) {
                this.playSound(EBSounds.ENTITY_PHOENIX_BURN.get(), 1.0F + random.nextFloat(), random.nextFloat() * 0.7F + 0.3F);
            }
            if (tickCount % 22 == 0) this.playSound(EBSounds.ENTITY_PHOENIX_FLAP.get(), 1.0F, 1.0F);
        }

        // Lets the phoenix walk (and therefore path find and attack) while hovering in mid-air
        this.setOnGround(true);

        super.aiStep();
    }

    private void spawnFlameBurst() {
        for (int i = 0; i < 15; i++) {
            level().addParticle(ParticleTypes.FLAME, getX() + random.nextFloat() - 0.5f,
                    getY() + random.nextFloat() * getBbHeight(), getZ() + random.nextFloat() - 0.5f, 0, 0, 0);
        }
    }

    private void castContinuousSpellOnClient() {
        Spell spell = getContinuousSpell();
        int counter = getSpellCounter();
        if (spell == Spells.NONE || counter <= 0) return;

        if (level().getEntity(entityData.get(SPELL_TARGET_ID)) instanceof LivingEntity target) {
            spell.cast(new EntityCastContext(level(), this, InteractionHand.MAIN_HAND, counter, target, getModifiers()));
        }
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        if (!level().isClientSide) this.entityData.set(SPELL_TARGET_ID, target == null ? -1 : target.getId());
    }

    @Override
    public @NotNull List<Spell> getSpells() {
        return List.of(Spells.FLAME_RAY);
    }

    @Override
    public @NotNull Spell getContinuousSpell() {
        Spell spell = Services.REGISTRY_UTIL.getSpell(ResourceLocation.tryParse(this.entityData.get(CONTINUOUS_SPELL)));
        return spell == null ? Spells.NONE : spell;
    }

    @Override
    public void setContinuousSpell(Spell spell) {
        this.entityData.set(CONTINUOUS_SPELL, spell.getLocation().toString());
    }

    @Override
    public int getSpellCounter() {
        return this.entityData.get(SPELL_COUNTER);
    }

    @Override
    public void setSpellCounter(int count) {
        this.entityData.set(SPELL_COUNTER, count);
    }

    @Override
    protected float getStandingEyeHeight(@NotNull Pose pose, @NotNull EntityDimensions dimensions) {
        // Makes the flames come from the phoenix's head rather than its body
        return 2.1F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return EBSounds.ENTITY_PHOENIX_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) {
        return EBSounds.ENTITY_PHOENIX_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return EBSounds.ENTITY_PHOENIX_DEATH.get();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, @NotNull DamageSource source) {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public int getExperienceReward() {
        return 0;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
