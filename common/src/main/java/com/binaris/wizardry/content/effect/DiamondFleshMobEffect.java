package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/// Greatly improves armor and armor toughness. Slows the entity slightly, like [OakFleshMobEffect].
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry (same attribute UUIDs and default values).
public class DiamondFleshMobEffect extends MagicMobEffect {

    public DiamondFleshMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0);
        hideVanillaParticles();
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, "158a8af2-6db0-4340-a01c-a7b60d10ddf4", -0.1f, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(Attributes.ARMOR_TOUGHNESS, "a68d4532-5847-426c-9b03-d541b113cec2", 3.0f, AttributeModifier.Operation.ADDITION);
        this.addAttributeModifier(Attributes.ARMOR, "46a095be-82dd-43fd-8b67-13f51591eb8e", 4.0f, AttributeModifier.Operation.ADDITION);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }
}
