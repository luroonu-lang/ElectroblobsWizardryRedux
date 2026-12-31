package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.RayTracer;
import com.binaris.wizardry.content.blockentity.MagicLightBlockEntity;
import com.binaris.wizardry.content.entity.construct.MagicLightConstruct;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBBlocks;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

/// Conjures a floating magic light where the caster is looking: against the aimed block, or at the end of the range in
/// mid-air. With the Charm of Light, lights are permanent. If the caster is sneaking, the light follows them
/// instead (an idea from Binaris' port).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Light extends Spell {
    @Override
    public boolean requiresPacket() {
        return false;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Level world = ctx.world();
        Player caster = ctx.caster();
        if (caster.isShiftKeyDown()) return castFollowingLight(ctx);

        double range = ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));

        HitResult hit = RayTracer.standardBlockRayTrace(world, caster, range, false, false, false);
        BlockPos pos = hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                ? blockHit.getBlockPos().relative(blockHit.getDirection())
                : BlockPos.containing(caster.getEyePosition().add(caster.getLookAngle().scale(range)));

        if (!world.isEmptyBlock(pos)) return false;

        if (!world.isClientSide) {
            world.setBlockAndUpdate(pos, EBBlocks.MAGIC_LIGHT.get().defaultBlockState());
            if (world.getBlockEntity(pos) instanceof MagicLightBlockEntity light) {
                int lifetime = ArtifactChannel.isEquipped(caster, EBItems.CHARM_LIGHT.get()) ? -1
                        : (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.DURATION));
                light.setLifetime(lifetime);
            }
            this.playSound(world, caster, ctx.castingTicks(), -1);
        }
        return true;
    }

    /// Conjures a light that follows the caster, replacing the one they already had. It's never permanent.
    private boolean castFollowingLight(PlayerCastContext ctx) {
        Level world = ctx.world();
        Player caster = ctx.caster();
        if (world.isClientSide) return true;

        world.getEntitiesOfClass(MagicLightConstruct.class, caster.getBoundingBox().inflate(32),
                light -> caster.getUUID().equals(light.getOwnerUUID())).forEach(MagicLightConstruct::discard);

        MagicLightConstruct light = new MagicLightConstruct(world);
        light.setPos(MagicLightConstruct.getRestingPlace(caster));
        light.setCaster(caster);
        light.setLifetime((int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.DURATION)));
        world.addFreshEntity(light);
        this.playSound(world, caster, ctx.castingTicks(), -1);
        return true;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.NOVICE, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT, 5, 0, 15)
                .add(DefaultProperties.RANGE, 4F)
                .add(DefaultProperties.DURATION, 600)
                .build();
    }
}
