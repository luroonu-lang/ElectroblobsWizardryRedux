package com.binaris.wizardry.content.enchantment;

import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import org.jetbrains.annotations.NotNull;

/// Imbued sword enchantment: like Sharpness, it hooks into the vanilla melee damage bonus (1.25 per level).
public class MagicSwordEnchantment extends TimedEnchantment {

    public MagicSwordEnchantment() {
        super(EnchantmentCategory.WEAPON);
    }

    @Override
    public float getDamageBonus(int level, @NotNull MobType mobType) {
        return level * 1.25F;
    }
}
