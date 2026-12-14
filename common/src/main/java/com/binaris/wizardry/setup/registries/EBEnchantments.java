package com.binaris.wizardry.setup.registries;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.content.DeferredObject;
import com.binaris.wizardry.content.enchantment.MagicSwordEnchantment;
import com.binaris.wizardry.content.enchantment.TimedEnchantment;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

import java.util.HashMap;
import java.util.Map;

@SuppressWarnings("unused")
public final class EBEnchantments {
    static Map<String, DeferredObject<Enchantment>> ENCHANTMENTS = new HashMap<>();

    // Temporary enchantments applied by the imbuement spells (Imbue Weapon, Freezing Weapon)
    public static final DeferredObject<Enchantment> MAGIC_SWORD = enchantment("magic_sword", new MagicSwordEnchantment());
    public static final DeferredObject<Enchantment> MAGIC_BOW = enchantment("magic_bow", new TimedEnchantment(EnchantmentCategory.BOW));
    public static final DeferredObject<Enchantment> FREEZING_WEAPON = enchantment("freezing_weapon", new TimedEnchantment(EnchantmentCategory.BREAKABLE));

    private EBEnchantments() {
    }

    // ======= Registry =======
    public static void register(RegisterFunction<Enchantment> function) {
        ENCHANTMENTS.forEach(((id, enchantment) ->
                function.register(BuiltInRegistries.ENCHANTMENT, WizardryMainMod.location(id), enchantment.get())));
    }

    // ======= Helpers =======
    static DeferredObject<Enchantment> enchantment(String name, Enchantment enchantment) {
        DeferredObject<Enchantment> deferredEnchant = new DeferredObject<>(() -> enchantment);
        ENCHANTMENTS.put(name, deferredEnchant);
        return deferredEnchant;
    }
}
