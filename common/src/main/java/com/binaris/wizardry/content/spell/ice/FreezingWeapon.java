package com.binaris.wizardry.content.spell.ice;

import com.binaris.wizardry.api.content.event.EBLivingHurtEvent;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.sorcery.ImbueWeapon;
import com.binaris.wizardry.setup.registries.EBEnchantments;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.NotNull;

/// Temporarily enchants the first weapon in the caster's hotbar with [EBEnchantments#FREEZING_WEAPON]: melee
/// hits and the arrows, bolts or tridents fired from it apply frost to the target (longer with higher levels).
public class FreezingWeapon extends Spell {
    /// Prefix of the entity tag that marks an arrow shot from a freezing weapon; the level follows it.
    private static final String FREEZING_ARROW_TAG = "ebwizardry.freezing_arrow.";

    public static void markFreezingArrow(AbstractArrow arrow, int level) {
        arrow.addTag(FREEZING_ARROW_TAG + level);
    }

    private static int getFreezingArrowLevel(Entity arrow) {
        for (String tag : arrow.getTags()) {
            if (!tag.startsWith(FREEZING_ARROW_TAG)) continue;
            try {
                return Integer.parseInt(tag.substring(FREEZING_ARROW_TAG.length()));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Enchantment enchantment = EBEnchantments.FREEZING_WEAPON.get();
        // Won't work if a weapon already has the enchantment
        if (ImbueWeapon.hasImbuement(ctx.caster(), enchantment)) return false;

        for (ItemStack stack : EntityUtil.getHotBarAndHandItems(ctx.caster())) {
            if (!ImbueWeapon.isMeleeWeapon(stack) && !ImbueWeapon.isRangedWeapon(stack)) continue;
            if (EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack) > 0) continue;
            if (!ImbueWeapon.imbue(this, ctx, stack, enchantment)) continue;

            this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
            return true;
        }
        return false;
    }

    public static void onLivingHurt(EBLivingHurtEvent event) {
        LivingEntity target = event.getDamagedEntity();
        if (target.level().isClientSide || target.isInvulnerableTo(event.getSource())) return;

        // Melee hits (players can only attack with their main hand)
        if (event.getSource().getEntity() instanceof LivingEntity attacker && event.getSource().getDirectEntity() == attacker
                && ImbueWeapon.isMeleeWeapon(attacker.getMainHandItem())) {
            int level = EnchantmentHelper.getItemEnchantmentLevel(EBEnchantments.FREEZING_WEAPON.get(), attacker.getMainHandItem());
            // Frost lasts for longer because it doesn't do any actual damage
            if (level > 0) target.addEffect(new MobEffectInstance(EBMobEffects.FROST.get(), level * 200, 0));
        }

        // Projectiles
        if (event.getSource().getDirectEntity() instanceof AbstractArrow arrow) {
            int level = getFreezingArrowLevel(arrow);
            if (level > 0) target.addEffect(new MobEffectInstance(EBMobEffects.FROST.get(), level * 150, 0));
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.ICE, SpellTypes.UTILITY, SpellAction.IMBUE, 35, 0, 70)
                .add(DefaultProperties.EFFECT_DURATION, 900)
                .build();
    }
}
