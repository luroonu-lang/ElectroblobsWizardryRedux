package com.binaris.wizardry.client;

import net.minecraft.world.item.Item;

import java.util.List;

public final class NotImplementedItems {
    // Every item is implemented now; add any item that isn't to this list to mark it in its tooltip
    static List<Item> ITEMS = List.of();

    public static void init() {
    }

    public static boolean notImplemented(Item item) {
        return ITEMS.contains(item);
    }

    private NotImplementedItems() {
    }
}
