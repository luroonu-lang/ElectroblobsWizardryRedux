package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.ArcaneLockData;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.entity.LevitatingBlockEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Holds a creature, a lit TNT or a block in mid-air in front of the caster for as long as the spell is cast;
/// sneaking throws it. Aiming at a block lifts it out of the world as a [LevitatingBlockEntity].
///
/// Players can't cast it at other players if the server doesn't let players move each other, and players wearing the
/// amulet of anchoring are immune.
public class GreaterTelekinesis extends RaySpell {
    /// How far in front of the caster the target is held.
    public static final SpellProperty<Float> HOLD_RANGE = SpellProperty.floatProperty("hold_range", 5F);
    /// How fast a target is thrown when the caster sneaks.
    public static final SpellProperty<Float> THROW_VELOCITY = SpellProperty.floatProperty("throw_velocity", 0.15F);

    /// Makes the movement a bit smoother-looking.
    private static final float UNDERSHOOT = 0.2f;

    public GreaterTelekinesis() {
        this.aimAssist(0.4f);
        this.particleSpacing(1);
        this.particleJitter(0.05);
        this.particleVelocity(0.3);
        this.soundValues(0.8f, 1, 0.2f);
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
    public boolean isInstantCast() {
        return false;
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
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        LivingEntity caster = ctx.caster();
        Entity target = entityHit.getEntity();
        Level level = ctx.world();

        if (caster == null || !(target instanceof LivingEntity || target instanceof LevitatingBlockEntity || target instanceof PrimedTnt)) {
            return false;
        }

        if (!EntityUtil.canEntityBeMoved(caster, target)) {
            if (!level.isClientSide && caster instanceof Player player) {
                player.displayClientMessage(Component.translatable("spell.resist", target.getName(), this.getDescriptionFormatted()), true);
            }
            return false;
        }

        if (target instanceof LevitatingBlockEntity block) {
            block.suspend();
            block.setCaster(caster); // Yep, you can steal other players' blocks in mid-air!
        }

        Vec3 targetPos = target.position().add(0, target.getBbHeight() / 2, 0);

        if (caster.isShiftKeyDown()) {
            Vec3 look = caster.getLookAngle().scale(property(THROW_VELOCITY) * ctx.modifiers().getFactor(SpellModifiers.RANGE));
            target.push(look.x, look.y, look.z);
            caster.swing(InteractionHand.MAIN_HAND);
        } else {
            undoGravity(target);
            // Extrapolates the target's current velocity to see whether it will pass the hold position next tick, and
            // adds or takes away velocity to match
            Vec3 holdPos = origin.add(caster.getLookAngle().scale(property(HOLD_RANGE)));
            Vec3 velocity = holdPos.subtract(targetPos).subtract(target.getDeltaMovement()).scale(1 - UNDERSHOOT);
            target.push(velocity.x, velocity.y, velocity.z);
        }

        // Player movement is handled by their client, this sends them the new velocity
        target.hurtMarked = true;

        if (level.isClientSide) {
            ParticleBuilder.create(EBParticles.BEAM).entity(caster).color(0.2f, 0.6f + 0.3f * level.random.nextFloat(), 1)
                    .pos(origin.subtract(caster.position())).target(target).time(0)
                    .scale(Mth.sin(ctx.castingTicks() * 0.3f) * 0.1f + 0.9f).spawn(level);

            if (ctx.castingTicks() % 18 == 1) {
                ParticleBuilder.create(EBParticles.FLASH).entity(target).pos(0, target.getBbHeight() / 2, 0)
                        .scale(2.5f).time(30).color(0.2f, 0.8f, 1).fade(1f, 1f, 1f).spawn(level);
            }

            ParticleBuilder.create(EBParticles.SPARKLE, target).velocity(0, 0.05, 0).time(15).scale(0.6f)
                    .color(0.2f, 0.6f, 1).fade(1f, 1f, 1f).spawn(level);
        }

        return true;
    }

    /// Cancels this tick's gravity for the entity, as 1.12's `EntityUtils.undoGravity` did.
    private static void undoGravity(Entity entity) {
        if (entity.isNoGravity()) return;
        double gravity = entity instanceof LivingEntity ? 0.08 : 0.04;
        entity.setDeltaMovement(entity.getDeltaMovement().add(0, gravity, 0));
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        LivingEntity caster = ctx.caster();
        Level level = ctx.world();
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = level.getBlockState(pos);

        if (caster == null || !EntityUtil.canDamageBlocks(caster, level) || BlockUtil.isBlockUnbreakable(level, pos)
                || !state.isSolid() || isMultiBlock(state) || isArcaneLocked(level, pos)) {
            return false;
        }

        if (!level.isClientSide) {
            if (caster instanceof Player player && !BlockUtil.canBreak(player, level, pos, true)) return false;
            LevitatingBlockEntity.lift(level, pos, caster, ctx.modifiers().getFactor(SpellModifiers.POTENCY));
        }

        return true;
    }

    /// Doors, beds, tall plants and the like: picking up one half would make the other half drop a duplicate. Extended
    /// pistons too, as a piston put down without its head deletes whatever block is in front of it when it retracts.
    private static boolean isMultiBlock(BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || state.hasProperty(BlockStateProperties.BED_PART)
                || state.hasProperty(BlockStateProperties.CHEST_TYPE) && state.getValue(BlockStateProperties.CHEST_TYPE) != ChestType.SINGLE
                || state.hasProperty(BlockStateProperties.EXTENDED) && state.getValue(BlockStateProperties.EXTENDED)
                || state.is(Blocks.PISTON_HEAD);
    }

    private static boolean isArcaneLocked(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof BaseContainerBlockEntity container)) return false;
        ArcaneLockData data = Services.OBJECT_DATA.getArcaneLockData(container);
        return data != null && data.isArcaneLocked();
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT, 10, 0, 0)
                .add(DefaultProperties.RANGE, 8F)
                .add(HOLD_RANGE, 5F)
                .add(THROW_VELOCITY, 0.15F)
                .add(DefaultProperties.DAMAGE, 4F)
                .build();
    }
}
