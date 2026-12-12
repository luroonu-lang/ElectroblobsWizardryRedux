package com.binaris.wizardry.content.blockentity;

import com.binaris.wizardry.api.content.util.EntityUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/// A block entity that remembers who placed it, so spell blocks (snares, thorns...) can tell the caster's allies apart
/// from its enemies. The owner is synced to clients. Equivalent to `TileEntityPlayerSave` from the 1.12.2 version.
public class CasterBlockEntity extends BlockEntity {
    private @Nullable UUID casterUUID;

    public CasterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /// Returns the creature that placed this block, or null if it has none or isn't loaded (died, logged out, changed
    /// dimension...).
    public @Nullable LivingEntity getCaster() {
        if (level == null || casterUUID == null) return null;
        Entity entity = EntityUtil.getEntityByUUID(level, casterUUID);
        return entity instanceof LivingEntity living ? living : null;
    }

    public void setCaster(@Nullable LivingEntity caster) {
        this.casterUUID = caster == null ? null : caster.getUUID();
        setChanged();
    }

    /// Sends this block entity's data to clients.
    public void sync() {
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        casterUUID = tag.hasUUID("casterUUID") ? tag.getUUID("casterUUID") : null;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        if (casterUUID != null) tag.putUUID("casterUUID", casterUUID);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
