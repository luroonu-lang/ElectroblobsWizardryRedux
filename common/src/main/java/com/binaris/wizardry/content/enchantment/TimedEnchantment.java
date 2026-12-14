package com.binaris.wizardry.content.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import org.jetbrains.annotations.NotNull;

/// A temporary enchantment that is only ever applied by imbuement spells (and removed again when the imbuement
/// expires, see [com.binaris.wizardry.api.content.data.ImbuementEnchantData]). It can't be obtained any other way: not
/// at the enchanting table, from anvils, loot or villagers. The level is the caster's potency tier (1-4).
public class TimedEnchantment extends Enchantment {

    public TimedEnchantment(EnchantmentCategory category) {
        super(Rarity.COMMON, category, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
    }

    @Override
    public int getMaxLevel() {
        return 4;
    }

    @Override
    public boolean canEnchant(@NotNull ItemStack stack) {
        return false;
    }

    @Override
    public boolean isTreasureOnly() {
        return true;
    }

    @Override
    public boolean isDiscoverable() {
        return false;
    }

    @Override
    public boolean isTradeable() {
        return false;
    }
}
