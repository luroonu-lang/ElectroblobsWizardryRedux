package com.binaris.wizardry.core;

import com.binaris.wizardry.api.content.spell.Spell;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public interface IArtifactEffect extends IEventEffect<ArtifactEffectContext> {

    /// How long the artifact can be held in use, in ticks. Zero (the default) means it can't be used directly; any
    /// other value lets the player hold right-click with it, which calls the methods below.
    default int getUseDuration(ItemStack stack) {
        return 0;
    }

    /// Called when the player right-clicks with the artifact, if [#getUseDuration] isn't zero.
    default InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    /// Called every tick while the artifact is held in use.
    default void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingTicks) {
    }

    /// Called when the player stops using the artifact, or its use duration runs out.
    default void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTicks) {
    }

    /// The continuous spell this artifact casts while it's held in use, if any. Lets spells that check whether their
    /// caster is still casting them treat the artifact like a wand.
    default @Nullable Spell getHeldSpell() {
        return null;
    }
}
