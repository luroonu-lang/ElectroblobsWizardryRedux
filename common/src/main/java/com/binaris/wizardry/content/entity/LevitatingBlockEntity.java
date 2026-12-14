package com.binaris.wizardry.content.entity;

import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/// A block picked up by greater telekinesis. It falls like a falling block, but while the spell holds it (see
/// [#suspend()]) it won't settle back into the world. When it does land it puts itself back as a block, or breaks if
/// it can't: it never drops as an item, but a container spills its contents. Moving fast, it hurts and knocks back the creatures it hits.
///
/// 1.12 extended the falling block entity and copied its update method; the 1.20 falling block keeps its block state
/// private, so this is its own entity with the state synced, and the landing logic is a simpler version of the
/// vanilla one.
public class LevitatingBlockEntity extends Entity {
    private static final EntityDataAccessor<BlockState> BLOCK_STATE = SynchedEntityData.defineId(LevitatingBlockEntity.class, EntityDataSerializers.BLOCK_STATE);

    /// The damage multiplier, from the potency of the wand that picked the block up.
    public float damageMultiplier = 1.0f;
    @Nullable
    private UUID casterUUID;
    /// The block entity data of the block, if it had one, so a chest keeps its contents.
    @Nullable
    private CompoundTag blockData;
    private int fallTime;
    private int suspendTimer = 5;

    public LevitatingBlockEntity(EntityType<? extends LevitatingBlockEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public LevitatingBlockEntity(Level level, double x, double y, double z, BlockState state) {
        this(EBEntities.LEVITATING_BLOCK.get(), level);
        this.setBlockState(state);
        this.setPos(x, y, z);
        this.xo = x;
        this.yo = y;
        this.zo = z;
    }

    /// Lifts the block at `pos` out of the world, keeping its block entity data, and adds the levitating block.
    public static LevitatingBlockEntity lift(Level level, BlockPos pos, @Nullable LivingEntity caster, float damageMultiplier) {
        BlockState state = level.getBlockState(pos);
        LevitatingBlockEntity block = new LevitatingBlockEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, state);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) {
            block.blockData = blockEntity.saveWithoutMetadata();
            // The contents now only exist in the levitating block: the old block entity is emptied (as /setblock does)
            // and removed, so the block can't spill them when it's removed, and a menu someone still has open on it
            // can't take them out
            Clearable.tryClear(blockEntity);
            level.removeBlockEntity(pos);
        }
        block.damageMultiplier = damageMultiplier;
        block.setCaster(caster);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.addFreshEntity(block);
        return block;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(BLOCK_STATE, Blocks.SAND.defaultBlockState());
    }

    public BlockState getBlockState() {
        return entityData.get(BLOCK_STATE);
    }

    public void setBlockState(BlockState state) {
        entityData.set(BLOCK_STATE, state);
    }

    /// Stops the block settling for the next 5 ticks. The spell calls this every tick it holds the block.
    public void suspend() {
        suspendTimer = 5;
    }

    @Nullable
    public LivingEntity getCaster() {
        if (casterUUID == null || !(level() instanceof ServerLevel serverLevel)) return null;
        return serverLevel.getEntity(casterUUID) instanceof LivingEntity living ? living : null;
    }

    public void setCaster(@Nullable LivingEntity caster) {
        this.casterUUID = caster == null ? null : caster.getUUID();
    }

    public boolean isValidTarget(Entity target) {
        return AllyDesignation.isValidTarget(getCaster(), target);
    }

    @Override
    public void tick() {
        if (suspendTimer > 0) suspendTimer--;

        BlockState state = getBlockState();
        if (state.isAir()) {
            discard();
            return;
        }

        fallTime++;

        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
        move(MoverType.SELF, getDeltaMovement());

        if (!level().isClientSide) {
            BlockPos pos = blockPosition();

            if (!onGround()) {
                if (fallTime > 100 && (pos.getY() <= level().getMinBuildHeight() || pos.getY() > level().getMaxBuildHeight()) || fallTime > 600) {
                    breakBlock(pos);
                }
            } else {
                setDeltaMovement(getDeltaMovement().multiply(0.7, -0.5, 0.7));
                if (suspendTimer == 0 && !level().getBlockState(pos).is(Blocks.MOVING_PISTON)) place(state, pos);
            }
        }

        setDeltaMovement(getDeltaMovement().scale(0.98));

        if (!level().isClientSide) hitEntities();
    }

    /// Puts the block back into the world at `pos`, or breaks it if it can't go there.
    private void place(BlockState state, BlockPos pos) {
        discard();

        boolean canReplace = level().getBlockState(pos).canBeReplaced(new DirectionalPlaceContext(level(), pos, Direction.DOWN, ItemStack.EMPTY, Direction.UP));
        boolean supported = !FallingBlock.isFree(level().getBlockState(pos.below()));

        if (canReplace && supported && state.canSurvive(level(), pos) && level().setBlock(pos, state, Block.UPDATE_ALL)) {
            if (blockData != null && state.hasBlockEntity()) {
                BlockEntity blockEntity = level().getBlockEntity(pos);
                if (blockEntity != null) {
                    CompoundTag tag = blockEntity.saveWithoutMetadata();
                    for (String key : blockData.getAllKeys()) {
                        tag.put(key, blockData.get(key).copy());
                    }
                    blockEntity.load(tag);
                    blockEntity.setChanged();
                }
            }
        } else {
            // Never drops the block; if it can't go back into the world it breaks
            spillContents(pos);
            level().levelEvent(2001, pos, Block.getId(state));
        }
    }

    private void breakBlock(BlockPos pos) {
        discard();
        spillContents(pos);
        level().levelEvent(2001, pos, Block.getId(getBlockState()));
    }

    /// Breaks the block in mid-air (the void opal's black hole does this), spilling anything inside it.
    public void shatter() {
        if (level().isClientSide || isRemoved()) return;
        breakBlock(blockPosition());
    }

    /// Drops what was inside the block (a chest's items, for example) so a broken block doesn't delete it.
    private void spillContents(BlockPos pos) {
        BlockState state = getBlockState();
        if (blockData == null || !(state.getBlock() instanceof EntityBlock entityBlock)) return;

        BlockEntity blockEntity = entityBlock.newBlockEntity(pos, state);
        if (blockEntity == null) return;
        blockEntity.setLevel(level()); // Loot table containers need it to unpack their loot
        blockEntity.load(blockData);
        if (blockEntity instanceof Container container) {
            Containers.dropContents(level(), this, container);
        } else if (blockEntity instanceof CampfireBlockEntity campfire) {
            Containers.dropContents(level(), blockPosition(), campfire.getItems());
        } else if (blockEntity instanceof LecternBlockEntity lectern && lectern.hasBook()) {
            spawnAtLocation(lectern.getBook());
        }
        blockData = null;
    }

    private void hitEntities() {
        Vec3 motion = getDeltaMovement();
        double velocitySquared = motion.lengthSqr();
        if (velocitySquared < 0.2) return;

        List<Entity> hit = level().getEntities(this, getBoundingBox(), e -> e instanceof LivingEntity && isValidTarget(e));

        for (Entity entity : hit) {
            float damage = Spells.GREATER_TELEKINESIS.property(DefaultProperties.DAMAGE) * damageMultiplier;
            damage *= (float) Math.min(1, velocitySquared / 0.4); // Less damage at low speeds

            entity.hurt(MagicDamageSource.causeIndirectMagicDamage(this, getCaster(), EBDamageSources.FORCE), damage);

            double dx = -motion.x;
            double dz = -motion.z;
            while (dx * dx + dz * dz < 1.0E-4D) {
                dx = (Math.random() - Math.random()) * 0.01D;
                dz = (Math.random() - Math.random()) * 0.01D;
            }
            ((LivingEntity) entity).knockback(0.6, dx, dz);
        }
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        setBlockState(NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("BlockState")));
        if (tag.hasUUID("casterUUID")) casterUUID = tag.getUUID("casterUUID");
        damageMultiplier = tag.getFloat("damageMultiplier");
        fallTime = tag.getInt("Time");
        if (tag.contains("TileEntityData")) blockData = tag.getCompound("TileEntityData");
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        tag.put("BlockState", NbtUtils.writeBlockState(getBlockState()));
        if (casterUUID != null) tag.putUUID("casterUUID", casterUUID);
        tag.putFloat("damageMultiplier", damageMultiplier);
        tag.putInt("Time", fallTime);
        if (blockData != null) tag.put("TileEntityData", blockData);
    }
}
