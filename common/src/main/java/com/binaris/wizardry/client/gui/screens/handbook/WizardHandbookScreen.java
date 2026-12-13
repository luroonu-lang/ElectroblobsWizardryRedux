package com.binaris.wizardry.client.gui.screens.handbook;

import com.binaris.wizardry.core.EBLogger;
import com.binaris.wizardry.core.config.EBClientConfig;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/// The wizard's handbook (port of 1.12's `GuiWizardHandbook`): a book of double page spreads, with buttons to turn
/// the page, skip to the next or previous section and go back to the contents, plus a bookmark ribbon. Sections only
/// appear once the advancement that unlocks them is done (see [HandbookData]).
public class WizardHandbookScreen extends Screen {
    /// The distance of the buttons from the bottom outside corners of the GUI
    private static final int BUTTON_INSET_X = 22, BUTTON_INSET_Y = 13;
    /// The distance between adjacent buttons
    private static final int BUTTON_SPACING = 20;
    /// The distance of the page numbers from the bottom of the GUI
    private static final int PAGE_NUMBER_INSET = 22;
    private static final String MAIN_CONTENTS = "main_contents";

    /// The double page being viewed, the inside of the front cover being 0
    private int currentPage = 0;
    /// The number of single pages in the book, counting the inside of the cover
    private int pageCount = 1;

    private TurnPageButton next, previous, nextSection, previousSection, menu;
    private TurnPageButton.Bookmark bookmark;

    public WizardHandbookScreen() {
        super(Component.translatable("item.ebwizardry.wizard_handbook"));
        HandbookData.load();
    }

    @Override
    public void added() {
        super.added();
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(EBSounds.MISC_BOOK_OPEN.get(), 1.0F));
    }

    private int left() {
        return this.width / 2 - HandbookData.GUI_WIDTH / 2;
    }

    private int top() {
        return this.height / 2 - HandbookData.GUI_HEIGHT / 2;
    }

    private int lastPage() {
        return HandbookData.singleToDoublePage(pageCount);
    }

    @Override
    protected void init() {
        if (!HandbookData.isLoaded()) return;

        int left = left();
        int top = top();
        int buttonY = top + HandbookData.GUI_HEIGHT - BUTTON_INSET_Y - TurnPageButton.HEIGHT;

        HandbookData.recipes.values().forEach(HandbookRecipe::load);

        next = addRenderableWidget(new TurnPageButton(left + HandbookData.GUI_WIDTH - BUTTON_INSET_X - TurnPageButton.WIDTH,
                buttonY, TurnPageButton.Type.NEXT_PAGE, b -> turnPage(1)));
        previous = addRenderableWidget(new TurnPageButton(left + BUTTON_INSET_X, buttonY,
                TurnPageButton.Type.PREVIOUS_PAGE, b -> turnPage(-1)));
        nextSection = addRenderableWidget(new TurnPageButton(left + HandbookData.GUI_WIDTH - BUTTON_INSET_X - TurnPageButton.WIDTH - BUTTON_SPACING,
                buttonY, TurnPageButton.Type.NEXT_SECTION, b -> skipSection(true)));
        previousSection = addRenderableWidget(new TurnPageButton(left + BUTTON_INSET_X + BUTTON_SPACING, buttonY,
                TurnPageButton.Type.PREVIOUS_SECTION, b -> skipSection(false)));
        menu = addRenderableWidget(new TurnPageButton(left + HandbookData.GUI_WIDTH / 2 - 28, buttonY,
                TurnPageButton.Type.CONTENTS, b -> goToContents()));
        bookmark = addRenderableWidget(new TurnPageButton.Bookmark(left + 130, top + 172, b -> goToBookmark()));

        // Lay out every unlocked section in order, each starting where the previous one ended
        pageCount = 1;
        HandbookData.images.values().forEach(HandbookImage::clearInstances);
        HandbookData.recipes.values().forEach(HandbookRecipe::clearInstances);
        HandbookData.contentsList.values().forEach(HandbookContents::reset);

        try {
            for (HandbookSection section : HandbookData.sections.values()) {
                if (section.isUnlocked()) {
                    pageCount = section.format(this.font, pageCount, left, top);
                    section.getButtons().forEach(this::addRenderableWidget);
                }
            }

            HandbookData.contentsList.values().forEach(contents -> contents.getButtons().forEach(this::addRenderableWidget));
        } catch (RuntimeException e) {
            // A broken image, recipe or link id (from a resource pack's handbook, for example) only shows up here:
            // letting it out of init() would crash the game, so show the load error instead
            EBLogger.error("Failed to lay out the wizard's handbook: {}", e.toString());
            HandbookData.unload();
            clearWidgets();
            bookmark = null;
            pageCount = 1;
            currentPage = 0;
            return;
        }

        // Resizing re-runs this, so keep the page in range
        currentPage = Math.min(currentPage, lastPage());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);

        if (!HandbookData.isLoaded()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.ebwizardry.handbook.load_error"),
                    this.width / 2, this.height / 2, 0xFFFFFF);
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        int left = left();
        int top = top();
        int textColour = HandbookData.colour("text");

        HandbookText.enableBlend();

        // Main background
        graphics.blit(HandbookData.TEXTURE, left, top, 0, 0, HandbookData.GUI_WIDTH, HandbookData.GUI_HEIGHT,
                HandbookData.TEXTURE_WIDTH, HandbookData.TEXTURE_HEIGHT);

        // Inside of the front cover
        boolean firstPage = currentPage == 0;
        if (firstPage) {
            graphics.blit(HandbookData.TEXTURE, left, top, 368, 0, HandbookData.GUI_WIDTH / 2, HandbookData.GUI_HEIGHT,
                    HandbookData.TEXTURE_WIDTH, HandbookData.TEXTURE_HEIGHT);
        }
        previous.visible = !firstPage;
        previousSection.visible = !firstPage;
        menu.visible = !firstPage;

        // Inside of the back cover
        boolean lastPage = currentPage == lastPage();
        if (lastPage) {
            HandbookText.blitFlipped(graphics, HandbookData.TEXTURE, left + HandbookData.GUI_WIDTH / 2, top, 368, 0,
                    HandbookData.GUI_WIDTH / 2, HandbookData.GUI_HEIGHT, HandbookData.TEXTURE_WIDTH,
                    HandbookData.TEXTURE_HEIGHT, true, false);
        }
        next.visible = !lastPage;
        nextSection.visible = !lastPage;

        // Page numbers
        int pageNumberY = top + HandbookData.GUI_HEIGHT - PAGE_NUMBER_INSET;
        if (currentPage > 0) {
            String number = String.valueOf(HandbookData.doubleToSinglePage(currentPage, false));
            graphics.drawString(font, number, left + HandbookData.TEXT_INSET_X + HandbookData.PAGE_WIDTH / 2
                    - font.width(number) / 2, pageNumberY, textColour, false);
        }
        if (!lastPage) {
            String number = String.valueOf(HandbookData.doubleToSinglePage(currentPage, true));
            graphics.drawString(font, number, left + HandbookData.GUI_WIDTH - HandbookData.TEXT_INSET_X
                    - HandbookData.PAGE_WIDTH / 2 - font.width(number) / 2, pageNumberY, textColour, false);
        }

        // Main content (images and recipes only have instances in unlocked sections)
        HandbookData.contentsList.values().forEach(c -> {
            if (c.section.isUnlocked()) c.draw(graphics, font, currentPage, left, top);
        });
        HandbookData.sections.values().forEach(s -> {
            if (s.isUnlocked()) s.draw(graphics, font, currentPage, left, top);
        });
        HandbookData.images.values().forEach(i -> i.draw(graphics, font, currentPage, left, top));
        HandbookData.recipes.values().forEach(r -> r.draw(graphics, font, currentPage, left, top));

        // Buttons and links
        super.render(graphics, mouseX, mouseY, partialTick);

        // Bookmark
        HandbookText.enableBlend();
        int bookmarkedPage = bookmarkedPage();
        if (currentPage == bookmarkedPage) {
            bookmark.visible = false;
            graphics.blit(HandbookData.TEXTURE, left + 138, top, 299, 0, 11, 191,
                    HandbookData.TEXTURE_WIDTH, HandbookData.TEXTURE_HEIGHT);
        } else {
            bookmark.visible = true;
            bookmark.setX(left + (currentPage > bookmarkedPage ? 130 : 147));
            graphics.blit(HandbookData.TEXTURE, bookmark.getX(), top, bookmark.isMouseOver(mouseX, mouseY) ? 310 : 288,
                    0, 11, 191, HandbookData.TEXTURE_WIDTH, HandbookData.TEXTURE_HEIGHT);
        }
        RenderSystem.disableBlend();

        // Recipe tooltips go on top of everything
        HandbookData.recipes.values().forEach(r -> r.drawTooltips(graphics, font, currentPage, left, top, mouseX, mouseY));
    }

    // Navigation

    private void turnPage(int direction) {
        currentPage = Math.max(0, Math.min(lastPage(), currentPage + direction));
    }

    private void skipSection(boolean forwards) {
        HandbookSection currentSection = null;

        if (currentPage < lastPage()) {
            // Take the right-hand page when going forwards and the left-hand page when going back
            int page = HandbookData.doubleToSinglePage(currentPage, forwards);
            for (HandbookSection section : HandbookData.sections.values()) {
                if (section.containsPage(page)) {
                    currentSection = section;
                    break;
                }
            }
        }

        List<HandbookSection> visibleSections = new ArrayList<>(HandbookData.sections.values());
        visibleSections.removeIf(s -> !s.isUnlocked());

        int index = currentSection == null ? visibleSections.size() : visibleSections.indexOf(currentSection);

        if (forwards) {
            currentPage = index + 1 < visibleSections.size()
                    ? HandbookData.singleToDoublePage(visibleSections.get(index + 1).startPage) : lastPage();
        } else if (index > 0) {
            currentPage = HandbookData.singleToDoublePage(visibleSections.get(index - 1).startPage);
        }
    }

    private void goToContents() {
        HandbookSection contents = HandbookData.sections.get(MAIN_CONTENTS);
        if (contents != null && contents.isUnlocked()) currentPage = HandbookData.singleToDoublePage(contents.startPage);
    }

    void goToSection(HandbookSection section) {
        if (section.isUnlocked()) currentPage = HandbookData.singleToDoublePage(section.startPage);
    }

    private void goToBookmark() {
        currentPage = Math.max(0, Math.min(lastPage(), bookmarkedPage()));
    }

    /// The double page the bookmark is on
    private int bookmarkedPage() {
        HandbookSection section = HandbookData.sections.get(HandbookData.bookmarkSection);
        if (section == null || !section.isUnlocked()) return 0;
        return HandbookData.singleToDoublePage(section.startPage) + HandbookData.bookmarkPage;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Right-clicking the bookmark moves it to the current page
        if (button == 1 && bookmark != null && bookmark.isMouseOver(mouseX, mouseY)) {
            int leftPage = HandbookData.doubleToSinglePage(currentPage, false);
            for (Map.Entry<String, HandbookSection> entry : HandbookData.sections.entrySet()) {
                // The bookmark marks the left-hand page
                if (entry.getValue().containsPage(leftPage)) HandbookData.bookmarkSection = entry.getKey();
            }

            HandbookSection section = HandbookData.sections.get(HandbookData.bookmarkSection);
            if (section != null) HandbookData.bookmarkPage = currentPage - HandbookData.singleToDoublePage(section.startPage);
            bookmark.playDownSound(this.minecraft.getSoundManager());
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return EBClientConfig.BOOKS_PAUSE_GAME.get();
    }
}
