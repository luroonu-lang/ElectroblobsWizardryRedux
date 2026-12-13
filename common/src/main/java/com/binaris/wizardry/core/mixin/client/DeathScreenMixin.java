package com.binaris.wizardry.core.mixin.client;

import com.binaris.wizardry.content.item.artifact.ResurrectionAmulet;
import com.binaris.wizardry.core.networking.c2s.ControlInputPacketC2S;
import com.binaris.wizardry.core.platform.Services;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Amulet of the immortal: adds a "Resurrect" button to the death screen when the server kept a wand with the
/// resurrection spell back from the death drops. See [ResurrectionAmulet].
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin extends Screen {
    /// Ticks to wait after pressing the button before it can be pressed again, in case the server refused the cast.
    @Unique
    private static final int EBWIZARDRY$RETRY_TICKS = 40;

    @Unique
    @Nullable
    private Button EBWIZARDRY$resurrectButton;
    @Unique
    private int EBWIZARDRY$ticksSinceDeath;
    @Unique
    private int EBWIZARDRY$pressedAt = -EBWIZARDRY$RETRY_TICKS;

    protected DeathScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void EBWIZARDRY$init(CallbackInfo ci) {
        // init clears the widgets (it runs again when the window is resized), so the old button is gone
        EBWIZARDRY$resurrectButton = null;
        EBWIZARDRY$updateResurrectButton();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void EBWIZARDRY$tick(CallbackInfo ci) {
        EBWIZARDRY$ticksSinceDeath++;
        EBWIZARDRY$updateResurrectButton();
    }

    @Unique
    private void EBWIZARDRY$updateResurrectButton() {
        if (minecraft == null || minecraft.player == null) return;

        if (EBWIZARDRY$resurrectButton == null) {
            // The marked wand comes with the inventory sync, which may arrive after the death screen opened
            if (ResurrectionAmulet.findKeptWandSlot(minecraft.player.getInventory()) < 0) return;

            EBWIZARDRY$resurrectButton = addRenderableWidget(Button.builder(Component.empty(), button -> EBWIZARDRY$resurrect())
                    .bounds(width / 2 - 100, height / 4 + 120, 200, 20).build());
        }

        int waitSeconds = ResurrectionAmulet.getRemainingWaitSeconds(EBWIZARDRY$ticksSinceDeath);
        EBWIZARDRY$resurrectButton.active = waitSeconds == 0 && EBWIZARDRY$ticksSinceDeath - EBWIZARDRY$pressedAt >= EBWIZARDRY$RETRY_TICKS;
        EBWIZARDRY$resurrectButton.setMessage(waitSeconds == 0
                ? Component.translatable("spell.ebwizardry.resurrection.button_ready")
                : Component.translatable("spell.ebwizardry.resurrection.button_wait", waitSeconds));
    }

    @Unique
    private void EBWIZARDRY$resurrect() {
        EBWIZARDRY$pressedAt = EBWIZARDRY$ticksSinceDeath;
        if (EBWIZARDRY$resurrectButton != null) EBWIZARDRY$resurrectButton.active = false;
        Services.NETWORK_HELPER.sendToServer(new ControlInputPacketC2S(ControlInputPacketC2S.ControlType.RESURRECT_BUTTON));
    }
}
