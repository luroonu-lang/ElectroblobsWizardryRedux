package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.content.data.ConjureData;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.ConjureItemSpell;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBItems;
import com.google.common.collect.ImmutableMap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/// Conjures a set of spectral armor into the caster's empty armor slots for a while.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class ConjureArmor extends ConjureItemSpell {
    private static final Map<EquipmentSlot, Item> SPECTRAL_ARMOUR_MAP = ImmutableMap.of(
            EquipmentSlot.HEAD, EBItems.SPECTRAL_HELMET.get(),
            EquipmentSlot.CHEST, EBItems.SPECTRAL_CHESTPLATE.get(),
            EquipmentSlot.LEGS, EBItems.SPECTRAL_LEGGINGS.get(),
            EquipmentSlot.FEET, EBItems.SPECTRAL_BOOTS.get());


    public ConjureArmor() {
        super(EBItems.SPECTRAL_HELMET.get());
        registerSupportedItem(EBItems.SPECTRAL_CHESTPLATE.get());
        registerSupportedItem(EBItems.SPECTRAL_LEGGINGS.get());
        registerSupportedItem(EBItems.SPECTRAL_BOOTS.get());
    }

    @Override
    protected boolean conjureItem(PlayerCastContext ctx) {
        ItemStack armor;
        boolean flag = false;

        int duration = (int) (property(DefaultProperties.ITEM_LIFETIME) * ctx.modifiers().getFactor(SpellModifiers.DURATION));

        for (EquipmentSlot slot : EntityUtil.ARMOR_SLOTS) {
            // Only fills empty slots, so armor the player is wearing is never replaced (and lost), and skips pieces the
            // player already has somewhere in their inventory
            if (!ctx.caster().getItemBySlot(slot).isEmpty() || EntityUtil.doesPlayerHaveItem(ctx.caster(), SPECTRAL_ARMOUR_MAP.get(slot))) {
                continue;
            }

            armor = new ItemStack(SPECTRAL_ARMOUR_MAP.get(slot));
            armor = addItemExtras(ctx, armor);

            ConjureData data = Services.OBJECT_DATA.getConjureData(armor);
            long currentGameTime = ctx.world().getGameTime();
            data.setExpireTime(currentGameTime + duration);
            data.setDuration(duration);
            data.setSummoned(true);
            ctx.caster().setItemSlot(slot, armor);
            flag = true;
        }

        return flag;
    }
}
