package com.binaris.wizardry.client;

import com.binaris.wizardry.setup.registries.EBItems;
import net.minecraft.world.item.Item;

import java.util.List;

public final class NotImplementedItems {
    static List<Item> ITEMS = List.of(
            EBItems.AMULET_RESURRECTION.get(),
            EBItems.WIZARD_HANDBOOK.get()
    );

    public static void init() {
    }

    public static boolean notImplemented(Item item) {
        return ITEMS.contains(item);
    }

    private NotImplementedItems() {
    }
}
