package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.content.data.ArcaneLockData;
import com.binaris.wizardry.api.content.event.EBPlayerBreakBlockEvent;
import com.binaris.wizardry.api.content.event.EBPlayerUseBlockEvent;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ArcaneLockSpell extends RaySpell {
    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        if (!(ctx.caster() instanceof Player player)) return false;

        if (!ctx.world().isClientSide) {
            return toggleLock(ctx.world(), blockHit.getBlockPos(), player);
        }

        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        return false;
    }

    /// Stops players from opening containers that somebody else has locked.
    public static void onPlayerUseBlock(EBPlayerUseBlockEvent event) {
        if (isLockedFor(event.getPlayer(), event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    /// Stops players from breaking containers that somebody else has locked.
    public static void onPlayerBreakBlock(EBPlayerBreakBlockEvent event) {
        if (isLockedFor(event.getPlayer(), event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    /// Checks whether the container at the given position, or the other half of a double chest, is locked and the player
    /// can't bypass the lock, and tells the player if so. Only the server decides.
    private static boolean isLockedFor(Player player, Level level, BlockPos pos) {
        if (level.isClientSide) return false;
        BlockPos otherHalf = getConnectedChest(level, pos);
        if (canOpen(player, level, pos) && (otherHalf == null || canOpen(player, level, otherHalf))) return false;

        player.displayClientMessage(Component.translatable("spell.ebwizardry.arcane_lock.not_owning").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    private static boolean canOpen(Player player, Level level, BlockPos pos) {
        ArcaneLockData data = getLockData(level, pos);
        if (data == null || !data.isArcaneLocked() || player.getUUID().equals(data.getArcaneLockOwnerUUID())) return true;
        if (player.hasPermissions(EBServerConfig.OP_PERMISSION_BYPASS_ARCANE_LOCK.get())) return true;
        if (player.isCreative() && EBServerConfig.CREATIVE_MODE_BYPASS_ARCANE_LOCK.get()) return true;

        // It's the owner who decides who their allies are. Their ally list is only available while they're online.
        Player owner = level.getPlayerByUUID(data.getArcaneLockOwnerUUID());
        return owner != null && AllyDesignation.isPlayerAlly(owner, player);
    }

    private static boolean toggleLock(Level level, BlockPos pos, Player player) {
        ArcaneLockData data = getLockData(level, pos);
        if (data == null) return false;

        BlockPos otherHalf = getConnectedChest(level, pos);
        ArcaneLockData otherData = otherHalf == null ? null : getLockData(level, otherHalf);

        if (isOwnedByOther(data, player) || (otherData != null && isOwnedByOther(otherData, player))) {
            player.displayClientMessage(Component.translatable("spell.ebwizardry.arcane_lock.not_owning").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return false;
        }

        boolean lock = !data.isArcaneLocked();
        setLocked(level, pos, data, lock ? player : null);
        if (otherData != null) setLocked(level, otherHalf, otherData, lock ? player : null);

        player.displayClientMessage(Component.translatable("spell.ebwizardry.arcane_lock." + (lock ? "locking" : "unlocking"))
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    private static boolean isOwnedByOther(ArcaneLockData data, Player player) {
        return data.isArcaneLocked() && !player.getUUID().equals(data.getArcaneLockOwnerUUID());
    }

    private static void setLocked(Level level, BlockPos pos, ArcaneLockData data, @Nullable Player owner) {
        data.setArcaneLockOwner(owner == null ? null : owner.getStringUUID());
        BlockState state = level.getBlockState(pos);
        level.blockEntityChanged(pos);
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
    }

    private static @Nullable ArcaneLockData getLockData(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BaseContainerBlockEntity container ? Services.OBJECT_DATA.getArcaneLockData(container) : null;
    }

    private static @Nullable BlockPos getConnectedChest(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        return pos.relative(ChestBlock.getConnectedDirection(state));
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT, 50, 0, 100)
                .add(DefaultProperties.RANGE, 8.0F)
                .build();
    }
}

