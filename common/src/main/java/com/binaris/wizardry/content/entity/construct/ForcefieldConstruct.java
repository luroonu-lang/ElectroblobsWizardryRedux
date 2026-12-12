package com.binaris.wizardry.content.entity.construct;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.entity.construct.ScaledConstructEntity;
import com.binaris.wizardry.api.content.event.EBLivingHurtEvent;
import com.binaris.wizardry.api.content.event.EBPlayerInteractEntityEvent;
import com.binaris.wizardry.api.content.event.EBPlayerUseBlockEvent;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.ClientSpellSoundManager;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBEntities;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/// A sphere of force centred on its position that nothing hostile can get through. Non-allied living entities are
/// pushed out of it, and projectiles and other entities bounce off its surface. Attacks and interactions across the
/// boundary are cancelled.
///
/// The radius is half of the entity's width, so it follows the blast modifier through [ScaledConstructEntity]. The
/// bounding box is only used for that: the sphere itself is centred on [#position()], not on the box.
///
/// The ring of the defender lets the caster's projectiles through, and the ring of interdiction hurts enemies that
/// touch the forcefield. Explosions are not blocked: 1.12 did it with the Forge explosion event, which has no
/// equivalent on both loaders here.
public class ForcefieldConstruct extends ScaledConstructEntity {
    /// Extra radius to search around the forcefield for incoming entities. Anything faster than this per tick could
    /// get through.
    private static final double SEARCH_BORDER_SIZE = 4;
    private static final double BOUNCINESS = 0.2;
    /// How far around a position to look for forcefields that may contain it.
    private static final double SEARCH_RADIUS = 20;

    public ForcefieldConstruct(EntityType<?> type, Level world) {
        super(type, world);
        float radius = Spells.FORCEFIELD.property(DefaultProperties.EFFECT_RADIUS);
        this.setBaseSize(radius * 2, radius * 2);
        this.noCulling = true;
    }

    public ForcefieldConstruct(Level world) {
        this(EBEntities.FORCEFIELD.get(), world);
    }

    public float getRadius() {
        return getBbWidth() / 2;
    }

    @Override
    public void tick() {
        super.tick();

        if (tickCount == 1 && level().isClientSide) {
            ClientSpellSoundManager.playMovingSound(this, EBSounds.ENTITY_FORCEFIELD_AMBIENT.get(), SoundSource.PLAYERS, 0.5f, 1, true);
        }

        float radius = getRadius();
        Vec3 centre = position();

        // Searches for every entity near the forcefield and works out where it will be next tick. If it will cross
        // the surface, it is moved back and bounced off, with impact particles and a sound where it hit.
        List<Entity> targets = EntityUtil.getEntitiesWithinRadius(radius + SEARCH_BORDER_SIZE, getX(), getY(), getZ(), level(), Entity.class);
        targets.remove(this);
        targets.removeIf(t -> t instanceof ExperienceOrb || t instanceof ForcefieldConstruct);

        LivingEntity caster = getCaster();
        boolean defender = caster instanceof Player player && ArtifactChannel.isEquipped(player, EBItems.RING_DEFENDER.get());
        boolean interdiction = caster instanceof Player player && ArtifactChannel.isEquipped(player, EBItems.RING_INTERDICTION.get());

        // The ring of the defender lets the caster and their allies shoot out of their own forcefield
        if (defender) {
            targets.removeIf(t -> t instanceof Projectile projectile && !isValidTarget(projectile.getOwner()));
        }

        for (Entity target : targets) {
            if (!isValidTarget(target)) continue;

            Vec3 currentPos = closestVertex(target.getBoundingBox(), centre);
            double currentDistance = target.position().distanceTo(centre);
            // Assumes the same vertex stays closest, or the velocity would be wrong
            Vec3 nextTickPos = currentPos.add(target.getDeltaMovement());
            double nextTickDistance = nextTickPos.distanceTo(centre);

            boolean living = isLiving(target);
            boolean crossing;

            if (living) {
                // Non-allied living entities shouldn't be inside at all
                crossing = nextTickDistance <= radius;
            } else {
                // Other entities bounce off if they hit the surface next tick, from the outside or from the inside
                crossing = (currentDistance > radius && nextTickDistance <= radius)
                        || (currentDistance < radius && nextTickDistance >= radius);
            }

            if (!crossing) continue;

            Vec3 relativePos = currentPos.subtract(centre);

            if (!level().isClientSide) {
                if (interdiction && living) {
                    target.hurt(MagicDamageSource.causeIndirectMagicDamage(this, caster, EBDamageSources.SORCERY), 1);
                }

                double nudge = contains(target) ? -0.1 : 0.1;
                if (living) nudge = 0.25;
                Vec3 extra = relativePos.normalize().scale(nudge);

                Vec3 motion = target.getDeltaMovement().scale(-BOUNCINESS).add(extra);
                // Stops the forcefield bouncing things into the floor
                if (target.onGround() && motion.y < 0) motion = new Vec3(motion.x, 0.1, motion.z);
                target.setDeltaMovement(motion);
                // Player movement is handled by their client, this sends them the new velocity
                target.hurtMarked = true;

                if (!(target instanceof Player)) {
                    // How far the target needs to move towards the centre (negative means away from it)
                    double towardsCentre = -(relativePos.length() - radius) - (radius - nextTickDistance);
                    Vec3 newPos = target.position().add(relativePos.normalize().scale(towardsCentre));
                    target.setPos(newPos);
                }

                level().playSound(null, target.getX(), target.getY(), target.getZ(), EBSounds.ENTITY_FORCEFIELD_DEFLECT.get(),
                        SoundSource.PLAYERS, 0.3f, 1.3f);

                // Each hit weakens the forcefield a little
                if (tickCount % 5 == 0 && lifetime > 0) setLifetime((int) (lifetime * 0.99));

            } else {
                // Allied players inside aren't synced like minions are, so this avoids spamming the effect for them
                if (target instanceof Player && target.position().distanceTo(centre) < radius) continue;
                spawnImpactParticles(relativePos, radius);
            }
        }
    }

    private void spawnImpactParticles(Vec3 relativePos, float radius) {
        Vec3 impact = relativePos.normalize().scale(radius);

        float yaw = (float) Math.atan2(impact.x, -impact.z);
        float pitch = (float) Math.asin(Mth.clamp(impact.y / radius, -1, 1));

        ParticleBuilder.create(EBParticles.FLASH).pos(position().add(impact)).time(6)
                .face(yaw * Mth.RAD_TO_DEG, pitch * Mth.RAD_TO_DEG).color(0.9f, 0.95f, 1).spawn(level());

        for (int i = 0; i < 12; i++) {
            float yaw1 = yaw + 0.3f * (random.nextFloat() - 0.5f) - (float) Math.PI / 2;
            float pitch1 = pitch + 0.3f * (random.nextFloat() - 0.5f);
            float brightness = random.nextFloat();
            double r = radius + 0.05;

            double x = getX() + r * Mth.cos(yaw1) * Mth.cos(pitch1);
            double y = getY() + r * Mth.sin(pitch1);
            double z = getZ() + r * Mth.sin(yaw1) * Mth.cos(pitch1);

            ParticleBuilder.create(EBParticles.DUST).pos(x, y, z).time(6 + random.nextInt(6))
                    .face(yaw1 * Mth.RAD_TO_DEG + 90, pitch1 * Mth.RAD_TO_DEG).scale(1.5f)
                    .color(0.7f + 0.3f * brightness, 0.85f + 0.15f * brightness, 1).spawn(level());
        }
    }

    private static boolean isLiving(Entity entity) {
        return entity instanceof LivingEntity && !(entity instanceof ArmorStand);
    }

    private static Vec3[] vertices(AABB box) {
        return new Vec3[]{
                new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.maxX, box.minY, box.minZ),
                new Vec3(box.minX, box.maxY, box.minZ), new Vec3(box.maxX, box.maxY, box.minZ),
                new Vec3(box.minX, box.minY, box.maxZ), new Vec3(box.maxX, box.minY, box.maxZ),
                new Vec3(box.minX, box.maxY, box.maxZ), new Vec3(box.maxX, box.maxY, box.maxZ)
        };
    }

    private static Vec3 closestVertex(AABB box, Vec3 point) {
        Vec3 closest = null;
        double best = Double.MAX_VALUE;
        for (Vec3 v : vertices(box)) {
            double d = v.distanceToSqr(point);
            if (d < best) {
                best = d;
                closest = v;
            }
        }
        return closest;
    }

    /// Whether the given point is inside this forcefield; the surface counts as outside.
    public boolean contains(Vec3 vec) {
        return vec.distanceTo(position()) < getRadius();
    }

    /// Whether the given box is completely inside this forcefield; the surface counts as outside.
    public boolean contains(AABB box) {
        for (Vec3 v : vertices(box)) {
            if (!contains(v)) return false;
        }
        return true;
    }

    /// Whether the given entity is completely inside this forcefield; the surface counts as outside.
    public boolean contains(Entity entity) {
        return contains(entity.getBoundingBox());
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    // ===== Blocking things across the boundary =====

    @Nullable
    private static ForcefieldConstruct getSurroundingForcefield(Level level, Vec3 vec) {
        List<ForcefieldConstruct> forcefields = EntityUtil.getEntitiesWithinRadius(SEARCH_RADIUS, vec.x, vec.y, vec.z, level, ForcefieldConstruct.class);
        forcefields.removeIf(f -> !f.contains(vec));
        return forcefields.stream().min(Comparator.comparingDouble(f -> vec.distanceToSqr(f.position()))).orElse(null);
    }

    @Nullable
    private static ForcefieldConstruct getSurroundingForcefield(Entity entity) {
        Vec3 vec = entity.position();
        List<ForcefieldConstruct> forcefields = EntityUtil.getEntitiesWithinRadius(SEARCH_RADIUS, vec.x, vec.y, vec.z, entity.level(), ForcefieldConstruct.class);
        forcefields.removeIf(f -> !f.contains(entity.getBoundingBox()));
        return forcefields.stream().min(Comparator.comparingDouble(f -> vec.distanceToSqr(f.position()))).orElse(null);
    }

    /// Cancels damage dealt across a forcefield boundary. This is a failsafe for anything that gets past the bounce
    /// in [#tick()], and stops melee attacks through the surface.
    public static void onLivingHurt(EBLivingHurtEvent event) {
        DamageSource source = event.getSource();
        Entity attacker = source.getEntity();
        LivingEntity victim = event.getDamagedEntity();

        if (attacker == null || victim == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        // Damage from a forcefield itself (ring of interdiction) is fine
        if (source.getDirectEntity() instanceof ForcefieldConstruct) return;
        // Players wearing a ring of the defender can shoot as normal
        if (attacker instanceof Player player && source.is(DamageTypeTags.IS_PROJECTILE)
                && ArtifactChannel.isEquipped(player, EBItems.RING_DEFENDER.get())) return;

        // False if both are outside every forcefield or both are inside the same one
        if (getSurroundingForcefield(victim) != getSurroundingForcefield(attacker)) {
            event.setCanceled(true);
        }
    }

    /// Stops players interacting with entities across a forcefield boundary.
    public static void onPlayerInteractEntity(EBPlayerInteractEntityEvent event) {
        Entity target = event.getTarget();
        if (getSurroundingForcefield(target.level(), target.getBoundingBox().getCenter())
                != getSurroundingForcefield(event.getPlayer().level(), event.getPlayer().position())) {
            event.setCanceled(true);
        }
    }

    /// Stops players using blocks across a forcefield boundary. Like in 1.12, the centre of the block is used.
    public static void onPlayerUseBlock(EBPlayerUseBlockEvent event) {
        if (getSurroundingForcefield(event.getLevel(), Vec3.atCenterOf(event.getPos()))
                != getSurroundingForcefield(event.getLevel(), event.getPlayer().position())) {
            event.setCanceled(true);
        }
    }
}
