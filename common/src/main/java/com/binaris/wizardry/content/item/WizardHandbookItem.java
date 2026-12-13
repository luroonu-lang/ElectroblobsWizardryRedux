package com.binaris.wizardry.content.item;

import com.binaris.wizardry.api.client.util.ClientUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/// The wizard's handbook, which opens the in-game guide to the mod when used (see `WizardHandbookScreen`)
public class WizardHandbookItem extends Item {
    public WizardHandbookItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) ClientUtils.openHandbook();
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ebwizardry.wizard_handbook.author", "Electroblob").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.ebwizardry.wizard_handbook.desc").withStyle(ChatFormatting.GRAY));
    }
}
