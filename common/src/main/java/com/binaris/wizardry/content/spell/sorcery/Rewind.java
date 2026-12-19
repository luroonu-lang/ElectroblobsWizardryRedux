package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.event.EBLivingTick;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;

/// Sends the caster back to where they were [#REWIND_SECONDS] seconds ago, and gives back the health they have lost since
/// then, up to [#MAX_HEAL] (before potency). It only ever heals: if the caster had less health back then, they keep what
/// they have now.
///
/// Every player's recent positions are recorded on both sides (a snapshot every [#SNAPSHOT_INTERVAL] ticks), so the
/// client and the server agree on whether there is somewhere to go back to. It fails, costing nothing, if there's no
/// snapshot yet, if the caster has changed dimension since, or if something solid is now where they were.
public class Rewind extends Spell {
    public static final SpellProperty<Integer> REWIND_SECONDS = SpellProperty.intProperty("rewind_seconds", 5);
    public static final SpellProperty<Float> MAX_HEAL = SpellProperty.floatProperty("max_heal", 10F);

    private static final int SNAPSHOT_INTERVAL = 5;
    /// Enough snapshots for the longest rewind a duration modifier can ask for.
    private static final int MAX_SNAPSHOTS = 20 * 20 / SNAPSHOT_INTERVAL;

    private record Snapshot(Vec3 position, float health, ResourceKey<Level> dimension, int tick) {
    }

    // One map per side, as they're used from different threads
    private static final Map<Player, ArrayDeque<Snapshot>> SERVER_HISTORY = new WeakHashMap<>();
    private static final Map<Player, ArrayDeque<Snapshot>> CLIENT_HISTORY = new WeakHashMap<>();

    public Rewind() {
        this.soundValues(1, 0.6f, 0.1f);
    }

    private static Map<Player, ArrayDeque<Snapshot>> history(Level level) {
        return level.isClientSide ? CLIENT_HISTORY : SERVER_HISTORY;
    }

    /// Records a snapshot of every living player every few ticks.
    public static void onLivingTick(EBLivingTick event) {
        if (!(event.getEntity() instanceof Player player) || !player.isAlive() || player.tickCount % SNAPSHOT_INTERVAL != 0) return;

        ArrayDeque<Snapshot> snapshots = history(player.level()).computeIfAbsent(player, p -> new ArrayDeque<>());
        if (!snapshots.isEmpty() && snapshots.peekLast().dimension() != player.level().dimension()) snapshots.clear();
        snapshots.addLast(new Snapshot(player.position(), player.getHealth(), player.level().dimension(), player.tickCount));
        while (snapshots.size() > MAX_SNAPSHOTS) snapshots.removeFirst();
    }

    @Override
    public boolean canCastByEntity() {
        return false;
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level level = ctx.world();
        int ticksBack = (int) (property(REWIND_SECONDS) * 20 * ctx.modifiers().getFactor(SpellModifiers.DURATION));

        Snapshot snapshot = findSnapshot(caster, ticksBack);
        if (snapshot == null) return false;

        Vec3 offset = snapshot.position().subtract(caster.position());
        if (!EntityUtil.fitsBetweenBlocks(level, caster, caster.getBoundingBox().move(offset))) return false;

        if (level.isClientSide) {
            spawnParticles(level, caster.position());
            spawnParticles(level, snapshot.position());
        } else {
            if (caster.isPassenger()) caster.stopRiding();
            caster.teleportTo(snapshot.position().x, snapshot.position().y, snapshot.position().z);
            caster.resetFallDistance();

            float lost = snapshot.health() - caster.getHealth();
            if (lost > 0) caster.heal(Math.min(lost, property(MAX_HEAL) * ctx.modifiers().getFactor(SpellModifiers.POTENCY)));
        }

        // A fresh start, so the same moment can't be gone back to twice
        ArrayDeque<Snapshot> snapshots = history(level).get(caster);
        if (snapshots != null) snapshots.clear();

        this.playSound(level, caster, ctx.castingTicks(), -1);
        return true;
    }

    /// The oldest snapshot no older than the given number of ticks, in the caster's current dimension.
    private static @Nullable Snapshot findSnapshot(Player player, int ticksBack) {
        ArrayDeque<Snapshot> snapshots = history(player.level()).get(player);
        if (snapshots == null) return null;

        for (Snapshot snapshot : snapshots) {
            if (snapshot.dimension() == player.level().dimension() && player.tickCount - snapshot.tick() <= ticksBack) {
                return snapshot;
            }
        }
        return null;
    }

    private static void spawnParticles(Level level, Vec3 pos) {
        for (int i = 0; i < 20; i++) {
            ParticleBuilder.create(EBParticles.SPARKLE)
                    .pos(pos.x + (level.random.nextDouble() - 0.5), pos.y + level.random.nextDouble() * 2, pos.z + (level.random.nextDouble() - 0.5))
                    .velocity(0, 0.05, 0).time(20).color(0.6f, 0.4f, 1).spawn(level);
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT_UP, 75, 0, 600)
                .add(REWIND_SECONDS)
                .add(MAX_HEAL)
                .build();
    }
}
