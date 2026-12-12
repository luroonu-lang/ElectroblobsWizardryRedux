package com.binaris.wizardry.core.networking.s2c;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.core.networking.ClientMessageHandler;
import com.binaris.wizardry.core.networking.abst.Message;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/// Sent to everyone in the dimension when a player arrives at a stone circle with the transportation spell, so they
/// see the arrival particles and hear the sound.
public class TransportationS2C implements Message {
    public static final ResourceLocation ID = WizardryMainMod.location("transportation");
    private final BlockPos destination;

    public TransportationS2C(BlockPos destination) {
        this.destination = destination;
    }

    public TransportationS2C(FriendlyByteBuf buf) {
        this.destination = buf.readBlockPos();
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(destination);
    }

    @Override
    public void handleClient() {
        ClientMessageHandler.transportation(this);
    }

    public BlockPos getDestination() {
        return destination;
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }
}
