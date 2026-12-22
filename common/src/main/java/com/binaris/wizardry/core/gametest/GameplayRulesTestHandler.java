package com.binaris.wizardry.core.gametest;

import com.binaris.wizardry.api.content.data.WizardData;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.internal.LocationCastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.util.RegistryUtils;
import com.binaris.wizardry.content.entity.construct.HealAuraConstruct;
import com.binaris.wizardry.content.entity.projectile.FireBombEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.core.EBLogger;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/// Tests for rules that several spells and items share: tiers, allies, valid targets, locks, areas and casts without a
/// caster.
public final class GameplayRulesTestHandler {
    // The template's floor is at y = 1, so creatures stand at y = 2
    private static final Vec3 WEST = new Vec3(0.5, 2, 1.5);
    private static final Vec3 EAST = new Vec3(2.5, 2, 1.5);

    private GameplayRulesTestHandler() {
    }

    /// Reaching a tier also counts as reaching the ones below it, but not the ones above.
    static void reachedTiersIncludeLowerOnes(GameTestHelper helper) {
        WizardData data = Services.OBJECT_DATA.getWizardData(GST.mockPlayer(helper, WEST));
        data.setTierReached(SpellTiers.APPRENTICE);

        GST.assertTrue(helper, "Novice should count as reached", data.hasReachedTier(SpellTiers.NOVICE));
        GST.assertTrue(helper, "Apprentice should count as reached", data.hasReachedTier(SpellTiers.APPRENTICE));
        GST.assertFalse(helper, "Advanced shouldn't count as reached", data.hasReachedTier(SpellTiers.ADVANCED));
        helper.succeed();
    }

    /// Only players that were added as allies are allies, and they can be removed again.
    static void alliesCanBeToggled(GameTestHelper helper) {
        WizardData data = Services.OBJECT_DATA.getWizardData(GST.mockPlayer(helper, WEST));
        Player other = GST.mockPlayer(helper, EAST);

        GST.assertFalse(helper, "A stranger shouldn't be an ally", data.isPlayerAlly(other) || data.isPlayerAlly(other.getUUID()));
        data.toggleAlly(other);
        GST.assertTrue(helper, "The other player should be an ally now", data.isPlayerAlly(other) && data.isPlayerAlly(other.getUUID()));
        data.toggleAlly(other);
        GST.assertFalse(helper, "The other player shouldn't be an ally anymore", data.isPlayerAlly(other) || data.isPlayerAlly(other.getUUID()));
        helper.succeed();
    }

    /// Wild wolves can be attacked with magic, and a player's own wolves can't.
    static void onlyTamedWolvesAreProtected(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, EAST);

        // Whoever attacked the player last must not make a difference for a wolf without an owner
        player.setLastHurtByMob(wolf);
        GST.assertTrue(helper, "A wild wolf should be a valid target", AllyDesignation.isValidTarget(player, wolf));
        wolf.setTame(true);
        wolf.setOwnerUUID(player.getUUID());
        GST.assertFalse(helper, "The player's own wolf shouldn't be a valid target", AllyDesignation.isValidTarget(player, wolf));
        wolf.discard();
        helper.succeed();
    }

    /// Arcane Lock locks and unlocks both halves of a double chest, and only for its owner.
    static void arcaneLockCoversDoubleChests(GameTestHelper helper) {
        BlockPos left = new BlockPos(1, 2, 1);
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
        BlockPos right = left.relative(ChestBlock.getConnectedDirection(chest.setValue(ChestBlock.TYPE, ChestType.LEFT)));
        helper.setBlock(left, chest.setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(right, chest.setValue(ChestBlock.TYPE, ChestType.RIGHT));

        Player owner = GST.mockPlayer(helper, new Vec3(1.5, 2, 2.7));
        Player stranger = GST.mockPlayer(helper, new Vec3(1.5, 2, 2.7));

        castArcaneLock(helper, owner, left);
        GST.assertTrue(helper, "Both halves should be locked", isLocked(helper, left) && isLocked(helper, right));
        castArcaneLock(helper, stranger, right);
        castArcaneLock(helper, stranger, left);
        GST.assertTrue(helper, "A stranger shouldn't be able to unlock the chest", isLocked(helper, left) && isLocked(helper, right));
        castArcaneLock(helper, owner, right);
        GST.assertFalse(helper, "The owner should be able to unlock both halves", isLocked(helper, left) || isLocked(helper, right));
        helper.succeed();
    }

    private static void castArcaneLock(GameTestHelper helper, Player player, BlockPos chest) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(chest)));
        Spells.ARCANE_LOCK.cast(new PlayerCastContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, 0, new SpellModifiers()));
    }

    private static boolean isLocked(GameTestHelper helper, BlockPos pos) {
        BaseContainerBlockEntity container = (BaseContainerBlockEntity) helper.getBlockEntity(pos);
        return Services.OBJECT_DATA.getArcaneLockData(container).isArcaneLocked();
    }

    /// The healing aura is as wide as its radius says.
    static void healingAuraMatchesItsRadius(GameTestHelper helper) {
        HealAuraConstruct aura = new HealAuraConstruct(helper.getLevel());
        float expected = Spells.HEALING_AURA.property(DefaultProperties.EFFECT_RADIUS) * 2;
        GST.assertEquals(helper, "Healing aura has the wrong width.", expected, aura.getBbWidth());
        helper.succeed();
    }

    /// A firebomb that hits a creature directly hurts it more than its splash would.
    static void firebombDirectHitHurtsMore(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, EAST);

        FireBombEntity bomb = new FireBombEntity(player, helper.getLevel());
        Vec3 start = helper.absoluteVec(new Vec3(1, 3, 1.5));
        bomb.setPos(start.x, start.y, start.z);
        bomb.setDeltaMovement(zombie.getEyePosition().subtract(start).normalize());
        helper.getLevel().addFreshEntity(bomb);

        helper.succeedWhen(() -> {
            float damage = zombie.getMaxHealth() - zombie.getHealth();
            // The zombie's natural armour absorbs a little
            GST.assertTrue(helper, "The firebomb should do more than its splash damage, but it did " + damage,
                    damage > Spells.FIREBOMB.property(DefaultProperties.SPLASH_DAMAGE) + 0.5f);
            zombie.discard();
        });
    }

    /// Every spell that says it can be cast without a caster, as from a dispenser, can be cast that way without crashing.
    static void spellsCastWithoutCaster(GameTestHelper helper) {
        List<Spell> spells = RegistryUtils.getSpells(Spell::canCastByLocation);
        List<String> errors = new ArrayList<>();
        Vec3 origin = helper.absoluteVec(new Vec3(10.5, 3.5, 5.5));

        for (Spell spell : spells) {
            SpellSmokeTestHandler.resetArena(helper);
            Zombie target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SpellSmokeTestHandler.TARGET_POS);
            try {
                for (int tick = 0; tick < (spell.isInstantCast() ? 1 : 5); tick++) {
                    spell.cast(new LocationCastContext(helper.getLevel(), origin.x, origin.y, origin.z, Direction.SOUTH, tick, 5, new SpellModifiers()));
                }
                // Projectiles and constructs do their work when they tick
                for (Entity entity : helper.getLevel().getEntities(target, SpellSmokeTestHandler.arenaBounds(helper))) {
                    for (int tick = 0; tick < 20 && !entity.isRemoved(); tick++) entity.tick();
                }
            } catch (RuntimeException e) {
                errors.add(spell.getLocation().getPath() + " (" + e + ")");
                EBLogger.error("Casting {} without a caster failed", spell.getLocation(), e);
            }
        }
        SpellSmokeTestHandler.resetArena(helper);

        GST.assertTrue(helper, "There should be spells that can be cast without a caster", !spells.isEmpty());
        GST.assertTrue(helper, "Spells that failed without a caster: " + errors, errors.isEmpty());
        helper.succeed();
    }
}
