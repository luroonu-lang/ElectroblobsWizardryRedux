package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/// Greatly improves armor and knockback resistance. Slows the entity slightly, like [OakFleshMobEffect].
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry (same attribute UUIDs and default values).
public class IronFleshMobEffect extends MagicMobEffect {

    public IronFleshMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0);
        hideVanillaParticles();
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, "fe607d55-50e3-4f4f-a959-6571503f92f4", -0.1f, AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, "6f78206e-8dd4-4d44-9792-d7a882111951", 0.3f, AttributeModifier.Operation.ADDITION);
        this.addAttributeModifier(Attributes.ARMOR, "e1adff1e-8510-4a09-96ed-ef677cad20c1", 4.0f, AttributeModifier.Operation.ADDITION);
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }
}
