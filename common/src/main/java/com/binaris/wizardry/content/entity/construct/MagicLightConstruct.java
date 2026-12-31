package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.content.entity.construct.MagicConstructEntity;
import com.binaris.wizardry.setup.registries.EBEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A magic light that floats above its caster and follows them, lighting the way with an invisible light block that it
/// moves along with it. If the caster leaves, it stays where it is until its lifetime runs out.
public class MagicLightConstruct extends MagicConstructEntity {
    public static final int UPDATE_INTERVAL = 2;
    /// How much of the distance to the caster the light covers each tick.
    private static final double FOLLOW_FACTOR = 0.2;
    /// Further away than this, the light jumps straight to its caster.
    private static final double MAX_DISTANCE = 16;

    private @Nullable BlockPos lightPos;

    // Client-side only: where the server last said the light is, and how many ticks are left to get there
    private Vec3 lerpTarget = Vec3.ZERO;
    private int lerpSteps;

    public MagicLightConstruct(EntityType<?> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public MagicLightConstruct(Level level) {
        this(EBEntities.MAGIC_LIGHT.get(), level);
    }

    /// The place above the caster's head where the light floats.
    public static Vec3 getRestingPlace(LivingEntity caster) {
        return caster.position().add(0, caster.getBbHeight() + 0.5, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved()) return;

        if (level().isClientSide) {
            if (lerpSteps > 0) setPos(position().lerp(lerpTarget, 1.0 / lerpSteps--));
            return;
        }

        LivingEntity caster = getCaster();
        if (caster != null) {
            Vec3 target = getRestingPlace(caster);
            setPos(position().closerThan(target, MAX_DISTANCE) ? position().lerp(target, FOLLOW_FACTOR) : target);
        }
        updateLightBlock();
    }

    private void updateLightBlock() {
        BlockPos pos = blockPosition();
        if (pos.equals(lightPos) && level().getBlockState(pos).is(Blocks.LIGHT)) return;
        // Inside a block, the light stays in the last free space
        if (!level().isEmptyBlock(pos)) return;
        removeLightBlock();
        level().setBlockAndUpdate(pos, Blocks.LIGHT.defaultBlockState());
        lightPos = pos;
    }

    private void removeLightBlock() {
        if (lightPos != null && level().getBlockState(lightPos).is(Blocks.LIGHT)) level().removeBlock(lightPos, false);
        lightPos = null;
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) removeLightBlock();
        super.remove(reason);
    }

    /// Constructs jump straight to each new position by default, which looks jerky on something that follows the player.
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lerpTarget = new Vec3(x, y, z);
        lerpSteps = UPDATE_INTERVAL + 1;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (lightPos != null) tag.put("LightPos", NbtUtils.writeBlockPos(lightPos));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("LightPos")) lightPos = NbtUtils.readBlockPos(tag.getCompound("LightPos"));
    }
}
