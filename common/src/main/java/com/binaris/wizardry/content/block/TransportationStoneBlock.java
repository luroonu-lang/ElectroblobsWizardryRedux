package com.binaris.wizardry.content.block;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.content.spell.sorcery.Transportation;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBBlocks;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/// A small stone that needs a solid block below it. Eight of them in a ring make a stone circle, which players can
/// remember by right-clicking one with a wand, and then return to with [Transportation].
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class TransportationStoneBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 6, 11);

    public TransportationStoneBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.3f).sound(SoundType.STONE)
                .lightLevel(state -> 7).noOcclusion().pushReaction(PushReaction.DESTROY));
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean canSurvive(@NotNull BlockState state, @NotNull LevelReader level, @NotNull BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction, @NotNull BlockState neighborState,
                                           @NotNull LevelAccessor level, @NotNull BlockPos pos, @NotNull BlockPos neighborPos) {
        // Returning air here breaks the block and drops it, like a torch
        if (direction == Direction.DOWN && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player,
                                          @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!(player.getItemInHand(hand).getItem() instanceof ICastItem)) return InteractionResult.PASS;

        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos centre = pos.offset(x, 0, z);
                if (testForCircle(level, centre)) {
                    rememberCircle(level, player, new Transportation.Location(centre, level.dimension()));
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }

        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("block.ebwizardry.transportation_stone.invalid"), true);
        } else {
            // Shows the stones that are needed to complete the most likely circle
            BlockPos centre = findMostLikelyCircle(level, pos);
            if (centre != null) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        if (x == 0 && z == 0) continue;
                        ParticleBuilder.create(EBParticles.PATH).pos(Vec3.atCenterOf(centre).add(x, -0.3125, z))
                                .color(0x86ff65).time(200).scale(2).spawn(level);
                    }
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void rememberCircle(Level level, Player player, Transportation.Location here) {
        List<Transportation.Location> locations = Transportation.getLocations(player);
        boolean server = !level.isClientSide;

        if (ArtifactChannel.isEquipped(player, EBItems.CHARM_TRANSPORTATION.get())) {
            if (locations.remove(here)) {
                if (server) sendLocationMessage(player, "forget", here);
            } else {
                locations.add(here);
                if (server) sendLocationMessage(player, "remember", here);

                if (locations.size() > Transportation.MAX_REMEMBERED_LOCATIONS) {
                    Transportation.Location removed = locations.remove(0);
                    if (server) sendLocationMessage(player, "forget", removed);
                }
            }
        } else {
            // Without the charm, the circle replaces the most recent one
            locations.remove(here); // Prevents duplicates
            if (!locations.isEmpty()) locations.remove(locations.size() - 1);
            locations.add(here);
            if (server) {
                player.displayClientMessage(Component.translatable("block.ebwizardry.transportation_stone.confirm",
                        Component.translatable(Spells.TRANSPORTATION.getDescriptionId())), true);
            }
        }

        Transportation.setLocations(player, locations);
    }

    private static void sendLocationMessage(Player player, String key, Transportation.Location location) {
        BlockPos pos = location.pos();
        player.displayClientMessage(Component.translatable("block.ebwizardry.transportation_stone." + key, pos.getX(), pos.getY(),
                pos.getZ(), location.dimension().location().toString()), true);
    }

    /// Returns whether the given position is free and surrounded by a complete ring of 8 stones of transportation.
    public static boolean testForCircle(Level level, BlockPos pos) {
        if (level.getBlockState(pos).blocksMotion() || level.getBlockState(pos.above()).blocksMotion()) return false;
        return getCircleCompleteness(level, pos) == 8;
    }

    private static @Nullable BlockPos findMostLikelyCircle(Level level, BlockPos pos) {
        int bestSoFar = 0;
        BlockPos result = null;

        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                BlockPos centre = pos.offset(x, 0, z);
                int n = getCircleCompleteness(level, centre);
                if (n > bestSoFar) {
                    bestSoFar = n;
                    result = centre;
                }
            }
        }
        return result;
    }

    private static int getCircleCompleteness(Level level, BlockPos pos) {
        int n = 0;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                if (level.getBlockState(pos.offset(x, 0, z)).is(EBBlocks.TRANSPORTATION_STONE.get())) n++;
            }
        }
        return n;
    }
}
