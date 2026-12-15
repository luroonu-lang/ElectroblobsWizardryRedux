package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.ISpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.SpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.*;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.RayTracer;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Shoots a magical vine that latches onto the block or entity the caster is aiming at. If it hits a block, the caster
/// is reeled towards it; if it hits an entity, the entity is reeled towards the caster. Releasing the use button lets
/// go. With the Enchanted Twine charm (`charm_abseiling`) equipped, sneaking slowly pays out the line instead. The twine
/// can also cast this spell by itself, see `AbseilingCharmEffect`.
///
/// The vine extends at [#EXTENSION_SPEED] blocks per tick, and once attached it can stretch up to [#STRETCH_LIMIT]
/// times the spell's range before breaking.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Grapple extends Spell {
    /// The speed at which the vine extends from the caster, in blocks per tick.
    public static final SpellProperty<Float> EXTENSION_SPEED = SpellProperty.floatProperty("extension_speed", 3.5F);
    /// The speed at which the vine reels in the caster or target, in blocks per tick.
    public static final SpellProperty<Float> REEL_SPEED = SpellProperty.floatProperty("reel_speed", 1F);

    /// What the player's vine is attached to (a block, an entity, or a miss). Cleared as soon as the player stops
    /// casting the spell or the entity it's attached to dies.
    public static final ISpellVar<HitResult> TARGET_KEY = new SpellVar<HitResult>(VarPersistence.NEVER).withTicker(Grapple::update);

    /// The distance from the target position at which the spell will stop reeling in entities.
    private static final double MINIMUM_REEL_DISTANCE = 3;
    /// The acceleration with which the vine reels in the caster or target.
    private static final double REEL_ACCELERATION = 0.3;
    /// The speed at which the caster or target is lowered when the caster is sneaking with the abseiling charm.
    private static final double PAYOUT_SPEED = 0.25;
    /// Once attached, the vine can stretch beyond the maximum range by this factor before breaking.
    private static final double STRETCH_LIMIT = 1.5;
    /// The distance between spawned leaf particles.
    private static final double PARTICLE_SPACING = 1.5;
    /// The maximum jitter (random position offset) for spawned leaf particles.
    private static final double PARTICLE_JITTER = 0.04;
    /// Vertical offset from the caster's eyes to where the vine comes out, same as ray spells.
    private static final double Y_OFFSET = 0.25;

    @Override
    public boolean canCastByEntity() {
        return true;
    }

    @Override
    public boolean canCastByLocation() {
        return true;
    }

    @Override
    public boolean isInstantCast() {
        return false;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level world = ctx.world();
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(caster);
        int ticks = ctx.castingTicks();

        Vec3 origin = caster.getEyePosition(1);
        float extensionSpeed = extensionSpeed(ctx);
        double range = range(ctx);

        HitResult hit = data.getVariable(TARGET_KEY);

        // Initial targeting
        if (hit == null) {
            hit = findTarget(world, caster, origin, caster.getLookAngle(), range);
            data.setVariable(TARGET_KEY, hit);
            caster.swing(ctx.hand());
            // Prevents the sound playing every tick after a missed shot has finished extending
            if (hit.getType() != HitResult.Type.MISS || ticks * extensionSpeed < range) {
                playSound(world, caster.getX(), caster.getY(), caster.getZ(), EBSounds.SPELL_GRAPPLE_SHOOT.get());
            }
        }

        // Entities move, so follow the entity rather than the original hit position
        Vec3 target = hit instanceof EntityHitResult entityHit ? centre(entityHit.getEntity()) : hit.getLocation();

        double distance = origin.distanceTo(target);
        Vec3 direction = target.subtract(origin).normalize();
        double maxLength = range * STRETCH_LIMIT;

        // The vine stretched too far
        if (distance > maxLength) {
            if (world.isClientSide && (ticks - 1) * extensionSpeed < distance) {
                spawnLeafParticles(world, origin.subtract(0, Y_OFFSET, 0), direction, distance);
            }
            data.setVariable(TARGET_KEY, null);
            return false;
        }

        // world.getGameTime() - ticks is constant for the whole cast but different for each cast
        long seed = world.getGameTime() - ticks;

        if (ticks * extensionSpeed < distance) {
            // Extension
            if (world.isClientSide) {
                ParticleBuilder.create(EBParticles.VINE).entity(caster).pos(0, caster.getEyeHeight() - Y_OFFSET, 0)
                        .target(origin.add(direction.scale(ticks * extensionSpeed))).tvel(direction.scale(extensionSpeed))
                        .seed(seed).spawn(world);
            }
            return true;
        }

        // Retraction
        Vec3 velocity = direction.scale(reelSpeed(ctx));
        int retractTime = ticks - (int) (distance / extensionSpeed);
        // The twine pays out the line when equipped, or when it's the item doing the grappling
        boolean payout = caster.isShiftKeyDown() && (ArtifactChannel.isEquipped(caster, EBItems.CHARM_ABSEILING.get())
                || caster.getUseItem().is(EBItems.CHARM_ABSEILING.get()));

        if (hit instanceof BlockHitResult && hit.getType() == HitResult.Type.BLOCK) {
            if (payout) velocity = new Vec3(velocity.x, distance < maxLength - 1 ? -PAYOUT_SPEED : distance - maxLength + 1, velocity.z);

            // Reel the caster towards the block
            Vec3 motion = caster.getDeltaMovement();
            caster.push((velocity.x - motion.x) * REEL_ACCELERATION, (velocity.y - motion.y) * REEL_ACCELERATION,
                    (velocity.z - motion.z) * REEL_ACCELERATION);

            // Reset fall distance while the caster moves upwards
            if (caster.getDeltaMovement().y > 0 && !EBServerConfig.REPLACE_VANILLA_FALL_DAMAGE.get()) {
                caster.fallDistance = 0;
            }

            if (world.isClientSide) {
                ParticleBuilder.create(EBParticles.VINE).entity(caster).pos(0, caster.getEyeHeight() - Y_OFFSET, 0)
                        .target(target).seed(seed).spawn(world);
            }

            if (retractTime == 1) { // Just attached
                playSound(world, caster.getX(), caster.getY(), caster.getZ(), EBSounds.SPELL_GRAPPLE_PULL.get());
                playSound(world, target.x, target.y, target.z, EBSounds.SPELL_GRAPPLE_ATTACH.get());
            }
            return true;
        }

        if (hit instanceof EntityHitResult entityHit) {
            if (payout) velocity = new Vec3(velocity.x, distance < maxLength - 1 ? PAYOUT_SPEED : maxLength - 1 - distance, velocity.z);

            // Reel the entity towards the caster
            Entity entity = entityHit.getEntity();
            if (distance > MINIMUM_REEL_DISTANCE) reel(entity, velocity);

            if (world.isClientSide) {
                ParticleBuilder.create(EBParticles.VINE).entity(caster).pos(0, caster.getEyeHeight() - Y_OFFSET, 0)
                        .target(entity).seed(seed).spawn(world);
            }

            if (retractTime == 1) { // Just attached
                playSound(world, caster.getX(), caster.getY(), caster.getZ(), EBSounds.SPELL_GRAPPLE_PULL.get());
                playSound(world, entity.getX(), entity.getY(), entity.getZ(), EBSounds.SPELL_GRAPPLE_ATTACH.get());
            }
            return true;
        }

        // Missed
        if (world.isClientSide && (ticks - 1) * extensionSpeed < distance) {
            spawnLeafParticles(world, origin.subtract(0, Y_OFFSET, 0), direction, distance);
        }
        data.setVariable(TARGET_KEY, null);
        return false;
    }

    @Override
    public boolean cast(EntityCastContext ctx) {
        LivingEntity caster = ctx.caster();
        LivingEntity target = ctx.target();
        if (target == null) return false;

        Level world = ctx.world();
        int ticks = ctx.castingTicks();
        double range = range(ctx);

        Vec3 origin = caster.getEyePosition(1);
        Vec3 targetVec = centre(target);

        HitResult hit = findTarget(world, caster, origin, targetVec.subtract(origin).normalize(), range);
        // Something was in the way
        if (!(hit instanceof EntityHitResult entityHit) || entityHit.getEntity() != target) return false;

        double distance = origin.distanceTo(targetVec);

        // Can't cast the spell at all if the target is too far away
        if (ticks <= 1 && distance > range) return false;

        return reelTowardsOrigin(world, origin, target, targetVec, ticks, extensionSpeed(ctx), reelSpeed(ctx), range, true);
    }

    @Override
    public boolean cast(LocationCastContext ctx) {
        Vec3 origin = ctx.vec3();
        Vec3 direction = Vec3.atLowerCornerOf(ctx.direction().getNormal());
        double range = range(ctx);

        HitResult result = findTarget(ctx.world(), null, origin, direction, range);
        if (!(result instanceof EntityHitResult entityHit) || !(entityHit.getEntity() instanceof LivingEntity entity)) {
            return false;
        }

        return reelTowardsOrigin(ctx.world(), origin, entity, centre(entity), ctx.castingTicks(), extensionSpeed(ctx),
                reelSpeed(ctx), range, false);
    }

    /// Shared logic for NPC and dispenser casts: extend the vine towards the target, then reel it in.
    private boolean reelTowardsOrigin(Level world, Vec3 origin, Entity entity, Vec3 targetVec, int ticks,
                                      float extensionSpeed, float reelSpeed, double range, boolean targetVelocity) {
        double distance = origin.distanceTo(targetVec);
        Vec3 direction = targetVec.subtract(origin).normalize();

        // The vine stretched too far
        if (distance > range * STRETCH_LIMIT) {
            if (world.isClientSide && (ticks - 1) * extensionSpeed < distance) {
                spawnLeafParticles(world, origin.subtract(0, Y_OFFSET, 0), direction, distance);
            }
            return false;
        }

        Vec3 hookPosition;

        if (ticks * extensionSpeed < distance) {
            // Extension
            hookPosition = origin.add(direction.scale(ticks * extensionSpeed));
        } else {
            // Retraction
            if (distance > MINIMUM_REEL_DISTANCE) reel(entity, direction.scale(reelSpeed));
            hookPosition = targetVec;
        }

        if (world.isClientSide) {
            ParticleBuilder builder = ParticleBuilder.create(EBParticles.VINE).pos(origin).target(hookPosition)
                    .seed(world.getGameTime() - ticks);
            if (targetVelocity) builder.tvel(direction.scale(extensionSpeed));
            builder.spawn(world);
        }

        return true;
    }

    @Override
    public void endCast(CastContext ctx) {
        Level world = ctx.world();
        LivingEntity caster = ctx.caster();
        int duration = ctx.castingTicks();

        Vec3 origin = null;
        Vec3 direction = null;
        Vec3 target = null;

        if (caster != null) {
            origin = caster.getEyePosition(1);

            if (caster instanceof Player player) {
                SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
                HitResult hit = data.getVariable(TARGET_KEY);
                if (hit != null) target = hit.getLocation();
                data.setVariable(TARGET_KEY, null);
            } else if (caster instanceof Mob mob && mob.getTarget() != null) {
                target = centre(mob.getTarget());
            }

            if (target != null) direction = target.subtract(origin).normalize();

            playSound(world, caster.getX(), caster.getY(), caster.getZ(), EBSounds.SPELL_GRAPPLE_RELEASE.get());

        } else if (ctx instanceof LocationCastContext location) {
            origin = location.vec3();
            direction = Vec3.atLowerCornerOf(location.direction().getNormal());
            target = findTarget(world, null, origin, direction, range(ctx)).getLocation();

            playSound(world, origin.x, origin.y, origin.z, EBSounds.SPELL_GRAPPLE_RELEASE.get());
        }

        if (world.isClientSide && origin != null && direction != null && target != null) {
            double distance = Math.min(target.subtract(origin).length(), duration * extensionSpeed(ctx));
            spawnLeafParticles(world, origin, direction, distance);
        }
    }

    /// Pulls the entity towards the origin of the vine. `velocity` points from the origin to the entity.
    private static void reel(Entity entity, Vec3 velocity) {
        Vec3 motion = entity.getDeltaMovement();
        entity.push((-velocity.x - motion.x) * REEL_ACCELERATION, (-velocity.y - motion.y) * REEL_ACCELERATION,
                (-velocity.z - motion.z) * REEL_ACCELERATION);
        // Player motion is handled on that player's client, so the server has to send it the new velocity
        if (entity instanceof ServerPlayer) entity.hurtMarked = true;
    }

    private void spawnLeafParticles(Level world, Vec3 origin, Vec3 direction, double distance) {
        for (double d = PARTICLE_SPACING; d <= distance; d += PARTICLE_SPACING) {
            double x = origin.x + d * direction.x;
            double y = origin.y + d * direction.y;
            double z = origin.z + d * direction.z;
            ParticleBuilder.create(EBParticles.LEAF, world.random, x, y, z, PARTICLE_JITTER, true)
                    .time(25 + world.random.nextInt(5)).spawn(world);
        }
    }

    /// Ray traces for something to grapple. Non-solid blocks and entities that can't be pushed count as misses.
    private HitResult findTarget(Level world, @Nullable LivingEntity caster, Vec3 origin, Vec3 direction, double range) {
        Vec3 endpoint = origin.add(direction.scale(range));

        HitResult result = RayTracer.rayTrace(world, caster, origin, endpoint, 0, false, Entity.class,
                RayTracer.ignoreEntityFilter(caster));

        if (result.getType() == HitResult.Type.MISS || result instanceof BlockHitResult blockHit
                && !world.getBlockState(blockHit.getBlockPos()).isSolid()) {
            return BlockHitResult.miss(endpoint, Direction.DOWN, BlockPos.containing(endpoint));
        }

        if (result instanceof EntityHitResult entityHit && !entityHit.getEntity().isPushable()) {
            // The endpoint is where the entity is rather than the end of the range
            return BlockHitResult.miss(entityHit.getLocation(), Direction.DOWN, BlockPos.containing(endpoint));
        }

        return result;
    }

    private static HitResult update(Player player, HitResult target) {
        if (target != null && (!EntityUtil.isCasting(player, Spells.GRAPPLE)
                || target instanceof EntityHitResult entityHit && !entityHit.getEntity().isAlive())) {
            return null;
        }
        return target;
    }

    private void playSound(Level world, double x, double y, double z, SoundEvent sound) {
        if (world.isClientSide) return;
        world.playSound(null, x, y, z, sound, SoundSource.PLAYERS, getVolume(),
                getPitch() + getPitchVariation() * (world.random.nextFloat() - 0.5f));
    }

    private static Vec3 centre(Entity entity) {
        return entity.position().add(0, entity.getBbHeight() / 2, 0);
    }

    private float extensionSpeed(CastContext ctx) {
        return ctx.modifiers().get(SpellModifiers.POTENCY, property(EXTENSION_SPEED));
    }

    private float reelSpeed(CastContext ctx) {
        return ctx.modifiers().get(SpellModifiers.POTENCY, property(REEL_SPEED));
    }

    private double range(CastContext ctx) {
        return ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.EARTH, SpellTypes.UTILITY, SpellAction.GRAPPLE, 5, 0, 0)
                .add(DefaultProperties.RANGE, 20F)
                .add(EXTENSION_SPEED, 3.5F)
                .add(REEL_SPEED, 1F)
                .build();
    }
}
