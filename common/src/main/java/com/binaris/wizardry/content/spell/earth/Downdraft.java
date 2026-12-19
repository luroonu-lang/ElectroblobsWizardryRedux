package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.data.ISpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.SpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Cast in mid-air with at least [#MIN_HEIGHT] blocks of air below, it slams the caster into the ground. On landing,
/// creatures within [DefaultProperties#EFFECT_RADIUS] take [DefaultProperties#DAMAGE] plus [#DAMAGE_PER_BLOCK] for every
/// block fallen, up to [#MAX_DAMAGE], and are knocked away. The caster takes no fall damage from the slam.
///
/// The extra damage needs height, so it rewards setting it up (with [Updraft], [WindCharge] or a cliff), and the cap
/// keeps a slam from the sky from one-shotting everything below.
public class Downdraft extends Spell {
    public static final SpellProperty<Integer> MIN_HEIGHT = SpellProperty.intProperty("min_height", 3);
    public static final SpellProperty<Float> DAMAGE_PER_BLOCK = SpellProperty.floatProperty("damage_per_block", 0.5F);
    public static final SpellProperty<Float> MAX_DAMAGE = SpellProperty.floatProperty("max_damage", 10F);

    /// Downward speed of the slam, in blocks per tick.
    private static final double SLAM_SPEED = 1.5;
    /// The slam gives up after this many ticks without landing (on a slime block or in a bottomless void, for example).
    private static final int MAX_SLAM_TICKS = 60;

    public static final ISpellVar<Integer> SLAM_TIME = new SpellVar<Integer>(VarPersistence.NEVER).withTicker(Downdraft::update);
    private static final ISpellVar<Double> SLAM_START_Y = new SpellVar<>(VarPersistence.NEVER);
    private static final ISpellVar<SpellModifiers> SLAM_MODIFIERS = new SpellVar<>(VarPersistence.NEVER);

    private static Integer update(Player player, Integer time) {
        if (time == null || time <= 0) return 0;
        if (player.isInWater() || player.isInLava()) return 0;

        // No fall damage from the slam itself: the fall distance never builds up while slamming
        player.resetFallDistance();

        if (player.onGround()) {
            if (!player.level().isClientSide) impact(player);
            return 0;
        }

        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x * 0.5, Math.min(motion.y, -SLAM_SPEED), motion.z * 0.5);
        if (player.level().isClientSide) {
            player.level().addParticle(ParticleTypes.CLOUD, player.getX(), player.getY() + 1, player.getZ(), 0, 0.3, 0);
        } else {
            player.hurtMarked = true;
        }
        return time - 1;
    }

    private static void impact(Player player) {
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        Double startY = data.getVariable(SLAM_START_Y);
        SpellModifiers modifiers = data.getVariable(SLAM_MODIFIERS);
        if (modifiers == null) modifiers = new SpellModifiers();

        double fallen = startY == null ? 0 : Math.max(0, startY - player.getY());
        float damage = Math.min(Spells.DOWNDRAFT.property(DefaultProperties.DAMAGE)
                + Spells.DOWNDRAFT.property(DAMAGE_PER_BLOCK) * (float) fallen, Spells.DOWNDRAFT.property(MAX_DAMAGE));
        damage *= modifiers.getFactor(SpellModifiers.POTENCY);
        double radius = Spells.DOWNDRAFT.property(DefaultProperties.EFFECT_RADIUS) * modifiers.getFactor(SpellModifiers.BLAST);

        for (LivingEntity target : EntityUtil.getLivingWithinRadius(radius, player.getX(), player.getY(), player.getZ(), player.level())) {
            if (target == player || !AllyDesignation.isValidTarget(player, target)) continue;
            target.hurt(MagicDamageSource.causeDirectMagicDamage(player, EBDamageSources.BLAST), damage);
            // knockback() pushes away from the given direction
            target.knockback(1.0, player.getX() - target.getX(), player.getZ() - target.getZ());
            target.setDeltaMovement(target.getDeltaMovement().add(0, 0.3, 0));
            target.hurtMarked = true;
        }

        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY(), player.getZ(), 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 30, radius / 2, 0.1, radius / 2, 0.05);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), EBSounds.ENTITY_DOWNDRAFT_IMPACT.get(),
                SoundSource.PLAYERS, 1, 0.8f + player.getRandom().nextFloat() * 0.2f);
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        if (caster.onGround() || caster.isInWater() || caster.isPassenger()) return false;

        // Needs some air below, or it would just be a free knockback when standing on a block
        Vec3 feet = caster.position();
        HitResult ground = ctx.world().clip(new ClipContext(feet, feet.subtract(0, property(MIN_HEIGHT), 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
        if (ground.getType() != HitResult.Type.MISS) return false;

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(caster);
        data.setVariable(SLAM_TIME, MAX_SLAM_TICKS);
        data.setVariable(SLAM_START_Y, caster.getY());
        data.setVariable(SLAM_MODIFIERS, ctx.modifiers());
        caster.setDeltaMovement(0, -SLAM_SPEED, 0);

        this.playSound(ctx.world(), caster, ctx.castingTicks(), -1);
        return true;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.EARTH, SpellTypes.ATTACK, SpellAction.POINT_DOWN, 35, 0, 100)
                .add(MIN_HEIGHT)
                .add(DefaultProperties.DAMAGE, 4F)
                .add(DAMAGE_PER_BLOCK)
                .add(MAX_DAMAGE)
                .add(DefaultProperties.EFFECT_RADIUS, 3)
                .build();
    }
}
