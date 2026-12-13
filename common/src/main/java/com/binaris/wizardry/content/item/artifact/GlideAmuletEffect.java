package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.api.content.data.CastCommandData;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.core.ArtifactEffectContext;
import com.binaris.wizardry.core.IArtifactEffect;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/// Windfeather amulet: falling more than 3 blocks has a 50% chance to start the glide spell, which stops on landing.
public class GlideAmuletEffect implements IArtifactEffect {
    /// The longest the glide lasts, in ticks.
    private static final int GLIDE_DURATION = 600;

    @Override
    public void onTick(LivingEntity user, Level level, ArtifactEffectContext context) {
        if (level.isClientSide || !(user instanceof Player player)) return;
        CastCommandData data = Services.OBJECT_DATA.getCastCommandData(player);

        // This should be a chance per fall, so it can't just check the fall distance is over 3 every tick. Falling from
        // rest, the player moves about 0.35 blocks per tick at 3 blocks, so a 0.5 block window catches every fall once.
        if (player.fallDistance > 3 && player.fallDistance < 3.5f && level.random.nextFloat() < 0.5f) {
            if (!data.isCommandCasting()) data.startCastingContinuousSpell(Spells.GLIDE, new SpellModifiers(), GLIDE_DURATION);
        } else if (player.onGround() && data.isCommandCasting() && data.getSpell() == Spells.GLIDE) {
            data.stopCastingContinuousSpell();
        }
    }
}
