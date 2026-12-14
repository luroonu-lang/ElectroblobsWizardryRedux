package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class Telekinesis extends RaySpell {

    public Telekinesis() {
        this.aimAssist(0.4f);
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        Entity target = entityHit.getEntity();

        if (ctx.caster() instanceof Player && target instanceof Player playerTarget) {
            // Servers can turn disarming off, and players wearing the amulet of anchoring can't be disarmed, like in the
            // original mod
            if (!EBServerConfig.TELEKINETIC_DISARMAMENT.get()) return false;
            if (ArtifactChannel.isEquipped(playerTarget, EBItems.AMULET_ANCHORING.get())) return false;
            if (playerTarget.getMainHandItem().isEmpty()) return false;

            if (!ctx.world().isClientSide()) {
                ItemStack stack = playerTarget.getMainHandItem();
                // The item stops being used first: otherwise letting go of a trident that was being charged would still
                // throw a copy of the one that was just knocked out of their hand
                if (playerTarget.isUsingItem() && playerTarget.getUsedItemHand() == InteractionHand.MAIN_HAND) {
                    playerTarget.stopUsingItem();
                }
                playerTarget.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                ItemEntity item = playerTarget.spawnAtLocation(stack, 0);
                if (item != null) {
                    item.setDeltaMovement((origin.x - playerTarget.getX()) / 20, item.getDeltaMovement().y, (origin.z - playerTarget.getZ()) / 20);
                }
            }
            return true;
        }

        if (!(target instanceof ItemEntity item)) return false;

        // This check is thanks to Physics mod, let see if it will fix item despawning
        if (!ctx.world().isClientSide() && ctx.caster() instanceof Player caster) {
            Vec3 toCaster = origin.subtract(item.position());
            double distSq = toCaster.lengthSqr();

            // if the item is really close it's picked up, the normal way, so pickup delays, other mods' pickup events and
            // stacks that only partly fit all work as usual
            if (distSq < 4.0) {
                item.playerTouch(caster);
                return true;
            }

            // set limit of pull speed
            double pullSpeed = Math.min(toCaster.length() / 6.0, 1.0);
            item.setDeltaMovement(toCaster.normalize().scale(pullSpeed));
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        if (!(ctx.caster() instanceof Player player)) return false;
        Level level = ctx.world();

        // A right click from afar gets the same checks as a normal one: spawn protection, arcane locks, forcefields,
        // protection mods...
        if (!level.isClientSide() && (!level.mayInteract(player, blockHit.getBlockPos())
                || Services.PLATFORM.firePlayerUseBlockEvent(player, InteractionHand.MAIN_HAND, blockHit))) {
            return false;
        }

        BlockState blockstate = level.getBlockState(blockHit.getBlockPos());
        // Opening a container gives CONSUME on the server, which counts too
        return blockstate.use(level, player, InteractionHand.MAIN_HAND, blockHit).consumesAction();
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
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
    public boolean requiresPacket() {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.NOVICE, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT, 5, 0, 5)
                .add(DefaultProperties.RANGE, 10F)
                .build();
    }
}
