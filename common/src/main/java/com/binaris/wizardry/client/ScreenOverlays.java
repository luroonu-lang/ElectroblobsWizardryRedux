package com.binaris.wizardry.client;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.content.event.EBClientTickEvent;
import com.binaris.wizardry.core.config.EBClientConfig;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/// Full-screen overlays from the original mod, drawn under the hotbar like the pumpkin overlay:
///
/// - The blink effect: a short white flash and field of view pulse when the player teleports or their perception
///   changes (blink, phase step, banish, possession, sixth sense, transience, slow time).
/// - The frost overlay while the player is frosted.
/// - The sixth sense tint while the player has sixth sense.
public final class ScreenOverlays {
    private static final ResourceLocation BLINK_OVERLAY = WizardryMainMod.location("textures/gui/blink_overlay.png");
    private static final ResourceLocation FROST_OVERLAY = WizardryMainMod.location("textures/gui/frost_overlay.png");
    private static final ResourceLocation SIXTH_SENSE_OVERLAY = WizardryMainMod.location("textures/gui/sixth_sense_overlay.png");

    /// How long the blink effect lasts, in ticks.
    private static final int BLINK_DURATION = 8;
    private static int blinkTimer;

    private ScreenOverlays() {
    }

    /// Starts the blink effect, if the given entity is the first-person player.
    public static void playBlinkEffect(Entity entity) {
        if (entity == Minecraft.getInstance().player && EBClientConfig.BLINK_EFFECT.get()) blinkTimer = BLINK_DURATION;
    }

    /// Whether the given effect starts the blink effect when it is applied to the player.
    public static boolean blinksOnApply(MobEffect effect) {
        return effect == EBMobEffects.SIXTH_SENSE.get() || effect == EBMobEffects.TRANSIENCE.get()
                || effect == EBMobEffects.SLOW_TIME.get();
    }

    public static void onClientTick(EBClientTickEvent event) {
        if (!EBClientConfig.BLINK_EFFECT.get()) blinkTimer = 0;
        else if (blinkTimer > 0) blinkTimer--;
    }

    /// Widens the field of view at the start of the blink effect.
    public static float modifyFov(float fovModifier) {
        if (blinkTimer <= 0) return fovModifier;
        float f = (float) Math.max(blinkTimer - 2, 0) / BLINK_DURATION;
        return fovModifier + f * f * 0.7f;
    }

    public static void render(GuiGraphics graphics, int width, int height) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;

        if (player.hasEffect(EBMobEffects.FROST.get())) drawOverlay(graphics, FROST_OVERLAY, width, height, 1, false);
        if (player.hasEffect(EBMobEffects.SIXTH_SENSE.get())) drawOverlay(graphics, SIXTH_SENSE_OVERLAY, width, height, 1, false);
        if (blinkTimer > 0) drawOverlay(graphics, BLINK_OVERLAY, width, height, (float) blinkTimer / BLINK_DURATION, true);
    }

    private static void drawOverlay(GuiGraphics graphics, ResourceLocation texture, int width, int height, float alpha, boolean additive) {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        } else {
            RenderSystem.defaultBlendFunc();
        }

        graphics.setColor(1, 1, 1, alpha);
        graphics.blit(texture, 0, 0, -90, 0, 0, width, height, width, height);
        graphics.setColor(1, 1, 1, 1);

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }
}
