package com.binaris.wizardry.content;

import com.binaris.wizardry.api.content.data.IStoredSpellVar;
import com.binaris.wizardry.api.content.data.MinionData;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.StoredSpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.util.RayTracer;
import com.binaris.wizardry.core.platform.Services;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/// Commanding minions with a wand, like in the original mod:
///
/// - Sneak and right-click one of your minions with a wand to select it. An arrow appears above it. Doing it again
///   deselects it.
/// - With a minion selected, sneak and right-click with the wand while looking at a creature up to 16 blocks away: the
///   minion attacks it and is deselected.
///
/// Both actions replace casting the wand's spell for that click.
public final class MinionCommands {
    /// Entity id of the player's selected minion. Synced so the client can draw the arrow above it.
    public static final IStoredSpellVar<Integer> SELECTED_MINION = StoredSpellVar.ofInt("selectedMinion", VarPersistence.NEVER).setSynced();
    /// How far away a creature can be to be given as a target.
    public static final double TARGET_RANGE = 16;

    private MinionCommands() {
    }

    public static void register() {
        Services.OBJECT_DATA.spellStoredVariables(SELECTED_MINION);
    }

    /// Returns the player's selected minion, or null if there is none or it is gone.
    @Nullable
    public static Mob getSelectedMinion(Player player) {
        Integer id = Services.OBJECT_DATA.getSpellManagerData(player).getVariable(SELECTED_MINION);
        if (id == null) return null;
        Entity entity = player.level().getEntity(id);
        // The id is checked against the owner too, since it means nothing after the world is reloaded
        return entity instanceof Mob mob && mob.isAlive() && isOwnMinion(player, mob) ? mob : null;
    }

    /// The creature the player is looking at, up to [#TARGET_RANGE] blocks away, or null.
    @Nullable
    public static LivingEntity getLookedAtCreature(Player player) {
        Vec3 origin = player.getEyePosition();
        Vec3 end = origin.add(player.getLookAngle().scale(TARGET_RANGE));
        HitResult hit = RayTracer.rayTrace(player.level(), player, origin, end, 0, false, LivingEntity.class, RayTracer.ignoreEntityFilter(player));
        return hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living ? living : null;
    }

    /// Called first thing when a wand is used. Returns true if the click selected or commanded a minion, in which case
    /// the spell must not be cast. Runs on both sides so the client doesn't start casting either.
    public static boolean onWandUse(Player player) {
        if (!player.isShiftKeyDown()) return false;

        LivingEntity target = getLookedAtCreature(player);
        if (target == null) return false;

        Mob selected = getSelectedMinion(player);

        if (target instanceof Mob mob && isOwnMinion(player, mob)) {
            // Select the minion, or deselect it if it was already selected
            setSelectedMinion(player, mob == selected ? null : mob);
            return true;
        }

        if (selected != null && selected != target) {
            if (!player.level().isClientSide) selected.setTarget(target);
            setSelectedMinion(player, null);
            return true;
        }

        return false;
    }

    private static void setSelectedMinion(Player player, @Nullable Mob minion) {
        if (player.level().isClientSide) return; // The server syncs it
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        data.setVariable(SELECTED_MINION, minion == null ? null : minion.getId());
        data.sync();
    }

    private static boolean isOwnMinion(Player player, Mob mob) {
        if (!Services.OBJECT_DATA.isMinion(mob)) return false;
        MinionData data = Services.OBJECT_DATA.getMinionData(mob);
        return player.getUUID().equals(data.getOwnerUUID());
    }
}
