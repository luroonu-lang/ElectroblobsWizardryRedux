package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.api.content.item.IManaItem;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.util.CastItemDataHelper;
import com.binaris.wizardry.api.content.util.CastItemUtils;
import com.binaris.wizardry.content.spell.healing.Resurrection;
import com.binaris.wizardry.core.EBLogger;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/// Amulet of the immortal: lets its wearer cast resurrection on themselves from the death screen.
///
/// When the wearer dies with a wand that knows resurrection (and has the mana for it) on their hotbar, that wand is
/// marked and kept in the dead player's inventory instead of being dropped, since it is needed to cast the spell.
/// The death screen shows a "Resurrect" button for it (see `DeathScreenMixin`), which becomes available after the
/// spell's wait time. Pressing it revives the player where they died and gives the wand back, minus the mana. If the
/// player respawns normally instead, the wand is dropped where they died, like the rest of their items (or kept, with
/// keepInventory).
///
/// The amulet only needs to be worn at the moment of death: other mods may drop it with the rest of the inventory.
public final class ResurrectionAmulet {
    /// Stack tag that marks the wand kept back for the death screen.
    private static final String IMMORTAL_TAG = "ebwizardry:Immortal";

    private ResurrectionAmulet() {
    }

    /// Whether the stack is a casting item that knows resurrection.
    public static boolean canStackResurrect(ItemStack stack) {
        return stack.getItem() instanceof ICastItem castItem
                && Arrays.asList(castItem.getSpells(stack)).contains(Spells.RESURRECTION);
    }

    /// Hotbar slot of the wand kept back for the death screen, or -1. Works on both sides, as the dead player's
    /// inventory is synced to their client.
    public static int findKeptWandSlot(Inventory inventory) {
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (isMarked(inventory.getItem(i))) return i;
        }
        return -1;
    }

    /// Seconds left before the death screen button can be used, given the ticks since the death screen opened.
    public static int getRemainingWaitSeconds(int ticksSinceDeath) {
        return Math.max(0, Mth.ceil((Spells.RESURRECTION.property(Resurrection.WAIT_TIME) - ticksSinceDeath) / 20f));
    }

    /// A wand taken out of the inventory and the hotbar slot it came from.
    public record KeptWand(int slot, ItemStack stack) {
    }

    /// Called as the player dies, before their items are dropped. If they wear the amulet, the first hotbar wand
    /// that can cast resurrection is marked and taken out of the inventory so it is not dropped; the caller puts it
    /// back with [#afterDeath] once the drops are done. Returns null if there is no such wand.
    @Nullable
    public static KeptWand takeOutWand(ServerPlayer player) {
        if (!ArtifactChannel.isEquipped(player, EBItems.AMULET_RESURRECTION.get())) return null;

        Inventory inventory = player.getInventory();
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!canStackResurrect(stack) || !hasManaFor(stack, player)) continue;

            stack.getOrCreateTag().putBoolean(IMMORTAL_TAG, true);
            inventory.setItem(i, ItemStack.EMPTY);
            return new KeptWand(i, stack);
        }
        return null;
    }

    /// Called once the player is done dying, to put the wand taken out by [#takeOutWand] back into their inventory.
    /// If another mod cancelled the death, it is put back unmarked.
    public static void afterDeath(ServerPlayer player, KeptWand wand) {
        if (!player.isDeadOrDying()) unmark(wand.stack());
        putBack(player, wand);
    }

    /// Puts a wand back into the player's inventory, in its old slot if that is still free.
    public static void putBack(ServerPlayer player, KeptWand wand) {
        Inventory inventory = player.getInventory();
        if (inventory.getItem(wand.slot()).isEmpty()) {
            inventory.setItem(wand.slot(), wand.stack());
        } else if (!inventory.add(wand.stack())) {
            // Something else filled the slot and the inventory, so the wand is dropped after all
            player.drop(wand.stack(), true, false);
        }
    }

    /// Called when the death screen button is pressed. Casts resurrection on the dead player with the kept wand.
    public static void resurrect(ServerPlayer player) {
        if (!player.isDeadOrDying() || player.deathTime < Spells.RESURRECTION.property(Resurrection.WAIT_TIME)) {
            EBLogger.warn("Received a resurrect button packet, but {} was not able to resurrect yet. This should not happen!", player.getName().getString());
            return;
        }

        Inventory inventory = player.getInventory();
        int slot = findKeptWandSlot(inventory);
        if (slot < 0) {
            EBLogger.warn("Received a resurrect button packet, but {} had no wand kept back. This should not happen!", player.getName().getString());
            return;
        }

        ItemStack wand = inventory.getItem(slot);
        ICastItem castItem = (ICastItem) wand.getItem();
        SpellModifiers modifiers = CastItemUtils.calculateModifiers(wand, player, Spells.RESURRECTION);
        PlayerCastContext ctx = new PlayerCastContext(player.level(), player, InteractionHand.MAIN_HAND, 0, modifiers);
        if (!castItem.canCast(wand, Spells.RESURRECTION, ctx)) {
            player.sendSystemMessage(Component.translatable("spell.ebwizardry.resurrection.cannot_cast"));
            return;
        }

        // Take the wand out first, so the respawn does not drop it where the player died
        inventory.setItem(slot, ItemStack.EMPTY);
        unmark(wand);

        ServerPlayer revived = Resurrection.revive(player);

        if (wand.getItem() instanceof IManaItem manaItem) {
            manaItem.consumeMana(wand, CastItemUtils.calcCastCost(Spells.RESURRECTION, modifiers), revived);
        }
        if (!revived.isCreative()) {
            CastItemDataHelper.setCurrentCooldown(wand, CastItemUtils.calcCastCooldown(Spells.RESURRECTION, modifiers), revived.level().getGameTime());
        }
        putBack(revived, new KeptWand(slot, wand));

        revived.server.getPlayerList().broadcastSystemMessage(Component.translatable(
                "spell.ebwizardry.resurrection.resurrect_self", revived.getDisplayName()), false);
    }

    /// Called after a player respawned normally. A wand kept back for the death screen is dropped where they died,
    /// or just unmarked if the inventory was kept.
    public static void onRespawn(ServerPlayer newPlayer, ServerPlayer oldPlayer, boolean keepEverything) {
        boolean inventoryKept = keepEverything || newPlayer.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        Inventory oldInventory = oldPlayer.getInventory();

        for (int i = 0; i < oldInventory.getContainerSize(); i++) {
            ItemStack stack = oldInventory.getItem(i);
            if (!isMarked(stack)) continue;

            unmark(stack);
            if (inventoryKept) {
                unmark(newPlayer.getInventory().getItem(i));
                continue;
            }

            oldInventory.setItem(i, ItemStack.EMPTY);
            ItemEntity item = new ItemEntity(oldPlayer.level(), oldPlayer.getX(), oldPlayer.getY(), oldPlayer.getZ(), stack);
            item.setDefaultPickUpDelay();
            oldPlayer.level().addFreshEntity(item);
        }
    }

    private static boolean hasManaFor(ItemStack stack, Player player) {
        if (!(stack.getItem() instanceof IManaItem manaItem)) return true;
        SpellModifiers modifiers = CastItemUtils.calculateModifiers(stack, player, Spells.RESURRECTION);
        return player.isCreative() || manaItem.getMana(stack) >= CastItemUtils.calcCastCost(Spells.RESURRECTION, modifiers);
    }

    private static boolean isMarked(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        // Only wands count: creative players can put the tag on any item, and resurrect() casts it to ICastItem
        return stack.getItem() instanceof ICastItem && tag != null && tag.getBoolean(IMMORTAL_TAG);
    }

    private static void unmark(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        tag.remove(IMMORTAL_TAG);
        if (tag.isEmpty()) stack.setTag(null);
    }
}
