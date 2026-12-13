package com.binaris.wizardry.client.gui.screens.handbook;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/// An image in the wizard's handbook, with an optional caption and border (port of 1.12's `Image`). The same image can
/// appear on several pages.
class HandbookImage {
    private static final int CAPTION_OFFSET = 4;
    /// Where the border is on the handbook texture
    private static final int BORDER_U = 180;
    private static final int BORDER = 1;

    private final ResourceLocation location;
    private final int width, height;
    private int textureWidth, textureHeight;
    private int u, v;
    private String caption = "";
    private boolean border = true;
    /// Single page, then x and y relative to the top left of the GUI
    private final List<int[]> instances = new ArrayList<>();

    private HandbookImage(ResourceLocation location, int width, int height) {
        this.location = location;
        this.width = width;
        this.height = height;
    }

    int getWidth() {
        return width;
    }

    /// The total height, caption included
    int getHeight(Font font) {
        return caption.isEmpty() ? height : height + CAPTION_OFFSET + font.lineHeight;
    }

    void addInstance(int page, int x, int y) {
        instances.add(new int[]{page, x, y});
    }

    void clearInstances() {
        instances.clear();
    }

    void draw(GuiGraphics graphics, Font font, int doublePage, int left, int top) {
        for (int[] instance : instances) {
            if (HandbookData.singleToDoublePage(instance[0]) != doublePage) continue;

            int x = left + instance[1];
            int y = top + instance[2];

            graphics.blit(location, x, y, u, v, width, height, textureWidth, textureHeight);
            if (!caption.isEmpty()) {
                graphics.drawString(font, "§o" + caption, x + width / 2 - font.width(caption) / 2,
                        y + height + CAPTION_OFFSET, HandbookData.colour("caption"), false);
            }

            if (border) {
                // The border is a quarter of a frame, mirrored into each corner
                int halfWidth = width / 2, halfHeight = height / 2;
                int restWidth = Mth.ceil(width / 2f), restHeight = Mth.ceil(height / 2f);
                int borderV = HandbookData.GUI_HEIGHT;
                int texWidth = HandbookData.TEXTURE_WIDTH, texHeight = HandbookData.TEXTURE_HEIGHT;

                HandbookText.blitFlipped(graphics, HandbookData.TEXTURE, x - BORDER, y - BORDER, BORDER_U, borderV,
                        halfWidth + BORDER, halfHeight + BORDER, texWidth, texHeight, false, false);
                HandbookText.blitFlipped(graphics, HandbookData.TEXTURE, x + halfWidth, y - BORDER, BORDER_U, borderV,
                        restWidth + BORDER, halfHeight + BORDER, texWidth, texHeight, true, false);
                HandbookText.blitFlipped(graphics, HandbookData.TEXTURE, x - BORDER, y + halfHeight, BORDER_U, borderV,
                        halfWidth + BORDER, restHeight + BORDER, texWidth, texHeight, false, true);
                HandbookText.blitFlipped(graphics, HandbookData.TEXTURE, x + halfWidth, y + halfHeight, BORDER_U, borderV,
                        restWidth + BORDER, restHeight + BORDER, texWidth, texHeight, true, true);
            }
        }
    }

    static HandbookImage fromJson(JsonObject json) {
        HandbookImage image = new HandbookImage(new ResourceLocation(GsonHelper.getAsString(json, "location")),
                GsonHelper.getAsInt(json, "width"), GsonHelper.getAsInt(json, "height"));

        image.u = GsonHelper.getAsInt(json, "u", 0);
        image.v = GsonHelper.getAsInt(json, "v", 0);
        image.textureWidth = GsonHelper.getAsInt(json, "texture_width", image.width);
        image.textureHeight = GsonHelper.getAsInt(json, "texture_height", image.height);
        image.caption = GsonHelper.getAsString(json, "caption", "");
        image.border = GsonHelper.getAsBoolean(json, "border", true);

        return image;
    }

    static void populate(Map<String, HandbookImage> map, JsonObject json) {
        for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(json, "images").entrySet()) {
            map.put(entry.getKey(), fromJson(GsonHelper.convertToJsonObject(entry.getValue(), entry.getKey())));
        }
    }
}
