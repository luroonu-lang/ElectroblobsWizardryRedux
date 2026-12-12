package com.binaris.wizardry.content.entity.living;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Saddled spectral horse summoned by [com.binaris.wizardry.content.spell.earth.SummonSpiritHorse]. Its saddle and
/// inventory can't be accessed, it drops nothing and it vanishes 10 seconds after being dismounted, or when its owner
/// shift-right-clicks it with a casting item.
public class SpiritHorse extends Horse {
    private static final int DISPEL_TIME = 10;
    private static final int IDLE_TIME = 200;
    private int dispelTimer = 0;
    private int idleTimer = 0;

    public SpiritHorse(EntityType<? extends Horse> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 24.0D);
    }

    /// Rolls movement speed and jump strength the same way vanilla horses do (health is fixed at 24).
    public void randomizeSpiritAttributes() {
        double speed = (0.45 + random.nextDouble() * 0.3 + random.nextDouble() * 0.3 + random.nextDouble() * 0.3) * 0.25;
        double jump = 0.4 + random.nextDouble() * 0.2 + random.nextDouble() * 0.2 + random.nextDouble() * 0.2;
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        this.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(jump);
        this.setHealth(this.getMaxHealth());
    }

    public float getOpacity() {
        return 1 - (float) dispelTimer / DISPEL_TIME;
    }

    private void startDispel() {
        if (dispelTimer != 0) return;
        this.dispelTimer++;
        this.playSound(EBSounds.ENTITY_SPIRIT_HORSE_VANISH.get(), 0.7F, random.nextFloat() * 0.4F + 1.0F);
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
            return;
        }

        // The spirit horse disappears a short time after being dismounted
        if (!this.isVehicle()) this.idleTimer++;
        else this.idleTimer = 0;

        if (this.idleTimer > IDLE_TIME) startDispel();
    }

    @Override
    public @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        // The owner can dismiss the horse by shift-clicking it with a wand (plain clicking mounts it)
        if (player.getItemInHand(hand).getItem() instanceof ICastItem && player.getUUID().equals(this.getOwnerUUID())
                && player.isShiftKeyDown()) {
            if (this.tickCount > 20) startDispel();
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        // No inventory screen, no armor, no feeding: just ride it
        if (player.isShiftKeyDown() || !this.getPassengers().isEmpty()) return InteractionResult.PASS;
        this.doPlayerRide(player);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void openCustomInventoryScreen(@NotNull Player player) {
    }

    @Override
    protected void dropEquipment() {
    }

    @Override
    public int getArmorValue() {
        return 0;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(@NotNull ServerLevel level, @NotNull AgeableMob otherParent) {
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
