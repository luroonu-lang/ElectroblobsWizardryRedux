package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.IStoredSpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.StoredSpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.event.EBPlayerUseBlockEvent;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Reveals a walkable path back to a remembered location. Sneak-right-click a block with the spell selected to remember
/// the location, then cast it normally to reveal the path.
///
/// The path is worked out on each side with a throwaway zombie's navigation: the server only decides the feedback
/// message and sound, the client draws the particles, so no packet is needed (the 1.12.2 version sent the path).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Clairvoyance extends Spell {
    /// The number of ticks it takes each path particle to move from one path point to the next.
    public static final int PARTICLE_MOVEMENT_INTERVAL = 45;

    public static final IStoredSpellVar<BlockPos> LOCATION_KEY = StoredSpellVar.ofBlockPos("clairvoyancePos", VarPersistence.ALWAYS).setSynced();
    public static final IStoredSpellVar<String> DIMENSION_KEY = StoredSpellVar.ofString("clairvoyanceDimension", VarPersistence.ALWAYS).setSynced();

    public Clairvoyance() {
        Services.OBJECT_DATA.spellStoredVariables(LOCATION_KEY, DIMENSION_KEY);
    }

    @Override
    public boolean requiresPacket() {
        return false;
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
        if (caster.isShiftKeyDown()) return false; // Sneaking is for remembering a location

        Level world = ctx.world();
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(caster);
        String dimension = data.getVariable(DIMENSION_KEY);
        BlockPos location = data.getVariable(LOCATION_KEY);

        if (location == null || dimension == null) {
            message(caster, "undefined");
            return false;
        }
        if (!dimension.equals(world.dimension().location().toString())) {
            message(caster, "wrongdimension");
            return false;
        }

        message(caster, "searching");
        float range = ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));
        Path path = findPath(world, caster, location, range);

        if (path == null) {
            message(caster, "outofrange");
            return false;
        }

        if (world.isClientSide) {
            spawnPathParticles(world, path, ctx.modifiers().getFactor(SpellModifiers.DURATION));
        } else {
            this.playSound(world, caster, ctx.castingTicks(), -1);
        }
        return true;
    }

    private void message(Player caster, String key) {
        if (!caster.level().isClientSide) caster.displayClientMessage(Component.translatable(getDescriptionId() + "." + key), true);
    }

    /// Finds a walkable path from the caster to the location, or null if there isn't one within range.
    private static @Nullable Path findPath(Level world, Player caster, BlockPos location, float range) {
        Zombie pathfinder = new Zombie(EntityType.ZOMBIE, world);
        AttributeInstance followRange = pathfinder.getAttribute(Attributes.FOLLOW_RANGE);
        if (followRange != null) {
            // The node budget was fixed from the default follow range when the navigation was created, so scale it too
            pathfinder.getNavigation().setMaxVisitedNodesMultiplier((float) (range / followRange.getValue()));
            followRange.setBaseValue(range);
        }
        pathfinder.setPos(caster.getX(), caster.getY(), caster.getZ());
        pathfinder.setOnGround(true);
        pathfinder.setPathfindingMalus(BlockPathTypes.WATER, 0);
        if (pathfinder.getNavigation() instanceof GroundPathNavigation navigation) navigation.setCanOpenDoors(true);

        Path path = pathfinder.getNavigation().createPath(location, 0);
        return path != null && path.canReach() ? path : null;
    }

    private static void spawnPathParticles(Level world, Path path, float durationMultiplier) {
        int lifetime = (int) (Spells.CLAIRVOYANCE.property(DefaultProperties.DURATION) * durationMultiplier);
        Node end = path.getEndNode();
        if (end == null) return;

        // One particle every two nodes, each moving towards the node two steps ahead
        for (int i = 0; i < path.getNodeCount() - 1; i += 2) {
            Node point = path.getNode(i);
            Node next = path.getNodeCount() - i <= 2 ? end : path.getNode(i + 2);

            ParticleBuilder.create(EBParticles.PATH).pos(point.x + 0.5, point.y + 0.5, point.z + 0.5)
                    .velocity((next.x - point.x) / (double) PARTICLE_MOVEMENT_INTERVAL,
                            (next.y - point.y) / (double) PARTICLE_MOVEMENT_INTERVAL,
                            (next.z - point.z) / (double) PARTICLE_MOVEMENT_INTERVAL)
                    .time(lifetime).color(0, 1, 0.3f).spawn(world);
        }

        ParticleBuilder.create(EBParticles.PATH).pos(end.x + 0.5, end.y + 0.5, end.z + 0.5)
                .time(lifetime).color(1f, 1f, 1f).spawn(world);
    }

    /// Sneak-right-clicking a block with clairvoyance selected remembers the space next to the clicked face.
    public static void onPlayerUseBlock(EBPlayerUseBlockEvent event) {
        Player player = event.getPlayer();
        if (!player.isShiftKeyDown()) return;

        ItemStack stack = player.getItemInHand(event.getHand());
        if (!(stack.getItem() instanceof ICastItem castItem) || !(castItem.getCurrentSpell(stack) instanceof Clairvoyance))
            return;

        BlockPos pos = event.getPos().above();
        HitResult hit = player.pick(8, 1, false);
        if (hit instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(event.getPos())) {
            pos = event.getPos().relative(blockHit.getDirection());
        }

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        data.setVariable(LOCATION_KEY, pos);
        data.setVariable(DIMENSION_KEY, event.getLevel().dimension().location().toString());

        if (!event.getLevel().isClientSide) {
            data.sync();
            player.displayClientMessage(Component.translatable(Spells.CLAIRVOYANCE.getDescriptionId() + ".confirm",
                    Component.translatable(Spells.CLAIRVOYANCE.getDescriptionId())), true);
        }
        event.setCanceled(true);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT_UP, 20, 10, 100)
                .add(DefaultProperties.RANGE, 256F)
                .add(DefaultProperties.DURATION, 1800)
                .build();
    }
}
