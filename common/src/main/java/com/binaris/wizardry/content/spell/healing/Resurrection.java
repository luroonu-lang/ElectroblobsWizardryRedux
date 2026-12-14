package com.binaris.wizardry.content.spell.healing;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.content.item.artifact.ResurrectionAmulet;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;

/// Brings the nearest dead ally back to life where they died, once they have been dead for the wait time (shorter
/// with potency), with half their health.
///
/// 1.12 put the dead player entity back into the world by hand. Here the server respawns them the vanilla way, which
/// closes their death screen, keeps or clears the inventory as the keepInventory rule says (their items were
/// dropped when they died), and lets other mods react to the respawn; they are then moved back to where they died.
///
/// The amulet of the immortal lets a player cast this on themselves from the death screen, see [ResurrectionAmulet].
///
/// Not ported: the sparkles over dead allies while holding a wand with this spell (the client removes a dead
/// player's entity after a second, so there is nothing to draw them at).
public class Resurrection extends Spell {
    /// How long an ally has to have been dead, in ticks, before they can be resurrected.
    public static final SpellProperty<Integer> WAIT_TIME = SpellProperty.intProperty("wait_time", 200);

    @Override
    public boolean cast(PlayerCastContext ctx) {
        if (ctx.world().isClientSide || !(ctx.caster() instanceof ServerPlayer caster)) return false;

        MinecraftServer server = caster.getServer();
        if (server == null) return false;

        double radius = property(DefaultProperties.EFFECT_RADIUS) * ctx.modifiers().getFactor(SpellModifiers.RANGE);
        // Potency reduces the time you have to wait to resurrect an ally
        int waitTime = (int) (property(WAIT_TIME) / ctx.modifiers().getFactor(SpellModifiers.POTENCY));

        ServerPlayer deadAlly = server.getPlayerList().getPlayers().stream()
                .filter(p -> p != caster && p.isDeadOrDying() && p.deathTime > waitTime)
                .filter(p -> p.level() == caster.level() && p.distanceToSqr(caster) < radius * radius)
                .filter(p -> AllyDesignation.isPlayerAlly(caster, p))
                .min(Comparator.comparingDouble(caster::distanceToSqr))
                .orElse(null);

        if (deadAlly == null) return false;

        ServerPlayer revived = revive(deadAlly);

        server.getPlayerList().broadcastSystemMessage(Component.translatable("spell.ebwizardry.resurrection.resurrect_ally",
                revived.getDisplayName(), caster.getDisplayName()), false);
        return true;
    }

    /// Brings a dead player back where they died with half their health, and returns the new player entity (the
    /// server replaces the player entity on respawn, so the old one must not be used after this).
    public static ServerPlayer revive(ServerPlayer deadPlayer) {
        ServerLevel level = deadPlayer.serverLevel();
        Vec3 pos = deadPlayer.position();
        float yRot = deadPlayer.getYRot();
        float xRot = deadPlayer.getXRot();

        ServerPlayer revived = deadPlayer.server.getPlayerList().respawn(deadPlayer, false);
        // The respawn button handler does this in vanilla: the connection must control the new player entity
        revived.connection.player = revived;
        revived.teleportTo(level, pos.x, pos.y, pos.z, yRot, xRot);
        revived.setHealth(revived.getMaxHealth() / 2);

        spawnParticles(level, revived);
        ((Resurrection) Spells.RESURRECTION).playSound(level, revived, 0, -1);
        return revived;
    }

    private static void spawnParticles(ServerLevel level, Player player) {
        for (int i = 0; i < 10; i++) {
            double x = player.getX() + level.random.nextDouble() * 2 - 1;
            double y = player.getY() + player.getBbHeight() * 0.85 - 0.5 + level.random.nextDouble();
            double z = player.getZ() + level.random.nextDouble() * 2 - 1;
            ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(0, 0.1, 0).color(1, 1, 0.3f)
                    .allowServer(true).spawn(level);
        }
    }

    @Override
    public boolean requiresPacket() {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.HEALING, SpellTypes.ALTERATION, SpellAction.SUMMON, 150, 25, 400)
                .add(DefaultProperties.EFFECT_RADIUS, 8)
                .add(WAIT_TIME, 200)
                .build();
    }
}
