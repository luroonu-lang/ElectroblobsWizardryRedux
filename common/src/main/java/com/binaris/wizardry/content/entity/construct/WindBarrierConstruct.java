package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.construct.MagicConstructEntity;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/// A wall of compressed air, [#WIDTH] wide and [#HEIGHT] high, standing upright in front of whoever cast it. The
/// position is the bottom centre of the wall and the yaw is the way it faces, out from the caster's side.
///
/// Projectiles that hit the front of the wall bounce back off it, reflected about the wall like light off a mirror,
/// and become the caster's. Enemies walking into it are pushed gently back out. The caster's and their allies'
/// projectiles go straight through, and so does anything leaving from the caster's side.
///
/// Like [ForcefieldConstruct], it works out where each entity nearby will be next tick and acts before it crosses.
public class WindBarrierConstruct extends MagicConstructEntity {
    public static final float WIDTH = 4.0F;
    public static final float HEIGHT = 3.0F;
    /// Half the thickness of the wall: anything this close to its plane is touching it.
    private static final double HALF_THICKNESS = 0.5;
    /// Extra distance to search around the wall for incoming entities. Anything faster than this per tick could get
    /// through.
    private static final double SEARCH_BORDER = 4;
    /// Share of their speed that projectiles keep when they bounce off.
    private static final double BOUNCINESS = 0.8;
    /// Speed at which creatures are pushed back out of the wall.
    private static final double PUSH_SPEED = 0.3;

    public WindBarrierConstruct(EntityType<?> type, Level world) {
        super(type, world);
        this.noCulling = true;
    }

    public WindBarrierConstruct(Level world) {
        this(EBEntities.WIND_BARRIER.get(), world);
    }

    /// The horizontal unit vector the wall faces, away from the caster's side.
    public Vec3 getFacing() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 facing = getFacing();
        // Horizontal unit vector along the wall
        Vec3 along = new Vec3(-facing.z, 0, facing.x);

        if (level().isClientSide) {
            spawnWallParticles(facing, along);
            return;
        }

        LivingEntity caster = getCaster();

        for (Entity target : level().getEntities(this, getBoundingBox().inflate(SEARCH_BORDER))) {
            if (target instanceof Projectile projectile) {
                deflect(projectile, caster, facing, along);
            } else if (target instanceof LivingEntity living && !(living instanceof ArmorStand) && isValidTarget(living)) {
                repel(living, facing, along);
            }
        }
    }

    /// Bounces an enemy projectile back off the front of the wall.
    private void deflect(Projectile projectile, @Nullable LivingEntity caster, Vec3 facing, Vec3 along) {
        Entity owner = projectile.getOwner();
        if (owner != null && !isValidTarget(owner)) return; // The caster's and their allies' projectiles go through

        Vec3 centre = projectile.getBoundingBox().getCenter();
        Vec3 motion = projectile.getDeltaMovement();
        double distance = distanceInFront(centre, facing);
        double approach = motion.dot(facing);

        // Only from the front, and only if it's touching the wall or will be by next tick
        if (approach >= 0 || distance <= -HALF_THICKNESS || distance + approach >= HALF_THICKNESS) return;
        if (!withinExtent(centre, along, projectile.getBbWidth() / 2)) return;

        projectile.setDeltaMovement(reflect(motion, facing).scale(BOUNCINESS));
        // Fireballs keep accelerating the way they were going unless their acceleration is turned round as well
        if (projectile instanceof AbstractHurtingProjectile fireball) {
            Vec3 power = reflect(new Vec3(fireball.xPower, fireball.yPower, fireball.zPower), facing);
            fireball.xPower = power.x;
            fireball.yPower = power.y;
            fireball.zPower = power.z;
        }

        // Moves it back out in front, in case it was already inside the wall
        if (distance < HALF_THICKNESS) projectile.setPos(projectile.position().add(facing.scale(HALF_THICKNESS - distance)));
        if (caster != null) projectile.setOwner(caster);
        // Sends the new velocity to clients
        projectile.hurtMarked = true;

        level().playSound(null, centre.x, centre.y, centre.z, EBSounds.ENTITY_WIND_BARRIER_DEFLECT.get(), SoundSource.PLAYERS,
                0.6f, 1.1f + random.nextFloat() * 0.3f);
        ((ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, centre.x, centre.y, centre.z, 6, 0.15, 0.15, 0.15, 0.05);
    }

    /// Pushes an enemy creature gently back out of the front of the wall.
    private void repel(LivingEntity target, Vec3 facing, Vec3 along) {
        Vec3 centre = target.getBoundingBox().getCenter();
        double halfWidth = target.getBbWidth() / 2;
        double distance = distanceInFront(centre, facing);
        Vec3 motion = target.getDeltaMovement();

        // From the front, measured to the side of its bounding box nearest the wall
        if (distance <= -HALF_THICKNESS || distance - halfWidth + Math.min(motion.dot(facing), 0) >= HALF_THICKNESS) return;
        if (!withinExtent(centre, along, Math.max(halfWidth, target.getBbHeight() / 2))) return;

        // Takes away the part of its movement going into the wall and replaces it with a push outwards
        double inwards = Math.min(motion.dot(facing), 0);
        motion = motion.subtract(facing.scale(inwards)).add(facing.scale(PUSH_SPEED));
        if (target.onGround() && motion.y < 0.1) motion = new Vec3(motion.x, 0.1, motion.z);
        target.setDeltaMovement(motion);
        // Player movement is handled by their client, this sends them the new velocity
        target.hurtMarked = true;

        if (tickCount % 5 == 0) {
            ((ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, centre.x, centre.y, centre.z, 3, 0.2, 0.3, 0.2, 0.02);
        }
    }

    /// Signed distance from the plane of the wall, positive in front of it.
    private double distanceInFront(Vec3 point, Vec3 facing) {
        return point.subtract(position()).dot(facing);
    }

    /// Whether the point is within the width and height of the wall, give or take the given margin.
    private boolean withinExtent(Vec3 point, Vec3 along, double margin) {
        Vec3 relative = point.subtract(position());
        return Math.abs(relative.dot(along)) <= WIDTH / 2 + margin && relative.y >= -margin && relative.y <= HEIGHT + margin;
    }

    /// Reflects the vector about the plane with the given unit normal.
    private static Vec3 reflect(Vec3 vector, Vec3 normal) {
        return vector.subtract(normal.scale(2 * vector.dot(normal)));
    }

    /// Three strands of white air that spiral along the wall, with a few wisps blowing across it.
    private void spawnWallParticles(Vec3 facing, Vec3 along) {
        for (int strand = 0; strand < 3; strand++) {
            double angle = tickCount * 0.35 + strand * Math.PI * 2 / 3;
            double sideways = (tickCount * 0.15 + strand * WIDTH / 3) % WIDTH - WIDTH / 2;
            double height = HEIGHT / 2 + Math.sin(angle) * (HEIGHT / 2 - 0.2);
            Vec3 pos = position().add(along.scale(sideways)).add(facing.scale(Math.cos(angle) * 0.3)).add(0, height, 0);

            ParticleBuilder.create(EBParticles.SPARKLE).pos(pos).velocity(along.scale(0.05)).time(12)
                    .color(1, 1, 1).spawn(level());
        }

        if (random.nextBoolean()) {
            Vec3 pos = position().add(along.scale((random.nextDouble() - 0.5) * WIDTH)).add(0, random.nextDouble() * HEIGHT, 0);
            float brightness = 0.85f + random.nextFloat() * 0.15f;
            ParticleBuilder.create(EBParticles.DUST).pos(pos).velocity(along.scale(random.nextBoolean() ? 0.08 : -0.08))
                    .time(10 + random.nextInt(6)).color(brightness, brightness, 1).spawn(level());
        }
    }
}
