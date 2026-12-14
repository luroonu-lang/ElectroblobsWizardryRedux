package com.binaris.wizardry.content.block;

import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.blockentity.ThornsBlockEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.setup.registries.EBBlockEntities;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Two-block-tall thorns summoned by Forest of Thorns. They grow through [#AGE] stages, slow down anything inside them
/// and hurt creatures that aren't allies of the caster once a second (or when punched). The caster, damage multiplier
/// and lifetime live in the [ThornsBlockEntity] of the lower half.
///
/// In 1.12.2 the age was an "actual state" read from the tile entity; here it is a real block state property.
@SuppressWarnings("deprecation")
public class ThornsBlock extends Block implements EntityBlock {
    public static final int MAX_AGE = 7;
    public static final int GROWTH_STAGE_DURATION = 2;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public ThornsBlock() {
        super(BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(4).sound(SoundType.GRASS)
                .offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));
        this.registerDefaultState(this.stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(AGE, MAX_AGE));
    }

    @Override
    protected void createBlockStateDefinition(@NotNull StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, AGE);
    }

    /// Places a young pair of thorns with its lower half at the given position.
    public void placeAt(Level level, BlockPos lowerPos, int flags) {
        level.setBlock(lowerPos, defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER).setValue(AGE, 0), flags);
        level.setBlock(lowerPos.above(), defaultBlockState().setValue(HALF, DoubleBlockHalf.UPPER).setValue(AGE, 0), flags);
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean canSurvive(@NotNull BlockState state, @NotNull LevelReader level, @NotNull BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
        }
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    // Same idea as DoublePlantBlock: each half disappears when the other one does
    @Override
    public @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction, @NotNull BlockState neighborState,
                                           @NotNull LevelAccessor level, @NotNull BlockPos pos, @NotNull BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (direction == Direction.UP)) {
            boolean otherHalfPresent = neighborState.is(this) && neighborState.getValue(HALF) != half;
            if (!otherHalfPresent) return Blocks.AIR.defaultBlockState();
        }
        if (half == DoubleBlockHalf.LOWER && direction == Direction.DOWN && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void entityInside(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Entity entity) {
        if (applyThornDamage(level, pos, state, entity)) {
            // Needs to happen on the client too for players
            entity.makeStuckInBlock(state, new Vec3(0.25, 0.05, 0.25));
        }
    }

    @Override
    public void attack(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player) {
        applyThornDamage(level, pos, state, player);
    }

    /// Hurts the entity once a second, unless it's an ally of whoever summoned the thorns.
    ///
    /// @return false if the entity is an ally and shouldn't be affected at all
    private static boolean applyThornDamage(Level level, BlockPos pos, BlockState state, Entity target) {
        DamageSource source = level.damageSources().cactus();
        float damage = Spells.FOREST_OF_THORNS.property(DefaultProperties.DAMAGE);

        BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        if (level.getBlockEntity(lowerPos) instanceof ThornsBlockEntity thorns) {
            damage *= thorns.getDamageMultiplier();
            LivingEntity caster = thorns.getCaster();
            if (!AllyDesignation.isValidTarget(caster, target)) return false;
            if (caster != null) source = MagicDamageSource.causeDirectMagicDamage(caster, EBDamageSources.MAGIC);
        }

        if (!level.isClientSide && target.tickCount % 20 == 0) {
            EntityUtil.attackEntityWithoutKnockback(target, source, damage);
        }
        return true;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new ThornsBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        if (level.isClientSide || type != EBBlockEntities.THORNS.get()) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<ThornsBlockEntity>) ThornsBlockEntity::serverTick;
    }
}
