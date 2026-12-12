package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.ImbuementEnchantData;
import com.binaris.wizardry.api.content.event.EBEntityJoinLevelEvent;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.ice.FreezingWeapon;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBEnchantments;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.NotNull;

/// Temporarily enchants the first sword or bow in the caster's hotbar: swords get [EBEnchantments#MAGIC_SWORD] (extra
/// melee damage), bows get [EBEnchantments#MAGIC_BOW] (extra arrow damage, like Power). The enchantment level depends
/// on the caster's potency and it is removed when the imbuement expires.
public class ImbueWeapon extends Spell {
    private static final String PROCESSED_ARROW_TAG = "ebwizardry.imbued_arrow";

    public static boolean isSword(ItemStack stack) {
        return stack.getItem() instanceof SwordItem;
    }

    public static boolean isBow(ItemStack stack) {
        return stack.getItem() instanceof BowItem;
    }

    /// @return the imbuement level for the given modifiers: 1 for normal potency, +1 per potency tier above that.
    public static int getImbuementLevel(SpellModifiers modifiers) {
        float potency = modifiers.getFactor(SpellModifiers.POTENCY);
        return potency == 1.0f ? 1 : (int) ((potency - 1.0f) / EBServerConfig.POTENCY_INCREASE_PER_TIER.get() + 0.5f);
    }

    /// @return true if any item carried by the player currently has the given (temporary) enchantment.
    public static boolean hasImbuement(Player player, Enchantment enchantment) {
        for (ItemStack stack : EntityUtil.getAllItems(player)) {
            if (!stack.isEmpty() && EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack) > 0) return true;
        }
        return false;
    }

    /// Applies the given enchantment to the stack for the spell's (duration-modified) effect duration.
    ///
    /// @return false if the stack can't hold imbuements.
    public static boolean imbue(Spell spell, PlayerCastContext ctx, ItemStack stack, Enchantment enchantment) {
        ImbuementEnchantData data = Services.OBJECT_DATA.getImbuementData(stack);
        if (data == null) return false;

        long expiry = (long) (ctx.world().getGameTime()
                + ctx.modifiers().get(SpellModifiers.DURATION, spell.property(DefaultProperties.EFFECT_DURATION)));
        stack.enchant(enchantment, getImbuementLevel(ctx.modifiers()));
        data.addImbuement(enchantment, expiry);

        if (ctx.world().isClientSide) {
            for (int i = 0; i < 10; i++) {
                double x = ctx.caster().getX() + ctx.world().random.nextDouble() * 2 - 1;
                double y = ctx.caster().getY() + ctx.caster().getEyeHeight() - 0.5 + ctx.world().random.nextDouble();
                double z = ctx.caster().getZ() + ctx.world().random.nextDouble() * 2 - 1;
                ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, 0.1, 0).color(0.9f, 0.7f, 1).spawn(ctx.world());
            }
        }
        return true;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        // Won't work if the weapon already has the enchantment
        for (ItemStack stack : EntityUtil.getHotBarAndHandItems(ctx.caster())) {
            Enchantment enchantment;

            if (isSword(stack)) enchantment = EBEnchantments.MAGIC_SWORD.get();
            else if (isBow(stack)) enchantment = EBEnchantments.MAGIC_BOW.get();
            else continue;

            if (EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack) > 0 || hasImbuement(ctx.caster(), enchantment))
                continue;
            if (!imbue(this, ctx, stack, enchantment)) continue;

            this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
            return true;
        }
        return false;
    }

    /// Applies the bow imbuements (magic bow damage and freezing arrows) to arrows right after they are shot.
    public static void onArrowJoinLevel(EBEntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof AbstractArrow arrow)) return;
        // Arrows loaded from disk also join the level: only handle each arrow once
        if (arrow.getTags().contains(PROCESSED_ARROW_TAG) || !(arrow.getOwner() instanceof LivingEntity archer)) return;
        arrow.addTag(PROCESSED_ARROW_TAG);

        ItemStack bow = archer.getMainHandItem();
        if (!isBow(bow)) {
            bow = archer.getOffhandItem();
            if (!isBow(bow)) return;
        }

        // Works exactly like the Power enchantment
        int level = EnchantmentHelper.getItemEnchantmentLevel(EBEnchantments.MAGIC_BOW.get(), bow);
        if (level > 0) arrow.setBaseDamage(arrow.getBaseDamage() + level * 0.5D + 0.5D);

        level = EnchantmentHelper.getItemEnchantmentLevel(EBEnchantments.FREEZING_WEAPON.get(), bow);
        if (level > 0) FreezingWeapon.markFreezingArrow(arrow, level);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.IMBUE, 20, 0, 50)
                .add(DefaultProperties.EFFECT_DURATION, 900)
                .build();
    }
}
