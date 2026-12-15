package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.api.content.event.SpellCastEvent;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.util.CastItemUtils;
import com.binaris.wizardry.core.IArtifactEffect;
import com.binaris.wizardry.core.event.WizardryEventBus;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/// The enchanted twine. Equipped, it lets the caster pay out the grapple spell's vine by sneaking (see `Grapple`).
/// Held in hand, it is a grappling hook of its own: holding right-click casts grapple like a wand would, without mana.
public class AbseilingCharmEffect implements IArtifactEffect {
    /// Long enough to never run out, like a bow.
    private static final int USE_DURATION = 72000;
    /// Stops the vine from being fired again every tick by spamming right-click.
    private static final int COOLDOWN = 10;

    @Override
    public int getUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        PlayerCastContext ctx = new PlayerCastContext(level, player, hand, 0, new SpellModifiers());
        // Lets things that stop spellcasting, like the arcane jammer, stop the twine too
        if (CastItemUtils.fireSpellCastEvent(SpellCastEvent.Sources.OTHER, Spells.GRAPPLE, ctx)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingTicks) {
        if (!(user instanceof Player player)) return;
        int castingTicks = USE_DURATION - remainingTicks;
        PlayerCastContext ctx = new PlayerCastContext(level, player, player.getUsedItemHand(), castingTicks, new SpellModifiers());

        if (castingTicks > 0 && CastItemUtils.fireSpellCastEvent(SpellCastEvent.Sources.OTHER, Spells.GRAPPLE, ctx)) {
            player.stopUsingItem();
            return;
        }

        if (CastItemUtils.executeSpellCast(SpellCastEvent.Sources.OTHER, Spells.GRAPPLE, ctx)) {
            CastItemUtils.sendSpellCastPacket(player, Spells.GRAPPLE, ctx);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTicks) {
        if (!(user instanceof Player player)) return;
        CastContext ctx = new CastContext(level, player, USE_DURATION - remainingTicks, new SpellModifiers());
        WizardryEventBus.fireEvent(new SpellCastEvent.Finish(SpellCastEvent.Sources.OTHER, Spells.GRAPPLE, ctx));
        Spells.GRAPPLE.endCast(ctx);
        player.getCooldowns().addCooldown(stack.getItem(), COOLDOWN);
    }

    @Override
    public @Nullable Spell getHeldSpell() {
        return Spells.GRAPPLE;
    }
}
