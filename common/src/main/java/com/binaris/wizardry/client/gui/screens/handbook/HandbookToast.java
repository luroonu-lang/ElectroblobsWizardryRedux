package com.binaris.wizardry.client.gui.screens.handbook;

import com.binaris.wizardry.setup.registries.EBItems;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/// Pops up when a new section of the wizard's handbook is unlocked: first "New handbook section unlocked!", then the
/// section's title (port of 1.12's `HandbookToast`)
public class HandbookToast implements Toast {
    private static final long FIRST_PART_TIME = 1500L;
    private static final long DISPLAY_TIME = 5000L;
    private static final int TITLE_COLOUR = 0x500050;
    private static final int SECTION_COLOUR = 0x000000;

    private final String sectionTitle;

    public HandbookToast(String sectionTitle) {
        this.sectionTitle = sectionTitle;
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toastComponent, long timeSinceLastVisible) {
        graphics.blit(TEXTURE, 0, 0, 0, 32, this.width(), this.height());

        Font font = toastComponent.getMinecraft().font;
        boolean firstPart = timeSinceLastVisible < FIRST_PART_TIME;

        // Each part fades out as the other fades in
        float fade = firstPart ? (FIRST_PART_TIME - timeSinceLastVisible) / 300.0F : (timeSinceLastVisible - FIRST_PART_TIME) / 300.0F;
        int alpha = Mth.floor(Mth.clamp(fade, 0.0F, 1.0F) * 252.0F) << 24 | 0x04000000;

        Component text = firstPart ? Component.translatable("gui.ebwizardry.handbook.toast") : Component.literal(sectionTitle);
        int colour = (firstPart ? TITLE_COLOUR : SECTION_COLOUR) | alpha;

        List<FormattedCharSequence> lines = font.split(text, 125);
        int y = 16 - lines.size() * font.lineHeight / 2;

        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, 30, y, colour, false);
            y += font.lineHeight;
        }

        graphics.renderFakeItem(new ItemStack(EBItems.WIZARD_HANDBOOK.get()), 8, 8);

        return timeSinceLastVisible >= DISPLAY_TIME ? Visibility.HIDE : Visibility.SHOW;
    }
}
