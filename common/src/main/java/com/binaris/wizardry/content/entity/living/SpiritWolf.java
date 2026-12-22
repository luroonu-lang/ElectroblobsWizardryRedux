package com.binaris.wizardry.content.entity.living;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Spectral wolf companion summoned by [com.binaris.wizardry.content.spell.earth.SummonSpiritWolf]. It uses the
/// vanilla wolf taming/owner system instead of the minion one, never drops anything and can be dismissed by its owner
/// shift-right-clicking it with a casting item (it then fades out over [#DISPEL_TIME] ticks).
public class SpiritWolf extends Wolf {
    private static final int DISPEL_TIME = 10;
    private int dispelTimer = 0;

    public SpiritWolf(EntityType<? extends Wolf> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4F));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.0D, 10.0F, 2.0F, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
    }

    public float getOpacity() {
        return 1 - (float) dispelTimer / DISPEL_TIME;
    }

    @Override
    public void tick() {
        super.tick();

        if (dispelTimer > 0 && dispelTimer++ > DISPEL_TIME) this.discard();

        if (level().isClientSide) {
            if (tickCount == 1) SpiritWolf.spawnAppearParticles(this);
            double x = getX() - getBbWidth() / 2 + random.nextFloat() * getBbWidth();
            double y = getY() + getBbHeight() * random.nextFloat() + 0.2f;
            double z = getZ() - getBbWidth() / 2 + random.nextFloat() * getBbWidth();
            ParticleBuilder.create(EBParticles.DUST).pos(x, y, z).color(0.8f, 0.8f, 1.0f).shaded(true).spawn(level());
        }
    }

    /// Sparkle burst shown when a spirit creature appears.
    static void spawnAppearParticles(Entity entity) {
        for (int i = 0; i < 15; i++) {
            double x = entity.getX() - entity.getBbWidth() / 2 + entity.level().random.nextFloat() * entity.getBbWidth();
            double y = entity.getY() + entity.getBbHeight() * entity.level().random.nextFloat() + 0.2f;
            double z = entity.getZ() - entity.getBbWidth() / 2 + entity.level().random.nextFloat() * entity.getBbWidth();
            ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).color(0.8f, 0.8f, 1.0f).spawn(entity.level());
        }
    }

    @Override
    public @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        // The owner (but not other players) can dismiss the wolf by shift-clicking it with a wand
        if (this.isTame() && player.getItemInHand(hand).getItem() instanceof ICastItem && this.isOwnedBy(player)
                && player.isShiftKeyDown()) {
            // Prevents accidental double clicking
            if (this.tickCount > 20 && dispelTimer == 0) {
                this.dispelTimer++;
                this.playSound(EBSounds.ENTITY_SPIRIT_WOLF_VANISH.get(), 0.7F, random.nextFloat() * 0.4F + 1.0F);
            }
            // Consume the click so the wand doesn't cast its spell
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public @Nullable Wolf getBreedOffspring(@NotNull ServerLevel level, @NotNull AgeableMob otherParent) {
        return null;
    }

    @Override
    public boolean canMate(@NotNull Animal otherAnimal) {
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
