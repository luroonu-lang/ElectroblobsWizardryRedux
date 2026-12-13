package com.binaris.wizardry.core.networking.s2c;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.client.gui.screens.handbook.HandbookData;
import com.binaris.wizardry.core.networking.abst.Message;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/// Sends the client the advancements a player has completed, which unlock sections of the wizard's handbook. The
/// client can't work this out by itself because it is only told about advancements that have a display.
public class HandbookProgressS2C implements Message {
    public static final ResourceLocation ID = WizardryMainMod.location("handbook_progress");
    private final boolean showToasts;
    private final List<ResourceLocation> completed;

    public HandbookProgressS2C(boolean showToasts, List<ResourceLocation> completed) {
        this.showToasts = showToasts;
        this.completed = completed;
    }

    public HandbookProgressS2C(FriendlyByteBuf buf) {
        this.showToasts = buf.readBoolean();
        this.completed = buf.readList(FriendlyByteBuf::readResourceLocation);
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(showToasts);
        buf.writeCollection(completed, FriendlyByteBuf::writeResourceLocation);
    }

    @Override
    public void handleClient() {
        HandbookData.updateUnlockStatus(showToasts, completed);
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }
}
