package com.binaris.wizardry.client.gui.screens.handbook;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/// Text and drawing helpers for the wizard's handbook, standing in for the 1.12 `FontRenderer` and `DrawingUtils`
/// methods it was written around.
final class HandbookText {
    private HandbookText() {
    }

    /// Splits text into lines no wider than the given width, carrying any formatting codes over to the next line (like
    /// 1.12's `FontRenderer#listFormattedStringToWidth`). Always returns at least one line.
    static List<String> wrap(Font font, String text, int width) {
        List<String> lines = new ArrayList<>();
        String carried = "";

        for (FormattedText line : font.getSplitter().splitLines(text, width, Style.EMPTY)) {
            String withFormat = carried + line.getString();
            lines.add(withFormat);
            carried = getFormatting(withFormat);
        }

        if (lines.isEmpty()) lines.add("");
        return lines;
    }

    /// Returns the formatting codes still in effect at the end of the given text
    static String getFormatting(String text) {
        StringBuilder formatting = new StringBuilder();
        int i = -1;

        while ((i = text.indexOf(ChatFormatting.PREFIX_CODE, i + 1)) != -1 && i < text.length() - 1) {
            ChatFormatting format = ChatFormatting.getByCode(text.charAt(i + 1));
            if (format == null) continue;

            if (format == ChatFormatting.RESET) formatting.setLength(0);
            else if (format.isColor()) formatting.setLength(0);

            if (format != ChatFormatting.RESET) formatting.append(format);
        }

        return formatting.toString();
    }

    /// Mixes two colours, `proportion` being how much of the first one to use
    static int mix(int colour1, int colour2, float proportion) {
        int r = (int) (((colour1 >> 16) & 0xFF) * proportion + ((colour2 >> 16) & 0xFF) * (1 - proportion));
        int g = (int) (((colour1 >> 8) & 0xFF) * proportion + ((colour2 >> 8) & 0xFF) * (1 - proportion));
        int b = (int) ((colour1 & 0xFF) * proportion + (colour2 & 0xFF) * (1 - proportion));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /// Draws part of a texture, optionally mirrored, by giving the blit a negative texture width or height
    static void blitFlipped(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width,
                            int height, int textureWidth, int textureHeight, boolean flipX, boolean flipY) {
        graphics.blit(texture, x, y, width, height, flipX ? u + width : u, flipY ? v + height : v,
                flipX ? -width : width, flipY ? -height : height, textureWidth, textureHeight);
    }

    static void enableBlend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
