package com.binaris.wizardry.client.gui.screens.handbook;

import com.binaris.wizardry.core.EBLogger;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/// A crafting grid in the wizard's handbook (port of 1.12's `CraftingRecipe`). It can list several recipes, which it
/// cycles through every two seconds, and items in the grid show their tooltip when hovered.
class HandbookRecipe {
    static final int BORDER = 7;
    /// Where the grid is on the handbook texture
    static final int TEXTURE_U = 40, TEXTURE_V = 190;
    static final int WIDTH = 121, HEIGHT = 66;
    private static final int CYCLE_TIME = 2000;

    private final List<ResourceLocation> locations;
    private final List<Recipe<?>> loaded = new ArrayList<>();
    /// Single page, then x and y relative to the top left of the GUI
    private final List<int[]> instances = new ArrayList<>();

    private HandbookRecipe(List<ResourceLocation> locations) {
        this.locations = locations;
    }

    void addInstance(int page, int x, int y) {
        instances.add(new int[]{page, x, y});
    }

    void clearInstances() {
        instances.clear();
    }

    /// Looks the recipes up when the book is opened, since they come from the server
    void load() {
        loaded.clear();
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        for (ResourceLocation location : locations) {
            level.getRecipeManager().byKey(location).ifPresentOrElse(loaded::add, () ->
                    EBLogger.warn("The recipe {} used in the wizard's handbook does not exist, it will display a blank grid instead", location));
        }
    }

    @Nullable
    private Recipe<?> currentRecipe() {
        if (loaded.isEmpty()) return null;
        return loaded.get(cycleIndex() % loaded.size());
    }

    private static int cycleIndex() {
        return (int) ((Util.getMillis() / CYCLE_TIME) % Integer.MAX_VALUE);
    }

    void draw(GuiGraphics graphics, Font font, int doublePage, int left, int top) {
        Recipe<?> recipe = currentRecipe();

        for (int[] instance : instances) {
            if (HandbookData.singleToDoublePage(instance[0]) != doublePage) continue;

            int x = left + instance[1];
            int y = top + instance[2];
            graphics.blit(HandbookData.TEXTURE, x, y, TEXTURE_U, TEXTURE_V, WIDTH, HEIGHT,
                    HandbookData.TEXTURE_WIDTH, HandbookData.TEXTURE_HEIGHT);

            if (recipe == null) continue;

            forEachSlot(recipe, x, y, (stack, slotX, slotY) -> {
                graphics.renderItem(stack, slotX, slotY);
                graphics.renderItemDecorations(font, stack, slotX, slotY);
            });
        }
    }

    /// Done after everything else so the tooltips go on top
    void drawTooltips(GuiGraphics graphics, Font font, int doublePage, int left, int top, int mouseX, int mouseY) {
        Recipe<?> recipe = currentRecipe();
        if (recipe == null) return;

        for (int[] instance : instances) {
            if (HandbookData.singleToDoublePage(instance[0]) != doublePage) continue;

            forEachSlot(recipe, left + instance[1], top + instance[2], (stack, slotX, slotY) -> {
                if (mouseX >= slotX - 1 && mouseX < slotX + 17 && mouseY >= slotY - 1 && mouseY < slotY + 17) {
                    graphics.renderTooltip(font, stack, mouseX, mouseY);
                }
            });
        }
    }

    private static void forEachSlot(Recipe<?> recipe, int x, int y, SlotConsumer consumer) {
        int index = cycleIndex();
        int gridWidth = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        List<Ingredient> ingredients = recipe.getIngredients();

        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack[] stacks = ingredients.get(i).getItems();
            if (stacks.length == 0) continue;
            ItemStack stack = stacks[index % stacks.length];
            if (!stack.isEmpty()) consumer.accept(stack, x + BORDER + 18 * (i % gridWidth), y + BORDER + 18 * (i / gridWidth));
        }

        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        ItemStack result = recipe.getResultItem(level.registryAccess());
        if (!result.isEmpty()) consumer.accept(result, x + BORDER + 86, y + BORDER + 18);
    }

    @FunctionalInterface
    private interface SlotConsumer {
        void accept(ItemStack stack, int x, int y);
    }

    static HandbookRecipe fromJson(JsonObject json) {
        List<ResourceLocation> locations = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "locations")) {
            locations.add(new ResourceLocation(GsonHelper.convertToString(element, "location")));
        }
        return new HandbookRecipe(locations);
    }

    static void populate(Map<String, HandbookRecipe> map, JsonObject json) {
        for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(json, "recipes").entrySet()) {
            map.put(entry.getKey(), fromJson(GsonHelper.convertToJsonObject(entry.getValue(), entry.getKey())));
        }
    }
}
