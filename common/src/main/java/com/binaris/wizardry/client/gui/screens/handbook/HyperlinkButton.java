package com.binaris.wizardry.client.gui.screens.handbook;

import com.binaris.wizardry.setup.registries.EBSounds;
import com.google.gson.JsonSyntaxException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/// A link in the wizard's handbook text (port of 1.12's `GuiButtonHyperlink`). The link is drawn over the matching
/// words of the paragraph and can wrap over several lines, carrying on onto the right-hand page if it runs off the
/// bottom of the left one.
abstract class HyperlinkButton extends AbstractButton {
    static final String URL_REGEX = "^((https?|ftp)://|(www|ftp)\\.)?[a-z0-9-]+(\\.[a-z0-9-]+)+([/?].*)?$";
    /// How long links to new sections take to pulse, in milliseconds
    private static final float PULSATION_PERIOD = 1500;

    /// How far along its first line the link starts
    final int indent;
    final List<String> lines;
    /// How many more lines fit on the page below the first line of the link
    final int linesLeft;
    protected boolean linkHovered;

    HyperlinkButton(int x, int y, Font font, String text, int indent, int linesLeft, boolean rightPage, boolean spaceless) {
        super(x, y, font.width(text), font.lineHeight, Component.literal(text));

        // If not even the first word (or character, in languages without spaces) fits on the current line, the link
        // starts on the next one
        String firstWord = spaceless ? text.substring(0, Math.min(1, text.length())) : text.split("\\s")[0];
        if (font.width(firstWord) > HandbookData.PAGE_WIDTH - indent) {
            indent = 0;
            setY(getY() + font.lineHeight);
            linesLeft--;
        }

        this.indent = indent;
        this.linesLeft = linesLeft;

        // The first line is whatever fits after the text before the link...
        String line1 = HandbookText.wrap(font, text, HandbookData.PAGE_WIDTH - indent).get(0);
        String remainder = text.substring(Math.min(line1.length(), text.length())).trim();

        // ... and the rest wraps to the full page width
        lines = new ArrayList<>();
        lines.add(line1);
        if (!remainder.isEmpty()) lines.addAll(HandbookText.wrap(font, remainder, HandbookData.PAGE_WIDTH));

        // Lines that would overflow onto the next double page are dropped
        if (rightPage) {
            while (lines.size() > Math.max(this.linesLeft + 1, 0)) lines.remove(lines.size() - 1);
        }
    }

    /// Whether the mouse is over the text of the link, on any of its lines
    private boolean isOverText(double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;

        for (int i = 0; i < lines.size(); i++) {
            int lineX = lineX(i);
            int lineY = lineY(i, font);
            if (mouseX >= lineX && mouseY >= lineY && mouseX < lineX + font.width(lines.get(i)) && mouseY < lineY + font.lineHeight) {
                return true;
            }
        }
        return false;
    }

    private int lineX(int line) {
        int x = getX();
        if (line == 0) x += indent;
        // Lines past the bottom of the left-hand page carry on at the top of the right-hand one
        if (line > linesLeft) x += HandbookData.GUI_WIDTH - 2 * HandbookData.TEXT_INSET_X - HandbookData.PAGE_WIDTH;
        return x;
    }

    private int lineY(int line, Font font) {
        int y = getY() + font.lineHeight * line;
        if (line > linesLeft) y -= HandbookData.PAGE_HEIGHT - (HandbookData.PAGE_HEIGHT % font.lineHeight);
        return y;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.active && this.visible && isOverText(mouseX, mouseY);
    }

    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        linkHovered = isOverText(mouseX, mouseY);
        int colour = getColour();

        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), lineX(i), lineY(i, font), colour, false);
        }
    }

    protected int getColour() {
        return linkHovered ? HandbookData.colour("highlight") : HandbookData.colour("hyperlink");
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }

    /// Makes a link from the arguments between the two @ signs: a section id or URL, optionally followed by the text to
    /// show (which defaults to the target itself)
    static HyperlinkButton create(int x, int y, Font font, String[] arguments, int indent, int linesLeft,
                                  boolean rightPage, boolean spaceless) {
        if (arguments.length == 0 || arguments.length > 2) throw new IllegalArgumentException("Incorrect array length!");
        String text = arguments[arguments.length - 1];

        if (arguments[0].matches(URL_REGEX)) {
            return new External(x, y, font, text, arguments[0], indent, linesLeft, rightPage, spaceless);
        }

        HandbookSection target = HandbookData.sections.get(arguments[0]);
        if (target == null) throw new JsonSyntaxException("Hyperlink points to nonexistent section id " + arguments[0]);
        return new Internal(x, y, font, text, target, indent, linesLeft, rightPage, spaceless);
    }

    /// A link to another section of the handbook
    static class Internal extends HyperlinkButton {
        final HandbookSection target;

        Internal(int x, int y, Font font, String text, HandbookSection target, int indent, int linesLeft,
                 boolean rightPage, boolean spaceless) {
            super(x, y, font, text, indent, linesLeft, rightPage, spaceless);
            this.target = target;
        }

        @Override
        protected boolean clicked(double mouseX, double mouseY) {
            return target.isUnlocked() && super.clicked(mouseX, mouseY);
        }

        @Override
        public void onPress() {
            if (Minecraft.getInstance().screen instanceof WizardHandbookScreen screen) screen.goToSection(target);
        }

        @Override
        public void playDownSound(SoundManager soundManager) {
            soundManager.play(SimpleSoundInstance.forUI(EBSounds.MISC_PAGE_TURN.get(), 1.0F));
        }

        @Override
        protected int getColour() {
            if (!target.isUnlocked()) return HandbookData.colour("text");

            Player player = Minecraft.getInstance().player;
            if (!linkHovered && target.isNew() && (player == null || !player.isCreative())) {
                float f = (Mth.sin((Util.getMillis() % PULSATION_PERIOD) / PULSATION_PERIOD * 2 * (float) Math.PI) + 1) / 2f;
                return HandbookText.mix(HandbookData.colour("new_section"), HandbookData.colour("hyperlink"), f);
            }

            return super.getColour();
        }
    }

    /// A link to a web page, which opens through the usual confirmation screen
    static class External extends HyperlinkButton {
        private final Style link;

        External(int x, int y, Font font, String text, String url, int indent, int linesLeft, boolean rightPage,
                 boolean spaceless) {
            super(x, y, font, text, indent, linesLeft, rightPage, spaceless);
            this.link = Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url));
        }

        @Override
        public void onPress() {
            if (Minecraft.getInstance().screen instanceof WizardHandbookScreen screen) screen.handleComponentClicked(link);
        }
    }
}
