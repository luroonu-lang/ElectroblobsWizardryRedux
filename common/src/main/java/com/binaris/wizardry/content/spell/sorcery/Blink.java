package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.EntityCastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.RayTracer;
import com.binaris.wizardry.api.content.util.VecUtils;
import com.binaris.wizardry.client.ScreenOverlays;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Teleports the caster to the block they're looking at. With the mount teleporting charm, the caster's mount is
/// teleported too (boats land on the water surface). NPCs use it to teleport to a random spot around their target.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Blink extends Spell {

    @Override
    public boolean canCastByEntity() {
        return true;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level world = ctx.world();

        boolean teleportMount = caster.isPassenger() && ArtifactChannel.isEquipped(caster, EBItems.CHARM_MOUNT_TELEPORTING.get());
        boolean hitLiquids = teleportMount && caster.getVehicle() instanceof Boat; // Boats teleport to the surface

        double range = ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));
        HitResult rayTrace = RayTracer.standardBlockRayTrace(world, caster, range, hitLiquids, !hitLiquids, false);

        if (world.isClientSide) spawnPortalParticles(world, caster, 2);

        if (rayTrace instanceof BlockHitResult blockHit && rayTrace.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos().relative(blockHit.getDirection());
            Entity toTeleport = teleportMount ? caster.getVehicle() : caster;
            Vec3 vec = EntityUtil.findSpaceForTeleport(toTeleport, VecUtils.getFaceCentre(pos, Direction.DOWN), teleportMount);

            if (vec != null) {
                // Played before and after so it's heard at both positions
                this.playSound(world, caster, ctx.castingTicks(), -1);
                if (!teleportMount && caster.isPassenger()) caster.stopRiding();
                if (!world.isClientSide) toTeleport.teleportTo(vec.x, vec.y, vec.z);
                else ScreenOverlays.playBlinkEffect(caster);
                this.playSound(world, caster, ctx.castingTicks(), -1);
                return true;
            }
        }

        return false;
    }

    @Override
    public boolean cast(EntityCastContext ctx) {
        LivingEntity caster = ctx.caster();
        LivingEntity target = ctx.target();
        if (target == null) return false;
        Level world = ctx.world();

        float angle = (float) (Math.atan2(target.getZ() - caster.getZ(), target.getX() - caster.getX())
                + world.random.nextDouble() * Math.PI);
        double radius = caster.distanceTo(target) + world.random.nextDouble() * 3.0d;

        int x = Mth.floor(target.getX() + Mth.sin(angle) * radius);
        int z = Mth.floor(target.getZ() - Mth.cos(angle) * radius);
        // 1.12 searched the caster's own column and used that height at (x, z), which could leave it in mid-air
        Integer y = BlockUtil.getNearestFloor(world, new BlockPos(x, caster.getBlockY(), z), (int) radius);

        if (world.isClientSide) spawnPortalParticles(world, caster, caster.getBbHeight());

        if (y == null) return false;

        if (!world.getBlockState(new BlockPos(x, y, z)).blocksMotion()) y--;

        if (world.getBlockState(new BlockPos(x, y + 1, z)).blocksMotion()
                || world.getBlockState(new BlockPos(x, y + 2, z)).blocksMotion()) {
            return false;
        }

        this.playSound(world, caster, ctx.castingTicks(), -1);
        if (!world.isClientSide) caster.teleportTo(x + 0.5, y + 1, z + 0.5);
        this.playSound(world, caster, ctx.castingTicks(), -1);
        caster.swing(ctx.hand());
        return true;
    }

    private static void spawnPortalParticles(Level world, Entity caster, float height) {
        for (int i = 0; i < 10; i++) {
            // For portal particles, the velocity is the offset where they start, then they drift to the position given
            world.addParticle(ParticleTypes.PORTAL, caster.getX(), caster.getY() + height * world.random.nextFloat(),
                    caster.getZ(), world.random.nextDouble() - 0.5, world.random.nextDouble() - 0.5,
                    world.random.nextDouble() - 0.5);
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT, 15, 0, 25)
                .add(DefaultProperties.RANGE, 25F)
                .build();
    }
}
