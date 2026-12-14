package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.EntityCastContext;
import com.binaris.wizardry.api.content.spell.internal.LocationCastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.content.block.ThornsBlock;
import com.binaris.wizardry.content.blockentity.ThornsBlockEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBBlocks;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/// Summons a ring of thorns around the caster (see [ThornsBlock]).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class ForestOfThorns extends Spell {
    @Override
    public boolean requiresPacket() {
        return false;
    }

    @Override
    public boolean canCastByEntity() {
        return true;
    }

    @Override
    public boolean canCastByLocation() {
        return true;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        if (!summonThorns(ctx, ctx.caster().blockPosition())) return false;
        this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
        return true;
    }

    @Override
    public boolean cast(EntityCastContext ctx) {
        if (!summonThorns(ctx, ctx.caster().blockPosition())) return false;
        this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
        return true;
    }

    @Override
    public boolean cast(LocationCastContext ctx) {
        if (!summonThorns(ctx, ctx.pos().relative(ctx.direction()))) return false;
        this.playSound(ctx.world(), ctx.x(), ctx.y(), ctx.z(), ctx.castingTicks(), ctx.duration());
        return true;
    }

    private boolean summonThorns(CastContext ctx, BlockPos origin) {
        Level world = ctx.world();
        if (world.isClientSide) return true;

        double radius = ctx.modifiers().get(SpellModifiers.BLAST, property(DefaultProperties.EFFECT_RADIUS));
        List<BlockPos> ring = new ArrayList<>((int) (7 * radius)); // 7 is a bit more than 2 pi

        for (int x = -(int) radius; x <= radius; x++) {
            for (int z = -(int) radius; z <= radius; z++) {
                double distance = Mth.sqrt(x * x + z * z);
                if (distance > radius || distance < radius - 1.5) continue;

                Integer y = BlockUtil.getNearestSurface(world, origin.offset(x, 0, z), Direction.UP, (int) radius, true,
                        BlockUtil.SurfaceCriteria.BUILDABLE);
                if (y != null) ring.add(new BlockPos(origin.getX() + x, y, origin.getZ() + z));
            }
        }

        if (ring.isEmpty()) return false;

        int lifetime = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.DURATION));
        ThornsBlock thorns = (ThornsBlock) EBBlocks.THORNS.get();

        // Since the surface search went upwards, each position is the space just above the floor
        for (BlockPos pos : ring) {
            if (!BlockUtil.canBlockBeReplaced(world, pos) || !BlockUtil.canBlockBeReplaced(world, pos.above())) continue;

            thorns.placeAt(world, pos, Block.UPDATE_ALL);
            if (world.getBlockEntity(pos) instanceof ThornsBlockEntity blockEntity) {
                blockEntity.setLifetime(lifetime);
                blockEntity.setCaster(ctx.caster());
                blockEntity.setDamageMultiplier(ctx.modifiers().getFactor(SpellModifiers.POTENCY));
                blockEntity.sync();
            }
        }
        return true;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.EARTH, SpellTypes.CONSTRUCT, SpellAction.SUMMON, 100, 20, 250)
                .add(DefaultProperties.EFFECT_RADIUS, 3)
                .add(DefaultProperties.DURATION, 600)
                .add(DefaultProperties.DAMAGE, 1F)
                .build();
    }
}
