package com.binaris.wizardry.content.spell.lightning;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Calls down a lightning bolt on the block the caster is pointing at, as long as that block can see the sky.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry. The original spawned a real lightning bolt and then
/// replaced vanilla's damage through two Forge events. To stay loader-agnostic, this version spawns a *visual-only*
/// bolt (so you still get the flash and thunder) and applies the damage and fire itself:
/// - damage is magic shock damage attributed to the caster, like in the original;
/// - fire is only placed when the caster may damage blocks, `player_block_damage` is enabled and `doFireTick` is on.
///
/// Difference from the original: vanilla lightning side effects on mobs (charged creepers, pig to zombified piglin,
/// villager to witch...) do not happen.
///
/// Named `LightningBoltSpell` to avoid clashing with vanilla's [LightningBolt] entity.
public class LightningBoltSpell extends RaySpell {
    /// Same area vanilla lightning uses to look for entities to strike.
    private static final double STRIKE_RADIUS = 3;
    private static final double STRIKE_HEIGHT = 6;

    public LightningBoltSpell() {
        this.ignoreLivingEntities(true);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        BlockPos pos = blockHit.getBlockPos();
        Level world = ctx.world();

        if (!world.canSeeSky(pos.above())) return false;
        if (world.isClientSide) return true;

        LightningBolt lightning = new LightningBolt(EntityType.LIGHTNING_BOLT, world);
        lightning.moveTo(Vec3.atBottomCenterOf(pos.above()));
        lightning.setVisualOnly(true);
        world.addFreshEntity(lightning);

        strike(ctx, lightning);
        placeFire(ctx, pos.above());
        return true;
    }

    private void strike(CastContext ctx, LightningBolt lightning) {
        float damage = ctx.modifiers().get(SpellModifiers.POTENCY, property(DefaultProperties.DAMAGE));
        AABB area = new AABB(lightning.getX() - STRIKE_RADIUS, lightning.getY() - STRIKE_RADIUS, lightning.getZ() - STRIKE_RADIUS,
                lightning.getX() + STRIKE_RADIUS, lightning.getY() + STRIKE_HEIGHT + STRIKE_RADIUS, lightning.getZ() + STRIKE_RADIUS);

        for (LivingEntity target : ctx.world().getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            DamageSource source = ctx.caster() != null
                    ? MagicDamageSource.causeIndirectMagicDamage(lightning, ctx.caster(), EBDamageSources.SHOCK)
                    : target.damageSources().lightningBolt();
            EntityUtil.attackEntityWithoutKnockback(target, source, damage);
            if (!target.fireImmune()) target.setSecondsOnFire(8);
        }
    }

    private void placeFire(CastContext ctx, BlockPos pos) {
        Level world = ctx.world();
        if (!EBServerConfig.PLAYER_BLOCK_DAMAGE.get()) return;
        if (!world.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;
        if (ctx.caster() != null && !EntityUtil.canDamageBlocks(ctx.caster(), world)) return;

        BlockState fire = BaseFireBlock.getState(world, pos);
        if (world.getBlockState(pos).isAir() && fire.canSurvive(world, pos)) {
            world.setBlockAndUpdate(pos, fire);
        }
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.LIGHTNING, SpellTypes.ATTACK, SpellAction.POINT, 40, 10, 80)
                .add(DefaultProperties.RANGE, 40F)
                .add(DefaultProperties.DAMAGE, 5F)
                .build();
    }
}
