package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.IStoredSpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.StoredSpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.event.EBLivingDeathEvent;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/// Not from 1.12: an original master spell. The player it's aimed at loses their whole inventory (armour and off
/// hand included) for a few seconds, then gets it back.
///
/// The items fly out as particles but are never dropped: they're kept in the player's own saved data, so nobody can
/// pick them up, and logging out or a restart doesn't lose them. When the time is up each item goes back to its slot,
/// or anywhere in the inventory if something else is there now, or at the player's feet if it's full. If the player
/// dies in the meantime the items drop where they died, as they would have without the spell (unless the
/// keepInventory rule is on, in which case they come back after respawning).
public class Dispossess extends RaySpell {
    /// The items taken from the player, as a list of item tags with their slot. Kept through death and dimension
    /// changes, and saved with the player.
    public static final IStoredSpellVar<CompoundTag> ITEMS_KEY = StoredSpellVar.ofNBT("dispossessedItems", VarPersistence.ALWAYS);
    public static final IStoredSpellVar<Integer> TIMER_KEY = StoredSpellVar.ofInt("dispossessTimer", VarPersistence.ALWAYS)
            .withTicker(Dispossess::update);

    private static final String ITEMS_TAG = "Items";
    private static final String SLOT_TAG = "Slot";
    /// How many of the items are shown flying out.
    private static final int MAX_ITEMS_SHOWN = 8;

    public Dispossess() {
        Services.OBJECT_DATA.spellStoredVariables(ITEMS_KEY, TIMER_KEY);
        this.soundValues(1, 0.8f, 0.2f);
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof Player target) || target.isCreative() || target.isSpectator()) return false;

        if (ctx.world().isClientSide) {
            if (ctx.caster() != null) {
                ParticleBuilder.create(EBParticles.BEAM).entity(ctx.caster()).pos(origin.subtract(ctx.caster().position()))
                        .target(target).color(1, 0.8f, 0.3f).spawn(ctx.world());
            }
            return true;
        }

        if (isDispossessed(target)) return false;

        int duration = (int) (property(DefaultProperties.EFFECT_DURATION) * ctx.modifiers().getFactor(SpellModifiers.DURATION));
        if (!dispossess(target, duration)) return false;

        target.displayClientMessage(Component.translatable(getDescriptionId() + ".dispossessed",
                String.format("%.0f", duration / 20f)), true);
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    public static boolean isDispossessed(Player player) {
        CompoundTag items = Services.OBJECT_DATA.getSpellManagerData(player).getVariable(ITEMS_KEY);
        return items != null && !items.isEmpty();
    }

    /// Takes every item from the player for the given number of ticks. Server side only.
    ///
    /// @return false if the player had nothing to take
    public static boolean dispossess(Player player, int duration) {
        if (player.level().isClientSide) return false;

        Inventory inventory = player.getInventory();
        ListTag list = new ListTag();
        List<ItemStack> shown = new ArrayList<>();

        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            CompoundTag tag = stack.save(new CompoundTag());
            tag.putInt(SLOT_TAG, slot);
            list.add(tag);
            if (shown.size() < MAX_ITEMS_SHOWN) shown.add(stack.copy());
        }

        if (list.isEmpty()) return false;

        CompoundTag items = new CompoundTag();
        items.put(ITEMS_TAG, list);

        // Stored before the inventory is cleared, so the items exist in exactly one place at any time
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        data.setVariable(ITEMS_KEY, items);
        data.setVariable(TIMER_KEY, duration);
        inventory.clearContent();
        player.stopUsingItem();

        spawnItemParticles(player, shown, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1, 0.6f);
        return true;
    }

    private static Integer update(Player player, Integer timer) {
        if (player.level().isClientSide || timer == null) return timer;
        if (timer > 0) return timer - 1;
        if (isDispossessed(player)) giveBack(player);
        return null;
    }

    /// Puts the taken items back into the player's inventory: each in its own slot if it's free, otherwise wherever it
    /// fits, otherwise at the player's feet. Server side only.
    public static void giveBack(Player player) {
        Inventory inventory = player.getInventory();
        List<ItemStack> leftovers = new ArrayList<>();
        List<ItemStack> shown = new ArrayList<>();

        for (StoredItem item : takeStoredItems(Services.OBJECT_DATA.getSpellManagerData(player))) {
            if (shown.size() < MAX_ITEMS_SHOWN) shown.add(item.stack().copy());
            if (item.slot() >= 0 && item.slot() < inventory.getContainerSize() && inventory.getItem(item.slot()).isEmpty()) {
                inventory.setItem(item.slot(), item.stack());
            } else {
                leftovers.add(item.stack());
            }
        }

        for (ItemStack stack : leftovers) {
            inventory.add(stack); // Shrinks the stack by what fitted
            if (!stack.isEmpty()) player.drop(stack, false);
        }

        spawnItemParticles(player, shown, false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1, 0.8f);
        player.displayClientMessage(Component.translatable(Spells.DISPOSSESS.getDescriptionId() + ".returned"), true);
    }

    private record StoredItem(int slot, ItemStack stack) {
    }

    /// Removes the taken items from the player's data and returns them with the slots they came from.
    private static List<StoredItem> takeStoredItems(SpellManagerData data) {
        CompoundTag items = data.getVariable(ITEMS_KEY);
        data.setVariable(ITEMS_KEY, null);
        data.setVariable(TIMER_KEY, null);

        List<StoredItem> result = new ArrayList<>();
        if (items == null) return result;

        ListTag list = items.getList(ITEMS_TAG, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            ItemStack stack = ItemStack.of(tag);
            if (!stack.isEmpty()) result.add(new StoredItem(tag.getInt(SLOT_TAG), stack));
        }
        return result;
    }

    /// If the player dies before getting their items back, they drop where they died like the rest of the inventory,
    /// unless the keepInventory rule is on.
    public static void onLivingDeath(EBLivingDeathEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide || !isDispossessed(player)) return;
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;

        for (StoredItem item : takeStoredItems(Services.OBJECT_DATA.getSpellManagerData(player))) {
            player.drop(item.stack(), true, false);
        }
    }

    private static void spawnItemParticles(Player player, List<ItemStack> stacks, boolean outwards) {
        if (!(player.level() instanceof ServerLevel level)) return;
        double y = player.getY() + player.getBbHeight() * 0.6;
        for (ItemStack stack : stacks) {
            // With a count of 0, the offsets are the particle's velocity
            for (int i = 0; i < 4; i++) {
                double vx = (level.random.nextDouble() - 0.5) * 0.5;
                double vy = 0.2 + level.random.nextDouble() * 0.2;
                double vz = (level.random.nextDouble() - 0.5) * 0.5;
                if (!outwards) {
                    level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack), player.getX() + vx * 4,
                            y + 1, player.getZ() + vz * 4, 0, -vx, -0.15, -vz, 1);
                } else {
                    level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack), player.getX(), y,
                            player.getZ(), 0, vx, vy, vz, 1);
                }
            }
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.SORCERY, SpellTypes.ALTERATION, SpellAction.POINT, 80, 20, 300)
                .add(DefaultProperties.RANGE, 12F)
                .add(DefaultProperties.EFFECT_DURATION, 100)
                .build();
    }
}
