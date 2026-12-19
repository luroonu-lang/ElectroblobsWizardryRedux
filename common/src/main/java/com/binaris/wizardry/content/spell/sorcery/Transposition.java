package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// With a clap, the caster and the creature they're aiming at swap places. Both keep the way they're facing, stop
/// moving and have their fall distance reset.
///
/// Like [AerialPrison], it can't move creatures that can't be moved (players wearing the amulet of anchoring, or other
/// players when the server doesn't let players move each other), and it can't move bosses. It fails, costing nothing,
/// if either of them wouldn't fit where the other one is.
public class Transposition extends RaySpell {
    public Transposition() {
        this.soundValues(1, 1, 0.1f);
    }

    @Override
    public boolean canCastByEntity() {
        return false;
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof LivingEntity target) || ctx.caster() == null) return false;
        LivingEntity caster = ctx.caster();
        Level level = ctx.world();

        // Bosses can't change dimension either, the same check possession uses
        if (!target.canChangeDimensions() || !EntityUtil.canEntityBeMoved(caster, target)) {
            if (!level.isClientSide && caster instanceof Player player) {
                player.displayClientMessage(Component.translatable("spell.resist", target.getName(), this.getDescriptionFormatted()), true);
            }
            return false;
        }

        Vec3 casterPos = caster.position();
        Vec3 targetPos = target.position();
        if (!EntityUtil.fitsBetweenBlocks(level, caster, caster.getBoundingBox().move(targetPos.subtract(casterPos)))
                || !EntityUtil.fitsBetweenBlocks(level, target, target.getBoundingBox().move(casterPos.subtract(targetPos)))) {
            return false;
        }

        if (level.isClientSide) {
            spawnParticles(level, casterPos);
            spawnParticles(level, targetPos);
            return true;
        }

        if (caster.isPassenger()) caster.stopRiding();
        if (target.isPassenger()) target.stopRiding();
        target.ejectPassengers();

        caster.teleportTo(targetPos.x, targetPos.y, targetPos.z);
        target.teleportTo(casterPos.x, casterPos.y, casterPos.z);
        for (LivingEntity entity : new LivingEntity[]{caster, target}) {
            entity.setDeltaMovement(Vec3.ZERO);
            entity.resetFallDistance();
            entity.hurtMarked = true;
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected void spawnParticleRay(CastContext ctx, Vec3 origin, Vec3 direction, double distance) {
        // No beam: the swap is instant
    }

    private static void spawnParticles(Level level, Vec3 pos) {
        for (int i = 0; i < 15; i++) {
            ParticleBuilder.create(EBParticles.SPARKLE)
                    .pos(pos.x + (level.random.nextDouble() - 0.5), pos.y + level.random.nextDouble() * 2, pos.z + (level.random.nextDouble() - 0.5))
                    .time(15).color(1, 0.85f, 0.4f).spawn(level);
        }
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT, 25, 0, 40)
                .add(DefaultProperties.RANGE, 16F)
                .build();
    }
}
