package com.binaris.wizardry.content.spell.ice;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.effect.FrozenSolidMobEffect;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.EBBlocks;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Continuous stream of frost that builds walls of ice where it hits the ground (two blocks high) or other surfaces,
/// and freezes mobs solid. The ice melts after a while.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class WallOfFrost extends RaySpell {
    private static final int MINIMUM_PLACEMENT_RANGE = 2;

    public WallOfFrost() {
        this.particleVelocity(1);
        this.particleSpacing(0.5);
        this.soundValues(0.5f, 1, 0);
    }

    @Override
    public boolean isInstantCast() {
        return false;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        // Wall of frost freezes creatures solid too
        if (!ctx.world().isClientSide && entityHit.getEntity() instanceof LivingEntity target) {
            int duration = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.DURATION));
            if (FrozenSolidMobEffect.freeze(target, duration, ctx.caster())) {
                target.playSound(EBSounds.MISC_FREEZE.get(), 1.0F, ctx.world().random.nextFloat() * 0.4F + 0.8F);
            }
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        Level world = ctx.world();
        if (world.isClientSide || !EntityUtil.canDamageBlocks(ctx.caster(), world)) return true;

        Direction side = blockHit.getDirection();
        BlockPos pos = blockHit.getBlockPos();

        // Stops the ice being placed floating above snow and grass
        if (BlockUtil.canBlockBeReplaced(world, pos)) pos = pos.relative(side.getOpposite());

        if (origin.distanceToSqr(Vec3.atLowerCornerOf(pos)) <= MINIMUM_PLACEMENT_RANGE * MINIMUM_PLACEMENT_RANGE
                || world.getBlockState(pos).is(EBBlocks.DRY_FROSTED_ICE.get())) return true;

        int duration = (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.DURATION));
        pos = pos.relative(side);
        placeIce(world, pos, ctx.caster(), duration);

        // Builds a 2 block high wall if it hits the ground
        if (side == Direction.UP) placeIce(world, pos.relative(side), ctx.caster(), duration);
        return true;
    }

    private static void placeIce(Level world, BlockPos pos, @Nullable LivingEntity caster, int duration) {
        if (!BlockUtil.canBlockBeReplaced(world, pos) || !BlockUtil.canPlaceBlock(caster, world, pos)) return;
        Block ice = EBBlocks.DRY_FROSTED_ICE.get();
        world.setBlockAndUpdate(pos, ice.defaultBlockState());
        world.scheduleTick(pos, ice, duration); // Starts melting once the duration is over
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return true;
    }

    @Override
    protected void playSound(Level world, LivingEntity entity, int castTicks, int duration) {
        this.playSoundLoop(world, entity, castTicks);
    }

    @Override
    protected void playSound(Level world, double x, double y, double z, int ticksInUse, int duration) {
        this.playSoundLoop(world, x, y, z, ticksInUse, duration);
    }

    @Override
    protected void spawnParticle(CastContext ctx, double x, double y, double z, double vx, double vy, double vz) {
        float brightness = ctx.world().random.nextFloat();
        ParticleBuilder.create(EBParticles.SPARKLE).pos(x, y, z).velocity(vx, vy, vz).time(8 + ctx.world().random.nextInt(12))
                .color(0.4f + 0.6f * brightness, 0.6f + 0.4f * brightness, 1).spawn(ctx.world());
        ParticleBuilder.create(EBParticles.SNOW).pos(x, y, z).velocity(vx, vy, vz).time(8 + ctx.world().random.nextInt(12)).spawn(ctx.world());
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.ICE, SpellTypes.UTILITY, SpellAction.POINT, 15, 15, 70)
                .add(DefaultProperties.RANGE, 10F)
                .add(DefaultProperties.DURATION, 600)
                .build();
    }
}
