package com.binaris.wizardry.client.gui.screens.handbook;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.core.EBLogger;
import com.binaris.wizardry.core.config.EBClientConfig;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBKeyBinding;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.util.*;

/// Everything the wizard's handbook needs besides the screen itself: the layout constants, the content parsed from
/// `assets/ebwizardry/texts/handbook_<language>.json`, the bookmark and which sections the player has unlocked.
/// Port of the static half of 1.12's `GuiWizardHandbook`.
///
/// The content is parsed each time the book is opened (and when a toast needs a section title), so changes to the
/// language or resource packs are always picked up. Unlock progress is kept separately, as the set of advancements the
/// server says the player has completed.
public final class HandbookData {
    static final ResourceLocation TEXTURE = WizardryMainMod.location("textures/gui/handbook/handbook.png");
    private static final String DEFAULT_LANGUAGE = "en_us";
    private static final Set<String> SPACELESS_LANGUAGES = Set.of("zh_cn", "zh_tw", "zh_hk", "ja_jp");

    // Formatting markup
    static final char FORMAT_MARKER = '#';
    static final char HYPERLINK_MARKER = '@';
    static final String IMAGE_TAG = "image";
    static final String RECIPE_TAG = "recipe";
    static final String RULER_TAG = "ruler";

    /// The dimensions of the rendered GUI area
    static final int GUI_WIDTH = 288, GUI_HEIGHT = 180;
    /// The dimensions of the GUI texture itself
    static final int TEXTURE_WIDTH = 512, TEXTURE_HEIGHT = 256;
    /// The dimensions of the area of a single page in which text can be drawn
    static final int PAGE_WIDTH = 120, PAGE_HEIGHT = 140;
    /// The distance of the text from the top outside corner of each page
    static final int TEXT_INSET_X = 17, TEXT_INSET_Y = 16;

    /// All sections, subsections included, in page order
    static final Map<String, HandbookSection> sections = new LinkedHashMap<>();
    static final Map<String, HandbookContents> contentsList = new HashMap<>();
    static final Map<String, HandbookImage> images = new HashMap<>();
    static final Map<String, HandbookRecipe> recipes = new HashMap<>();
    private static final Map<String, Integer> colours = new HashMap<>();
    /// Format tags and what they are replaced with, longest tag first so that no tag eats the start of another
    static final Map<String, String> formatTags = new LinkedHashMap<>();

    /// The section holding the bookmark and the double page within it, kept while the game is running
    static String bookmarkSection;
    static int bookmarkPage;

    private static final Set<ResourceLocation> completedAdvancements = new HashSet<>();
    private static final Set<String> newSections = new HashSet<>();
    @Nullable
    private static String loadedLanguage;

    private HandbookData() {
    }

    // Page helpers

    /// Converts a single page index (the numbers printed on the pages) to the double page spread it is on
    static int singleToDoublePage(int singlePage) {
        return singlePage / 2;
    }

    /// Converts a double page spread to the index of its left or right single page
    static int doubleToSinglePage(int doublePage, boolean rightHandPage) {
        return rightHandPage ? doublePage * 2 + 1 : doublePage * 2;
    }

    static boolean isRightPage(int singlePage) {
        return singlePage % 2 == 1;
    }

    /// The x position of the text area of the given single page, relative to the left of the GUI
    static int pageX(int singlePage) {
        return isRightPage(singlePage) ? GUI_WIDTH - TEXT_INSET_X - PAGE_WIDTH : TEXT_INSET_X;
    }

    static int colour(String key) {
        return colours.getOrDefault(key, 0xFF000000);
    }

    static boolean isSpacelessLanguage() {
        return SPACELESS_LANGUAGES.contains(Minecraft.getInstance().getLanguageManager().getSelected());
    }

    // Progress

    static boolean isProgressionEnabled() {
        return EBClientConfig.HANDBOOK_PROGRESSION.get();
    }

    static boolean isCompleted(ResourceLocation advancement) {
        return completedAdvancements.contains(advancement);
    }

    static boolean isNew(String sectionId) {
        return newSections.contains(sectionId);
    }

    /// Called once the player has seen a page of the given section
    static void markSeen(String sectionId) {
        newSections.remove(sectionId);
    }

    /// Called when the server sends the player's completed advancements, on login and whenever one is completed
    ///
    /// @param showToasts whether to show a toast for each section this unlocks
    public static void updateUnlockStatus(boolean showToasts, Collection<ResourceLocation> completed) {
        Set<ResourceLocation> previous = new HashSet<>(completedAdvancements);
        completedAdvancements.clear();
        completedAdvancements.addAll(completed);

        if (!showToasts || !isProgressionEnabled()) return;
        if (!isLoaded() && !load()) return;

        for (HandbookSection section : sections.values()) {
            if (section.hasTriggers() && !section.isTriggeredBy(previous) && section.isTriggeredBy(completedAdvancements)) {
                Minecraft.getInstance().getToasts().addToast(new HandbookToast(section.title));
                newSections.add(section.id);
            }
        }
    }

    // Loading

    static boolean isLoaded() {
        return Minecraft.getInstance().getLanguageManager().getSelected().equals(loadedLanguage);
    }

    /// Throws the loaded handbook away, so that the screen shows the load error instead of a broken book. Used when
    /// laying the pages out finds a broken reference, which parsing the file doesn't check.
    static void unload() {
        loadedLanguage = null;
        sections.clear();
        contentsList.clear();
        images.clear();
        recipes.clear();
    }

    /// Parses the handbook file for the current language
    ///
    /// @return whether it was loaded successfully
    static boolean load() {
        Minecraft minecraft = Minecraft.getInstance();
        String language = minecraft.getLanguageManager().getSelected();
        loadedLanguage = null;

        sections.clear();
        contentsList.clear();
        images.clear();
        recipes.clear();
        colours.clear();

        Optional<Resource> resource = findHandbookFile(minecraft.getResourceManager(), language);
        if (resource.isEmpty()) {
            EBLogger.error("Couldn't find the wizard's handbook file for {} or {}", language, DEFAULT_LANGUAGE);
            return false;
        }

        try (Reader reader = resource.get().openAsReader()) {
            JsonObject json = GsonHelper.parse(reader);

            for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(json, "colours").entrySet()) {
                colours.put(entry.getKey(), 0xFF000000 | Integer.decode(entry.getValue().getAsString()));
            }

            initFormatTags();
            HandbookImage.populate(images, json);
            HandbookRecipe.populate(recipes, json);
            HandbookSection.populate(sections, json);

            if (sections.isEmpty()) throw new JsonSyntaxException("The handbook has no sections");

            String startSection = GsonHelper.getAsString(json, "bookmark_start_section");
            if (!sections.containsKey(startSection)) {
                throw new JsonSyntaxException("Section with id " + startSection + " is undefined");
            }
            if (bookmarkSection == null || !sections.containsKey(bookmarkSection)) {
                bookmarkSection = startSection;
                bookmarkPage = 0;
            }

            loadedLanguage = language;
            return true;

        } catch (IOException | RuntimeException e) {
            EBLogger.error("Failed to load the wizard's handbook for language {}: {}", language, e.toString());
            sections.clear();
            return false;
        }
    }

    /// Tries the current language, then the main variant of the same language (so `es_ar` falls back to `es_es`), then
    /// English
    private static Optional<Resource> findHandbookFile(ResourceManager manager, String language) {
        List<String> candidates = new ArrayList<>();
        candidates.add(language);
        int underscore = language.indexOf('_');
        if (underscore > 0) {
            String base = language.substring(0, underscore);
            candidates.add(base + "_" + base);
        }
        candidates.add(DEFAULT_LANGUAGE);

        for (String candidate : candidates) {
            Optional<Resource> resource = manager.getResource(WizardryMainMod.location("texts/handbook_" + candidate + ".json"));
            if (resource.isPresent()) return resource;
        }
        return Optional.empty();
    }

    private static void initFormatTags() {
        Map<String, String> tags = new HashMap<>();

        tags.put("next_spell_key", EBKeyBinding.NEXT_SPELL.getTranslatedKeyMessage().getString());
        tags.put("previous_spell_key", EBKeyBinding.PREVIOUS_SPELL.getTranslatedKeyMessage().getString());
        int manaPerCrystal = EBServerConfig.MANA_PER_CRYSTAL.get();
        tags.put("example_charging_loss", String.valueOf(manaPerCrystal - 30));
        tags.put("mana_per_crystal", String.valueOf(manaPerCrystal));
        tags.put("novice_max_charge", String.valueOf(SpellTiers.NOVICE.getMaxCharge()));
        tags.put("apprentice_max_charge", String.valueOf(SpellTiers.APPRENTICE.getMaxCharge()));
        tags.put("advanced_max_charge", String.valueOf(SpellTiers.ADVANCED.getMaxCharge()));
        tags.put("master_max_charge", String.valueOf(SpellTiers.MASTER.getMaxCharge()));
        tags.put("version", Services.PLATFORM.getModVersion(WizardryMainMod.MOD_ID));
        tags.put("mcversion", SharedConstants.getCurrentVersion().getName());

        tags.put("colour_novice", "§7");
        tags.put("colour_apprentice", SpellTiers.APPRENTICE.getColor().toString());
        tags.put("colour_advanced", SpellTiers.ADVANCED.getColor().toString());
        tags.put("colour_master", SpellTiers.MASTER.getColor().toString());

        tags.put("colour_fire", Elements.FIRE.getColor().toString());
        tags.put("colour_ice", Elements.ICE.getColor().toString());
        tags.put("colour_lightning", Elements.LIGHTNING.getColor().toString());
        tags.put("colour_necromancy", Elements.NECROMANCY.getColor().toString());
        tags.put("colour_earth", Elements.EARTH.getColor().toString());
        tags.put("colour_sorcery", Elements.SORCERY.getColor().toString());
        tags.put("colour_healing", Elements.HEALING.getColor().toString());

        tags.put("colour_reset", "§0");

        formatTags.clear();
        tags.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed())
                .forEach(e -> formatTags.put(e.getKey(), e.getValue()));
    }
}
