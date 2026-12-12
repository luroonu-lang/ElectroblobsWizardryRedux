package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.level.Level;

/// Lets the player sense nearby creatures through walls. The highlighting is done client-side in
/// [com.binaris.wizardry.client.effect.SixthSenseHighlighter].
public class SixthSenseMobEffect extends MagicMobEffect {
    public SixthSenseMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xc6ff01);
        hideVanillaParticles();
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }
}
