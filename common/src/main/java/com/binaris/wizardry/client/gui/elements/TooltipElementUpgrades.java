package com.binaris.wizardry.client.gui.elements;

import com.binaris.wizardry.api.content.util.CastItemDataHelper;
import com.binaris.wizardry.setup.registries.WandUpgrades;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import static com.binaris.wizardry.client.gui.screens.ArcaneWorkbenchScreen.TOOLTIP_BORDER;
import static com.binaris.wizardry.client.gui.screens.ArcaneWorkbenchScreen.TOOLTIP_WIDTH;

class TooltipElementUpgrades extends TooltipElement {
    private static final int ITEM_SIZE = 16;
    private static final int ITEM_SPACING = 2;

    public TooltipElementUpgrades(int spaceAfter) {
        super(spaceAfter);
    }

    @Override
    protected boolean isVisible(ItemStack stack) {
        return true;
    }

    @Override
    protected int getHeight(ItemStack stack) {
        int rows = 1 + (CastItemDataHelper.getTotalUpgrades(stack) * (ITEM_SIZE + ITEM_SPACING) - ITEM_SPACING) / (TOOLTIP_WIDTH - TOOLTIP_BORDER * 2);
        return rows * (ITEM_SIZE + ITEM_SPACING) - ITEM_SPACING;
    }

    @Override
    protected void drawBackground(GuiGraphics guiGraphics, int x, int y, ItemStack stack, float partialTicks, int mouseX, int mouseY) {
        int x1 = 0;

        for (Item item : WandUpgrades.getSpecialUpgrades()) {
            int upgradeLevel = CastItemDataHelper.getUpgradeLevel(stack, item);

            if (upgradeLevel > 0) {
                ItemStack upgrade = new ItemStack(item, upgradeLevel);
                guiGraphics.renderFakeItem(upgrade, x + x1, y);
                guiGraphics.renderItemDecorations(Minecraft.getInstance().font, upgrade, x + x1, y);

                x1 += ITEM_SIZE + ITEM_SPACING;

                if (x1 + ITEM_SIZE > TOOLTIP_WIDTH - TOOLTIP_BORDER * 2) {
                    x1 = 0;
                    y += ITEM_SIZE + ITEM_SPACING;
                }
            }
        }
    }

    @Override
    protected void drawForeground(GuiGraphics guiGraphics, int x, int y, ItemStack stack, int mouseX, int mouseY) {
        // TODO show the name of the upgrade under the mouse
    }
}
