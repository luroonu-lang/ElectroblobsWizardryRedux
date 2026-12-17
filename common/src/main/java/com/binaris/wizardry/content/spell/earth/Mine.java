package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.config.EBServerConfig;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Breaks the block the caster is pointing at. Potency raises the hardest tool tier it can mine, and blast upgrades
/// mine a bigger area. With the Charm of Silk Touch equipped, blocks drop as if mined with silk touch.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry. Harvest levels no longer exist, so they are mapped to the
/// vanilla `needs_stone_tool`, `needs_iron_tool` and `needs_diamond_tool` block tags.
public class Mine extends RaySpell {

    public Mine() {
        this.ignoreLivingEntities(true);
        this.particleSpacing(0.5);
    }

    @Override
    public boolean canCastByEntity() {
        return true;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        LivingEntity caster = ctx.caster();
        Level world = ctx.world();

        // Done on both sides so the swing animation shows client-side
        if (caster instanceof Player) {
            if (caster.getMainHandItem().getItem() instanceof ICastItem) caster.swing(InteractionHand.MAIN_HAND);
            else if (caster.getOffhandItem().getItem() instanceof ICastItem) caster.swing(InteractionHand.OFF_HAND);
        }

        if (world.isClientSide) return true;

        BlockPos pos = blockHit.getBlockPos();
        if (BlockUtil.isBlockUnbreakable(world, pos)) return false;

        // The maximum tool tier as determined by the potency multiplier (+ 0.5f avoids float rounding issues), shifted
        // down one since novice wands normally give some potency. Tier 3 (master earth wands) can break anything.
        int harvestLevel = (int) ((ctx.modifiers().getFactor(SpellModifiers.POTENCY) - 1) / EBServerConfig.POTENCY_INCREASE_PER_TIER.get() + 0.5f);
        if (harvestLevel > 0) harvestLevel--;

        if (!canHarvest(world.getBlockState(pos), harvestLevel)) return false;

        // 0 blast upgrades: single block; 1: 3x3 cross; 2: 3x3; 3: 5x5 cross...
        int blastUpgradeCount = (int) ((ctx.modifiers().getFactor(SpellModifiers.BLAST) - 1) / EBServerConfig.BLAST_RADIUS_INCREASE_PER_LEVEL.get() + 0.5f);
        float radius = 0.5f + 0.73f * blastUpgradeCount;

        boolean silkTouch = caster instanceof Player player && ArtifactChannel.isEquipped(player, EBItems.CHARM_SILK_TOUCH.get());
        boolean flag = false;

        for (BlockPos pos1 : BlockUtil.getBlockSphere(pos, radius)) {
            if (BlockUtil.isBlockUnbreakable(world, pos1)) continue;
            BlockState state1 = world.getBlockState(pos1);
            if (state1.isAir() || !canHarvest(state1, harvestLevel)) continue;

            if (caster instanceof ServerPlayer player) {
                if (!BlockUtil.canBreak(player, world, pos1, true)) continue;
                flag = breakBlock(world, pos1, state1, player, silkTouch) || flag;
            } else if (caster instanceof Mob mob) {
                // NPCs can dig the block under the target's feet
                if (BlockUtil.canBreak(mob, world, pos1)) flag = world.destroyBlock(pos1, true, mob) || flag;
            }
        }

        return flag;
    }

    /// Breaks the block as if mined by the player. Drops (and XP) come from the block's loot table, using an enchanted
    /// netherite pickaxe as the tool when silk touch is active so silk touch loot tables apply.
    private static boolean breakBlock(Level world, BlockPos pos, BlockState state, Player player, boolean silkTouch) {
        if (!silkTouch) return world.destroyBlock(pos, true, player);

        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        tool.enchant(Enchantments.SILK_TOUCH, 1);
        Block.dropResources(state, world, pos, world.getBlockEntity(pos), player, tool);
        return world.destroyBlock(pos, false, player);
    }

    /// Whether a block can be mined with the given harvest level (0 = wood/gold, 1 = stone, 2 = iron, 3 = anything).
    private static boolean canHarvest(BlockState state, int harvestLevel) {
        if (harvestLevel >= 3) return true;
        int required = state.is(BlockTags.NEEDS_DIAMOND_TOOL) ? 3 : state.is(BlockTags.NEEDS_IRON_TOOL) ? 2
                : state.is(BlockTags.NEEDS_STONE_TOOL) ? 1 : 0;
        return required <= harvestLevel;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected void spawnParticle(CastContext ctx, double x, double y, double z, double vx, double vy, double vz) {
        ParticleBuilder.create(EBParticles.DUST).pos(x, y, z).time(20 + ctx.world().random.nextInt(5))
                .color(0.9f, 0.95f, 1).shaded(false).spawn(ctx.world());
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.NOVICE, Elements.EARTH, SpellTypes.UTILITY, SpellAction.POINT, 5, 0, 5)
                .add(DefaultProperties.RANGE, 8F)
                .build();
    }
}
