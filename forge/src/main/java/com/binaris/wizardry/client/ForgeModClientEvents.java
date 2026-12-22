package com.binaris.wizardry.client;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.setup.registries.client.EBKeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD, modid = WizardryMainMod.MOD_ID)
public class ForgeModClientEvents {
    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HELMET.id(), "screen_overlays", (forgeGui, guiGraphics, partialTicks, width, height) ->
                ScreenOverlays.render(guiGraphics, width, height));
        event.registerBelow(VanillaGuiOverlay.CROSSHAIR.id(), "charge_meter", (forgeGui, guiGraphics, partialTicks, width, height) -> {
            Player player = Minecraft.getInstance().player;

            InteractionHand hand = getSpellHudHand(player);
            if (hand == null) return;
            SpellGUIDisplay.renderChargeMeter(guiGraphics, player, player.getItemInHand(hand), width, height, partialTicks);
        });
        event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "spell_hud", (forgeGui, guiGraphics, partialTicks, width, height) -> {
            Player player = Minecraft.getInstance().player;

            InteractionHand hand = getSpellHudHand(player);
            if (hand == null) return;
            SpellGUIDisplay.renderSpellHUD(guiGraphics, guiGraphics.pose(), player, player.getItemInHand(hand), hand == InteractionHand.MAIN_HAND, width, height, partialTicks, true);
        });
        event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "spell_hud_text", (forgeGui, guiGraphics, partialTicks, width, height) -> {
            Player player = Minecraft.getInstance().player;

            InteractionHand hand = getSpellHudHand(player);
            if (hand == null) return;
            SpellGUIDisplay.renderSpellHUD(guiGraphics, guiGraphics.pose(), player, player.getItemInHand(hand), hand == InteractionHand.MAIN_HAND, width, height, partialTicks, false);
        });
    }

    @SubscribeEvent
    public static void registerKeyBindings(RegisterKeyMappingsEvent event) {
        event.register(EBKeyBinding.NEXT_SPELL);
        event.register(EBKeyBinding.PREVIOUS_SPELL);
        for (int i = 0; i < EBKeyBinding.SPELL_QUICK_ACCESS.length; i++) {
            event.register(EBKeyBinding.SPELL_QUICK_ACCESS[i]);
        }
    }

    /// Finds which hand holds the casting item whose spell HUD should be displayed, or null if neither does.
    private static @Nullable InteractionHand getSpellHudHand(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof ICastItem castItem && castItem.showSpellHUD(player, stack)) return hand;
        }
        return null;
    }
}
