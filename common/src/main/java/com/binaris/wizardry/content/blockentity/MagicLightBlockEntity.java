package com.binaris.wizardry.content.blockentity;

import com.binaris.wizardry.setup.registries.EBBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Timer for the magic light: removes the light when its lifetime runs out (a negative lifetime means it's permanent).
/// The lifetime is synced so the renderer can shrink the light before it disappears.
public class MagicLightBlockEntity extends BlockEntityTimer {
    public MagicLightBlockEntity(BlockPos pos, BlockState state) {
        super(EBBlockEntities.MAGIC_LIGHT.get(), pos, state, 600);
    }

    @Override
    public void setLifetime(int lifetime) {
        super.setLifetime(lifetime);
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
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
