package com.binaris.wizardry.client.gui.screens.handbook;

import com.binaris.wizardry.setup.registries.EBSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/// The page turning buttons along the bottom of the wizard's handbook (port of 1.12's `GuiButtonTurnPage`)
class TurnPageButton extends Button {
    static final int WIDTH = 20;
    static final int HEIGHT = 12;

    enum Type {
        NEXT_PAGE(196, "gui.ebwizardry.handbook.next_page"),
        PREVIOUS_PAGE(208, "gui.ebwizardry.handbook.previous_page"),
        NEXT_SECTION(220, "gui.ebwizardry.handbook.next_section"),
        PREVIOUS_SECTION(232, "gui.ebwizardry.handbook.previous_section"),
        CONTENTS(244, "gui.ebwizardry.handbook.contents");

        /// Where the button is on the handbook texture (the hovered version is to its right)
        private final int v;
        private final String name;

        Type(int v, String name) {
            this.v = v;
            this.name = name;
        }
    }

    private final Type type;

    TurnPageButton(int x, int y, Type type, OnPress onPress) {
        super(x, y, WIDTH, HEIGHT, Component.translatable(type.name), onPress, DEFAULT_NARRATION);
        this.type = type;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(HandbookData.TEXTURE, getX(), getY(), this.isHovered ? WIDTH : 0, type.v, WIDTH, HEIGHT,
                HandbookData.TEXTURE_WIDTH, HandbookData.TEXTURE_HEIGHT);
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        soundManager.play(SimpleSoundInstance.forUI(EBSounds.MISC_PAGE_TURN.get(), 1.0F));
    }

    /// The bookmark ribbon, which is drawn by the screen itself. Left-click goes to the bookmarked page and right-click
    /// moves the bookmark to the current page.
    static class Bookmark extends Button {
        static final int WIDTH = 11, HEIGHT = 19;

        Bookmark(int x, int y, OnPress onPress) {
            super(x, y, WIDTH, HEIGHT, Component.translatable("gui.ebwizardry.handbook.bookmark"), onPress, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        public void playDownSound(SoundManager soundManager) {
            soundManager.play(SimpleSoundInstance.forUI(EBSounds.MISC_PAGE_TURN.get(), 1.0F));
        }
    }
}
