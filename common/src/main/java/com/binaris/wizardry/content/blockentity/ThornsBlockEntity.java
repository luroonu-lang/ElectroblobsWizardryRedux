package com.binaris.wizardry.content.blockentity;

import com.binaris.wizardry.content.block.ThornsBlock;
import com.binaris.wizardry.setup.registries.EBBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/// Lives in the lower half of a thorns block. Grows the thorns through their [ThornsBlock#AGE] stages, keeps the
/// damage multiplier of the spell that summoned them and removes them when their lifetime runs out.
public class ThornsBlockEntity extends CasterBlockEntity {
    private int ticksExisted = 0;
    private int lifetime = 600;
    private float damageMultiplier = 1;

    public ThornsBlockEntity(BlockPos pos, BlockState state) {
        super(EBBlockEntities.THORNS.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ThornsBlockEntity thorns) {
        thorns.ticksExisted++;
        thorns.setChanged();

        if (thorns.ticksExisted > thorns.lifetime) {
            level.destroyBlock(pos, false); // The upper half goes with it, see ThornsBlock#updateShape
            return;
        }

        int age = state.getValue(ThornsBlock.AGE);
        if (thorns.ticksExisted % ThornsBlock.GROWTH_STAGE_DURATION == 0 && age < ThornsBlock.MAX_AGE) {
            level.setBlock(pos, state.setValue(ThornsBlock.AGE, age + 1), Block.UPDATE_CLIENTS);
            BlockState upper = level.getBlockState(pos.above());
            if (upper.is(state.getBlock()))
                level.setBlock(pos.above(), upper.setValue(ThornsBlock.AGE, age + 1), Block.UPDATE_CLIENTS);
        }
    }

    public void setLifetime(int lifetime) {
        this.lifetime = lifetime;
        setChanged();
    }

    public float getDamageMultiplier() {
        return damageMultiplier;
    }

    public void setDamageMultiplier(float damageMultiplier) {
        this.damageMultiplier = damageMultiplier;
        setChanged();
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        ticksExisted = tag.getInt("timer");
        lifetime = tag.getInt("maxTimer");
        damageMultiplier = tag.contains("damageMultiplier") ? tag.getFloat("damageMultiplier") : 1;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("timer", ticksExisted);
        tag.putInt("maxTimer", lifetime);
        tag.putFloat("damageMultiplier", damageMultiplier);
    }
}
