package com.binaris.wizardry.content.spell.fire;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.sorcery.ImbueWeapon;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.NotNull;

public class FlamingWeapon extends Spell {
    @Override
    public boolean cast(PlayerCastContext ctx) {
        for (ItemStack stack : EntityUtil.getHotBarAndHandItems(ctx.caster())) {
            Enchantment enchantment;
            if (ImbueWeapon.isMeleeWeapon(stack)) enchantment = Enchantments.FIRE_ASPECT;
            else if (ImbueWeapon.isRangedWeapon(stack)) enchantment = Enchantments.FLAMING_ARROWS;
            else continue;

            if (EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack) > 0) continue;
            if (!ImbueWeapon.imbue(this, ctx, stack, enchantment)) continue;

            this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
            return true;
        }
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.FIRE, SpellTypes.UTILITY, SpellAction.IMBUE, 35, 0, 70)
                .add(DefaultProperties.EFFECT_DURATION, 900)
                .build();
    }
}
