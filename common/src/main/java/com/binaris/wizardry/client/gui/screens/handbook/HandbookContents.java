package com.binaris.wizardry.client.gui.screens.handbook;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.List;

/// A table of contents in the wizard's handbook (port of 1.12's `Contents`). Each section can have one, listing any
/// sections that name it in `include_in_contents`, as links followed by their page numbers.
class HandbookContents {
    final String id;
    final HandbookSection section;
    private boolean hyperlinks = true;
    private boolean pageNumbers = true;
    private String separator = ".";

    private int startPage;
    private int startLine;
    /// Link buttons, one list per page of this contents
    private final List<List<HyperlinkButton>> buttons = new ArrayList<>();
    private final List<HandbookSection> entries = new ArrayList<>();
    private List<HandbookSection> visibleEntries = new ArrayList<>();

    private HandbookContents(String id, HandbookSection section) {
        this.id = id;
        this.section = section;
    }

    List<HyperlinkButton> getButtons() {
        List<HyperlinkButton> all = new ArrayList<>();
        buttons.forEach(all::addAll);
        return all;
    }

    void addEntry(HandbookSection entry) {
        entries.add(entry);
    }

    /// Forgets the previous layout, for when the parent section is locked and won't be laid out
    void reset() {
        buttons.clear();
        visibleEntries = new ArrayList<>();
    }

    /// Draws the page numbers of the entries on the given double page spread, and shows only the links on it
    void draw(GuiGraphics graphics, Font font, int doublePage, int left, int top) {
        for (int i = 0; i < buttons.size(); i++) {
            boolean visible = HandbookData.singleToDoublePage(startPage + i) == doublePage;
            buttons.get(i).forEach(button -> button.visible = visible);
        }

        if (!pageNumbers) return; // Then only the links are drawn

        final int maxLines = HandbookData.PAGE_HEIGHT / font.lineHeight;
        int colour = HandbookData.colour("text");

        for (int i = 0; i < visibleEntries.size(); i++) {
            int line = startLine + i;
            int page = startPage + line / maxLines;
            if (HandbookData.singleToDoublePage(page) != doublePage) continue;

            HandbookSection entry = visibleEntries.get(i);
            int x = left + HandbookData.pageX(page);
            int y = top + HandbookData.TEXT_INSET_Y + (line % maxLines) * font.lineHeight;

            int nameWidth = font.width(entry.title);
            StringBuilder dotsAndNumber = new StringBuilder(" " + entry.startPage);
            // Bounded: a separator that adds no width (only a formatting code, for example) would never fill the line
            // and freeze the game
            for (int n = 0; n < HandbookData.PAGE_WIDTH && !separator.isEmpty()
                    && font.width(dotsAndNumber.toString()) < HandbookData.PAGE_WIDTH - nameWidth - 2; n++) {
                dotsAndNumber.insert(0, separator);
            }

            String text = dotsAndNumber.toString();
            graphics.drawString(font, text, x + HandbookData.PAGE_WIDTH - font.width(text), y, colour, false);
            if (!hyperlinks) graphics.drawString(font, entry.title, x, y, colour, false);
        }
    }

    /// Lays out this contents from the given line of the given single page. Does not draw anything.
    ///
    /// @return the number of lines it takes up
    int format(Font font, int startPage, int startLine, int left, int top) {
        buttons.clear();
        visibleEntries = new ArrayList<>(entries);
        visibleEntries.removeIf(entry -> !entry.isUnlocked());

        this.startPage = startPage;
        this.startLine = startLine;

        if (hyperlinks) {
            final int maxLines = HandbookData.PAGE_HEIGHT / font.lineHeight;
            int page = startPage;
            int line = startLine;
            List<HyperlinkButton> list = new ArrayList<>();

            for (HandbookSection entry : visibleEntries) {
                int x = left + HandbookData.pageX(page);
                int y = top + HandbookData.TEXT_INSET_Y + line * font.lineHeight;

                list.add(new HyperlinkButton.Internal(x, y, font, entry.title, entry, 0, maxLines - line - 1,
                        HandbookData.isRightPage(page), false));

                if (++line == maxLines) {
                    line = 0;
                    page++;
                    buttons.add(list);
                    list = new ArrayList<>();
                }
            }

            buttons.add(list);
        }

        return visibleEntries.size();
    }

    static HandbookContents fromJson(HandbookSection parent, JsonObject json) {
        HandbookContents contents = new HandbookContents(GsonHelper.getAsString(json, "id"), parent);
        contents.hyperlinks = GsonHelper.getAsBoolean(json, "hyperlinks", true);
        contents.pageNumbers = GsonHelper.getAsBoolean(json, "page_numbers", true);
        contents.separator = GsonHelper.getAsString(json, "separator", ".");
        return contents;
    }
}
