package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.api.content.item.IManaItem;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.util.CastItemUtils;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.entity.ShieldEntity;
import com.binaris.wizardry.content.item.ScrollItem;
import com.binaris.wizardry.content.spell.healing.Shield;
import com.binaris.wizardry.core.ArtifactEffectContext;
import com.binaris.wizardry.core.ArtifactUtils;
import com.binaris.wizardry.core.IArtifactEffect;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/// Raises a short-lived shield (paid with the mana of a wand bound to the Shield spell) whenever a projectile in front
/// of the wearer is heading towards them.
public class AutoShieldAmuletEffect implements IArtifactEffect {
    private static final double DETECTION_RADIUS = 5;

    @Override
    public void onTick(LivingEntity user, Level level, ArtifactEffectContext context) {
        if (level.isClientSide || !(user instanceof Player player) || Shield.getShield(player) != null) return;
        if (!incomingProjectile(player, level)) return;

        ArtifactUtils.findMatchingWandAndExecute(player, Spells.SHIELD, wand -> {
            if (wand.getItem() instanceof ScrollItem || !(wand.getItem() instanceof ICastItem castItem)) return;

            SpellModifiers modifiers = new SpellModifiers();
            PlayerCastContext ctx = new PlayerCastContext(level, player, InteractionHand.MAIN_HAND, 0, modifiers);
            if (!castItem.canCast(wand, Spells.SHIELD, ctx) || !Spells.SHIELD.cast(ctx)) return;

            // The player may be channelling another spell, so the shield can't rely on isUsingItem() to expire:
            // it's never ended by Shield.endCast, so give it a fixed lifetime
            ShieldEntity shield = Shield.getShield(player);
            if (shield != null) shield.setLifetime(Shield.AUTO_SHIELD_LIFETIME);

            if (wand.getItem() instanceof IManaItem manaItem) {
                // The shield lasts about a second, so charge one second's worth of the continuous spell's cost
                manaItem.consumeMana(wand, CastItemUtils.calcCastCost(Spells.SHIELD, modifiers), player);
            }
        });
    }

    private static boolean incomingProjectile(Player player, Level level) {
        Vec3 look = player.getLookAngle();
        Vec3 playerPos = player.position().add(0, player.getBbHeight() / 2, 0);

        for (Projectile projectile : EntityUtil.getEntitiesWithinRadius(DETECTION_RADIUS, player.getX(), player.getY(),
                player.getZ(), level, Projectile.class)) {
            if (projectile.getOwner() == player || projectile.getDeltaMovement().lengthSqr() < 1.0E-4) continue;

            Vec3 toPlayer = playerPos.subtract(projectile.position()).normalize();
            // (Roughly) the angle the shield will protect
            if (Math.acos(toPlayer.scale(-1).dot(look)) > Math.PI * 0.4f) continue;

            Vec3 velocity = projectile.getDeltaMovement().normalize();
            if (Math.acos(toPlayer.dot(velocity)) < Math.PI * 0.2f) return true;
        }

        return false;
    }
}
