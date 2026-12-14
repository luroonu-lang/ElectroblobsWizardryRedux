package com.binaris.wizardry.client.effect;

import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/// Client-side half of the sixth sense effect. The 1.12.2 version drew a marker over each creature in range with the
/// depth test off; here the vanilla glowing outline is used instead, which is also visible through walls.
/// With the Charm of Sixth Sense, hostile mobs and players get their own outline colours, like the original markers.
public final class SixthSenseHighlighter {
    private static final int PASSIVE_COLOUR = 0xc6ff01;
    private static final int HOSTILE_COLOUR = 0xff3c28;
    private static final int PLAYER_COLOUR = 0x3cb4ff;

    private SixthSenseHighlighter() {
    }

    /// Whether the given entity should be outlined for the local player.
    public static boolean shouldHighlight(Entity entity) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || entity == player || !(entity instanceof LivingEntity) || entity instanceof ArmorStand)
            return false;

        MobEffectInstance effect = player.getEffect(EBMobEffects.SIXTH_SENSE.get());
        if (effect == null) return false;

        double radius = Spells.SIXTH_SENSE.property(DefaultProperties.EFFECT_RADIUS)
                * (1 + effect.getAmplifier() * EBServerConfig.RANGE_INCREASE_PER_LEVEL.get());
        return entity.distanceToSqr(player) < radius * radius;
    }

    /// The outline colour for a highlighted entity, or `original` if it isn't highlighted by sixth sense.
    public static int getOutlineColour(Entity entity, int original) {
        if (entity.isCurrentlyGlowing() || !shouldHighlight(entity)) return original;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && ArtifactChannel.isEquipped(player, EBItems.CHARM_SIXTH_SENSE.get())) {
            if (entity instanceof Enemy) return HOSTILE_COLOUR;
            if (entity instanceof Player) return PLAYER_COLOUR;
        }
        return PASSIVE_COLOUR;
    }
}
