package com.binaris.wizardry.client.gui.screens.handbook;

import com.binaris.wizardry.core.EBLogger;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/// A section of the wizard's handbook (port of 1.12's `Section`). Sections are laid out each time the book is opened,
/// since where each one starts depends on which of the sections before it are unlocked.
///
/// A section's text is a list of paragraphs. A paragraph can instead be `#image <id>` or `#recipe <id>`, text can
/// contain format tags such as `#mana_per_crystal`, and `@section_id display text@` makes a link to another section
/// (or to a web page if the target is a URL).
class HandbookSection {
    final String id;
    String title = "";
    @Nullable
    private String[] rawText;
    @Nullable
    private HandbookContents contents;
    @Nullable
    private ResourceLocation[] triggers;
    private final Map<String, HandbookSection> subsections = new LinkedHashMap<>();
    private boolean centreX, centreY;

    /// The single page index of the first page of this section
    int startPage;
    /// Hyperlink buttons, one list per page of this section
    private final List<List<HyperlinkButton>> buttons = new ArrayList<>();
    /// Pages of lines of text
    private final List<List<String>> pages = new ArrayList<>();

    private HandbookSection(String id) {
        this.id = id;
    }

    List<HyperlinkButton> getButtons() {
        List<HyperlinkButton> all = new ArrayList<>();
        buttons.forEach(all::addAll);
        return all;
    }

    /// Whether the given single page is in this section (always false if the section is locked)
    boolean containsPage(int page) {
        return isUnlocked() && startPage <= page && startPage + pages.size() > page;
    }

    boolean hasTriggers() {
        return triggers != null;
    }

    boolean isTriggeredBy(Set<ResourceLocation> completedAdvancements) {
        if (triggers == null) return false;
        for (ResourceLocation trigger : triggers) {
            if (completedAdvancements.contains(trigger)) return true;
        }
        return false;
    }

    /// Whether the player can read this section: always in creative or with progression off, and otherwise once one of
    /// its triggers (or one of its subsections) is unlocked
    boolean isUnlocked() {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.isCreative()) return true;
        if (!HandbookData.isProgressionEnabled()) return true;
        if (triggers == null) return true;

        for (HandbookSection subsection : subsections.values()) {
            if (subsection.isUnlocked()) return true;
        }

        for (ResourceLocation trigger : triggers) {
            if (HandbookData.isCompleted(trigger)) return true;
        }
        return false;
    }

    /// Whether this section (or one of its subsections) was unlocked and hasn't been read yet
    boolean isNew() {
        if (!HandbookData.isProgressionEnabled()) return false;
        return HandbookData.isNew(id) || subsections.values().stream().anyMatch(HandbookSection::isNew);
    }

    /// Draws whichever pages of this section are on the given double page spread, and shows only the links on it
    void draw(GuiGraphics graphics, Font font, int doublePage, int left, int top) {
        for (int i = 0; i < buttons.size(); i++) {
            boolean visible = HandbookData.singleToDoublePage(startPage + i) == doublePage;
            buttons.get(i).forEach(button -> button.visible = visible);
        }

        int leftIndex = HandbookData.doubleToSinglePage(doublePage, false);

        for (int page : new int[]{leftIndex - startPage, leftIndex - startPage + 1}) {
            if (page < 0 || page >= pages.size()) continue;

            List<String> lines = pages.get(page);
            int x = left + HandbookData.pageX(startPage + page);
            int y = top + HandbookData.TEXT_INSET_Y;
            if (centreY) y += HandbookData.PAGE_HEIGHT / 2 - lines.size() / 2 * font.lineHeight;

            for (String line : lines) {
                if (line.startsWith(HandbookData.FORMAT_MARKER + HandbookData.RULER_TAG)) {
                    graphics.blit(HandbookData.TEXTURE, x - 1, y - 1, 0, HandbookData.GUI_HEIGHT,
                            HandbookData.PAGE_WIDTH + 2, 9, HandbookData.TEXTURE_WIDTH, HandbookData.TEXTURE_HEIGHT);
                } else {
                    int lineX = centreX ? x + HandbookData.PAGE_WIDTH / 2 - font.width(line) / 2 : x;
                    graphics.drawString(font, line, lineX, y, HandbookData.colour("text"), false);
                }
                y += font.lineHeight;
            }

            // A page has been drawn, so the player has seen this section
            HandbookData.markSeen(id);
        }
    }

    /// Lays out this section (and its contents, images, recipes and links, but not its subsections) starting at the
    /// given single page. Does not draw anything.
    ///
    /// @return the single page index of the first blank page after this section
    int format(Font font, int startPage, int left, int top) {
        buttons.clear();
        pages.clear();

        final int maxLines = HandbookData.PAGE_HEIGHT / font.lineHeight;
        this.startPage = startPage;

        // Everything goes in one long list of lines first, which is then split into pages
        List<String> lines = new ArrayList<>();

        if (!title.isEmpty()) {
            lines.add(title);
            lines.add(HandbookData.FORMAT_MARKER + HandbookData.RULER_TAG);
        }

        if (contents != null) {
            lines.addAll(Collections.nCopies(contents.format(font, startPage, lines.size(), left, top), ""));
            // Line break between the contents and the first paragraph
            if (lines.size() % maxLines != 0) lines.add("");
        }

        if (rawText != null) {
            for (String paragraph : rawText) {
                String raw = paragraph; // For error messages

                if (paragraph.startsWith(HandbookData.FORMAT_MARKER + HandbookData.IMAGE_TAG)) {
                    addImage(font, lines, maxLines, startPage, raw);

                } else if (paragraph.startsWith(HandbookData.FORMAT_MARKER + HandbookData.RECIPE_TAG)) {
                    addRecipe(font, lines, maxLines, startPage, raw);

                } else {
                    for (Map.Entry<String, String> tag : HandbookData.formatTags.entrySet()) {
                        paragraph = paragraph.replace(HandbookData.FORMAT_MARKER + tag.getKey(), tag.getValue());
                    }

                    paragraph = addHyperlinks(font, paragraph, raw, lines, maxLines, startPage, left, top);
                    lines.addAll(HandbookText.wrap(font, paragraph, HandbookData.PAGE_WIDTH));
                }

                // Line break between paragraphs (the last one gets removed later)
                if (lines.size() % maxLines != 0) lines.add("");
            }
        }

        // Split the lines into pages
        List<String> page = new ArrayList<>();
        pages.add(page);

        for (String line : lines) {
            if (page.size() == maxLines) {
                // No blank lines at the end of a page
                while (!page.isEmpty() && page.get(page.size() - 1).isEmpty()) page.remove(page.size() - 1);
                pages.add(page = new ArrayList<>());
            }
            // No blank lines at the start of a page
            if (!page.isEmpty() || !line.isEmpty()) page.add(line);
        }

        return startPage + pages.size();
    }

    private void addImage(Font font, List<String> lines, int maxLines, int startPage, String raw) {
        String[] arguments = raw.split("\\s", 2);
        if (arguments.length < 2) throw new JsonSyntaxException("Missing image name in string " + StringUtils.abbreviate(raw, 50));

        HandbookImage image = HandbookData.images.get(arguments[1]);
        if (image == null) throw new JsonSyntaxException("Image with id " + arguments[1] + " is undefined");

        int height = image.getHeight(font);

        // Start a new page if the image won't fit on this one
        if ((lines.size() % maxLines) * font.lineHeight + height > HandbookData.PAGE_HEIGHT) {
            lines.addAll(Collections.nCopies(maxLines - (lines.size() % maxLines), ""));
        }

        if (image.getWidth() > HandbookData.PAGE_WIDTH || height > HandbookData.PAGE_HEIGHT) {
            EBLogger.warn("Handbook image {} is bigger than a page, it will extend beyond the page area", arguments[1]);
        }

        int page = startPage + lines.size() / maxLines;
        image.addInstance(page, HandbookData.PAGE_WIDTH / 2 - image.getWidth() / 2 + HandbookData.pageX(page),
                HandbookData.TEXT_INSET_Y + (lines.size() % maxLines) * font.lineHeight);

        // Space for the image, as single spaces so that page trimming doesn't remove them
        lines.addAll(Collections.nCopies(height / font.lineHeight, " "));
        lines.add(""); // Extra space after it, which can be removed
    }

    private void addRecipe(Font font, List<String> lines, int maxLines, int startPage, String raw) {
        String[] arguments = raw.split("\\s", 2);
        if (arguments.length < 2) throw new JsonSyntaxException("Missing recipe name in string " + StringUtils.abbreviate(raw, 50));

        HandbookRecipe recipe = HandbookData.recipes.get(arguments[1]);
        if (recipe == null) throw new JsonSyntaxException("Recipe with id " + arguments[1] + " is undefined");

        // Start a new page if the recipe won't fit on this one
        if ((lines.size() % maxLines) * font.lineHeight + HandbookRecipe.HEIGHT > HandbookData.PAGE_HEIGHT) {
            lines.addAll(Collections.nCopies(maxLines - (lines.size() % maxLines), " "));
        }

        int page = startPage + lines.size() / maxLines;

        if (lines.size() % maxLines == 0) lines.add(" ");
        int startLine = lines.size() % maxLines - 1;

        recipe.addInstance(page, HandbookData.PAGE_WIDTH / 2 - HandbookRecipe.WIDTH / 2 + HandbookData.pageX(page),
                HandbookData.TEXT_INSET_Y + startLine * font.lineHeight);

        lines.addAll(Collections.nCopies(HandbookRecipe.HEIGHT / font.lineHeight - 1, " "));
    }

    /// Makes a button for every link in the paragraph and returns the paragraph with each link replaced by its text
    private String addHyperlinks(Font font, String paragraph, String raw, List<String> lines, int maxLines,
                                 int startPage, int left, int top) {
        int linkStart;

        while ((linkStart = paragraph.indexOf(HandbookData.HYPERLINK_MARKER)) > -1) {
            int linkEnd = paragraph.indexOf(HandbookData.HYPERLINK_MARKER, linkStart + 1);
            if (linkEnd < 0) throw new JsonSyntaxException("Un-closed hyperlink marker in string " + StringUtils.abbreviate(raw, 50));

            String beforeLink = paragraph.substring(0, linkStart);
            List<String> upToLink = HandbookText.wrap(font, beforeLink, HandbookData.PAGE_WIDTH);

            String linkRaw = paragraph.substring(linkStart, linkEnd + 1);
            String[] arguments = paragraph.substring(linkStart + 1, linkEnd).split("\\s", 2);

            // The single page being laid out, relative to the section and overall, and the line on that page
            int pageRelative = (lines.size() + upToLink.size() - 1) / maxLines;
            int page = startPage + pageRelative;
            int lineNumber = (lines.size() + upToLink.size() - 1) % maxLines;

            int x = left + HandbookData.pageX(page);
            int y = top + HandbookData.TEXT_INSET_Y + lineNumber * font.lineHeight;

            while (buttons.size() <= pageRelative) buttons.add(new ArrayList<>());

            String lastLine = upToLink.get(upToLink.size() - 1);
            int indent = font.width(lastLine);
            // Line wrapping drops the space before the link when the link starts a new word on the same line
            if (!lastLine.isEmpty() && beforeLink.endsWith(" ") && !lastLine.endsWith(" ")) indent += font.width(" ");

            buttons.get(pageRelative).add(HyperlinkButton.create(x, y, font, arguments, indent,
                    maxLines - lineNumber - 1, HandbookData.isRightPage(page), HandbookData.isSpacelessLanguage()));

            // The link's text replaces the markup, so the button sits exactly over it
            paragraph = paragraph.replace(linkRaw, arguments[arguments.length - 1]);
        }

        return paragraph;
    }

    static HandbookSection fromJson(String id, JsonObject json) {
        HandbookSection section = new HandbookSection(id);

        section.title = GsonHelper.getAsString(json, "title", "");

        if (json.has("include_in_contents")) {
            String contentsId = GsonHelper.getAsString(json, "include_in_contents");
            HandbookContents belongsTo = HandbookData.contentsList.get(contentsId);
            if (belongsTo == null) {
                throw new JsonSyntaxException("Expected include_in_contents to be the id of a previously defined contents, but no contents with the id " + contentsId + " exists yet.");
            }
            belongsTo.addEntry(section);
        }

        if (json.has("contents")) {
            section.contents = HandbookContents.fromJson(section, GsonHelper.getAsJsonObject(json, "contents"));
            HandbookData.contentsList.put(section.contents.id, section.contents);
        }

        if (json.has("text")) {
            List<String> text = new ArrayList<>();
            for (JsonElement element : GsonHelper.getAsJsonArray(json, "text")) {
                text.add(GsonHelper.convertToString(element, "element of array text"));
            }
            section.rawText = text.toArray(String[]::new);
        }

        if (json.has("triggers")) {
            List<ResourceLocation> triggers = new ArrayList<>();
            for (JsonElement element : GsonHelper.getAsJsonArray(json, "triggers")) {
                triggers.add(new ResourceLocation(GsonHelper.convertToString(element, "element of array triggers")));
            }
            section.triggers = triggers.toArray(ResourceLocation[]::new);
        }

        if (json.has("centre")) {
            JsonObject centre = GsonHelper.getAsJsonObject(json, "centre");
            section.centreX = GsonHelper.getAsBoolean(centre, "x", false);
            section.centreY = GsonHelper.getAsBoolean(centre, "y", false);
        }

        // Besides grouping, subsections automatically unlock their parent section
        if (json.has("sections")) populate(section.subsections, json);

        return section;
    }

    static void populate(Map<String, HandbookSection> map, JsonObject json) {
        for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(json, "sections").entrySet()) {
            HandbookSection section = fromJson(entry.getKey(), GsonHelper.convertToJsonObject(entry.getValue(), entry.getKey()));
            map.put(entry.getKey(), section);
            map.putAll(section.subsections);
        }
    }
}
