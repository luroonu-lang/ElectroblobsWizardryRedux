package com.binaris.wizardry.content;

import com.binaris.wizardry.api.content.event.EBPlayerJoinServerEvent;
import com.binaris.wizardry.core.networking.s2c.HandbookProgressS2C;
import com.binaris.wizardry.core.platform.Services;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/// Server side of the wizard's handbook progression (1.12's `WizardryEventHandler#syncAdvancements`): sections of the
/// handbook are unlocked by advancements, so the client is sent the player's completed advancements when they join and
/// again whenever they complete one.
public final class HandbookProgress {
    private HandbookProgress() {
    }

    public static void onPlayerJoin(EBPlayerJoinServerEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) sync(player, false);
    }

    /// Called when the player completes an advancement
    public static void onAdvancementCompleted(ServerPlayer player, Advancement advancement) {
        if (isRecipeAdvancement(advancement.getId())) return;
        sync(player, true);
    }

    /// Sends the client every non-recipe advancement the player has completed
    ///
    /// @param showToasts whether the client should show a toast for each section that becomes unlocked
    public static void sync(ServerPlayer player, boolean showToasts) {
        MinecraftServer server = player.getServer();
        // Advancements can be awarded while the player is still logging in, before they can be sent anything
        if (server == null || player.connection == null) return;

        List<ResourceLocation> completed = new ArrayList<>();
        for (Advancement advancement : server.getAdvancements().getAllAdvancements()) {
            if (isRecipeAdvancement(advancement.getId())) continue;
            if (player.getAdvancements().getOrStartProgress(advancement).isDone()) completed.add(advancement.getId());
        }

        Services.NETWORK_HELPER.sendTo(player, new HandbookProgressS2C(showToasts, completed));
    }

    /// There is one of these for every recipe, and none of them unlock anything in the handbook
    private static boolean isRecipeAdvancement(ResourceLocation id) {
        return id.getPath().startsWith("recipes/");
    }
}
