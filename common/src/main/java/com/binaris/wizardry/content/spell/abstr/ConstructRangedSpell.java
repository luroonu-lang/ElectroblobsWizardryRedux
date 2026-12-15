package com.binaris.wizardry.content.spell.abstr;

import com.binaris.wizardry.api.content.entity.construct.MagicConstructEntity;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.EntityCastContext;
import com.binaris.wizardry.api.content.spell.internal.LocationCastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.api.content.util.RayTracer;
import com.binaris.wizardry.content.spell.DefaultProperties;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/// Extension of [ConstructSpell] that spawns constructs at a distance from the caster using ray casting.
///
/// This spell traces a ray from the caster's position (or from a block face when cast by location) to find the
/// target spawn position. The range of the ray is determined by the [DefaultProperties#RANGE] property and
/// can be modified by range upgrades.
///
/// When cast by a player, the construct is spawned at the point where the player's look direction intersects with
/// a block surface (or at maximum range if no block is hit and [#requiresFloor] is false). When cast by an entity,
/// the construct is spawned at the target entity's position if it is within range and not obstructed by blocks. When cast
/// by location, the construct is spawned along the direction specified by the block face, at the point where the ray
/// intersects with a block surface (or at maximum range if no block is hit).
///
/// You can configure whether the ray casting should detect liquid blocks by calling [#hitLiquids(boolean)],
/// and whether it should ignore uncollidable blocks by calling [#ignoreUncollidables(boolean)].
///
/// You must override the [#properties()] to return an actual instance of [SpellProperties]
/// for this spell or use [Spell#assignProperties(SpellProperties)],
/// otherwise the spell will have no properties and may not function as intended.
///
/// @param <T> The type of [MagicConstructEntity] this spell creates.
public class ConstructRangedSpell<T extends MagicConstructEntity> extends ConstructSpell<T> {
    /// Whether ray casting should detect liquid blocks as solid surfaces. Defaults to false.
    protected boolean hitLiquids = false;
    /// Whether ray casting should ignore uncollidable blocks (e.g., tall grass, flowers). Defaults to false.
    protected boolean ignoreUncollidables = false;

    /// Creates a new ranged construct spell with the specified factory and permanence setting.
    ///
    /// @param constructFactory A function that creates the construct entity given a world
    /// @param permanent        Whether the construct should be permanent (true) or temporary (false)
    public ConstructRangedSpell(Function<Level, T> constructFactory, boolean permanent) {
        super(constructFactory, permanent);
    }

    /// Sets whether ray casting should detect liquid blocks as solid surfaces.
    ///
    /// When set to true, the ray cast will stop when it hits water, lava, or other liquid blocks, and the
    /// construct will be spawned at that position.
    ///
    /// When set to false (default), liquids are treated as air and the ray cast will pass through them.
    ///
    /// @param hitLiquids true to detect liquids, false to ignore them
    /// @return this spell instance for method chaining
    public Spell hitLiquids(boolean hitLiquids) {
        this.hitLiquids = hitLiquids;
        return this;
    }

    /// Sets whether ray casting should ignore uncollidable blocks (e.g., tall grass, flowers, vines).
    ///
    /// When set to true, the ray cast will pass through blocks that don't have collision (like plants and
    /// decorative blocks), only stopping when it hits a solid block.
    ///
    /// When set to false (default), the ray cast will stop at any block, including decorative ones.
    ///
    /// @param ignoreUncollidables true to ignore uncollidable blocks, false to detect them
    /// @return this spell instance for method chaining
    public Spell ignoreUncollidables(boolean ignoreUncollidables) {
        this.ignoreUncollidables = ignoreUncollidables;
        return this;
    }

    /// Moves a construct that rains things down at an angle (like arrow rain and hailstorm) `distance` blocks back
    /// towards the caster, or away from the hit side if there is no caster, and `height` blocks up, so that its area
    /// of effect is centred on the aimed position and above creatures' heads.
    protected static Vec3 offsetRainConstruct(CastContext ctx, Vec3 pos, @Nullable Direction side, double distance, double height) {
        double dx = ctx.caster() != null ? ctx.caster().getX() - pos.x : side != null ? side.getStepX() : 0;
        double dz = ctx.caster() != null ? ctx.caster().getZ() - pos.z : side != null ? side.getStepZ() : 0;
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist != 0) pos = pos.add(dx * distance / dist, 0, dz * distance / dist);
        return pos.add(0, height, 0);
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        double range = ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));
        HitResult rayTrace = RayTracer.standardBlockRayTrace(ctx.world(), ctx.caster(), range, hitLiquids, ignoreUncollidables, false);

        // The ray trace returns a (missed) block hit even when it doesn't hit anything, so check the hit type. Only the
        // server spawns the construct, but the client must still count the cast as a success, like in 1.12.2.
        if (rayTrace instanceof BlockHitResult blockTrace && rayTrace.getType() == HitResult.Type.BLOCK
                && (blockTrace.getDirection() == Direction.UP || !requiresFloor)) {
            if (!ctx.world().isClientSide && !spawnConstruct(ctx, blockTrace.getLocation(), blockTrace.getDirection())) {
                return false;
            }
        } else if (!requiresFloor) {
            if (!ctx.world().isClientSide) {
                Vec3 look = ctx.caster().getLookAngle();
                Vec3 origin = ctx.caster().position().add(0, ctx.caster().getEyeHeight(), 0);
                Vec3 target = origin.add(look.scale(range));

                if (!spawnConstruct(ctx, target, null)) return false;
            }
        } else {
            return false;
        }

        playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
        return true;
    }

    @Override
    public boolean cast(EntityCastContext ctx) {
        double range = ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));
        if (ctx.target() == null || ctx.caster().distanceTo(ctx.target()) > range) return false;

        if (!ctx.world().isClientSide) {
            Vec3 origin = ctx.caster().getEyePosition(1);
            Vec3 targetPos = ctx.target().position();
            // Checks the line of sight to the middle of the target: its feet are right on the floor, which the clip
            // would count as being in the way
            HitResult hit = ctx.world().clip(new ClipContext(origin, ctx.target().getBoundingBox().getCenter(),
                    ClipContext.Block.COLLIDER, hitLiquids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, ctx.caster()));
            if (hit.getType() == HitResult.Type.BLOCK) return false; // Something is in the way

            Direction side = null;
            double y = targetPos.y;

            // If the target is in the air but the construct must be placed on the floor, looks for the floor under it
            if (!ctx.target().onGround() && requiresFloor) {
                Integer floor = BlockUtil.getNearestFloor(ctx.world(), ctx.target().blockPosition(), 3);
                if (floor == null) return false;
                side = Direction.UP;
                y = floor;
            }

            if (!spawnConstruct(ctx, new Vec3(targetPos.x, y, targetPos.z), side)) return false;
        }

        ctx.caster().swing(ctx.hand());
        playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
        return true;
    }

    @Override
    public boolean cast(LocationCastContext ctx) {
        double range = ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));
        Vec3 endpoint = ctx.vec3().add(Vec3.atLowerCornerOf(ctx.direction().getNormal()).scale(range));
        HitResult rayTrace = ctx.world().clip(new ClipContext(ctx.vec3(), endpoint,
                ClipContext.Block.COLLIDER, hitLiquids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, null));

        if (rayTrace instanceof BlockHitResult blockHit && rayTrace.getType() == HitResult.Type.BLOCK
                && (blockHit.getDirection() == Direction.UP || !requiresFloor)) {
            if (!ctx.world().isClientSide && !spawnConstruct(ctx, blockHit.getLocation(), blockHit.getDirection())) {
                return false;
            }
        } else if (!requiresFloor) {
            if (!ctx.world().isClientSide && !spawnConstruct(ctx, endpoint, null)) return false;
        } else {
            return false;
        }

        this.playSound(ctx.world(), ctx.x() - ctx.direction().getStepX(),
                ctx.y() - ctx.direction().getStepY(), ctx.z() - ctx.direction().getStepZ(),
                ctx.castingTicks(), ctx.duration());
        return true;
    }
}
