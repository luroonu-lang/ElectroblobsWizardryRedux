package com.binaris.wizardry.core.gametest;

import com.binaris.wizardry.api.content.item.IManaItem;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.content.entity.living.IceMirror;
import com.binaris.wizardry.content.entity.projectile.BallLightningEntity;
import com.binaris.wizardry.content.spell.necromancy.SoulSiphon;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/// Tests for the spells added after the wind spells: Updraft, Transposition, Ball Lightning, Ice Mirror and Soul Siphon.
public final class NewSpellsTestHandler {
    // The template's floor is at y = 1, so creatures stand at y = 2
    private static final Vec3 WEST = new Vec3(0.5, 2, 1.5);
    private static final Vec3 EAST = new Vec3(2.5, 2, 1.5);

    private NewSpellsTestHandler() {
    }

    private static PlayerCastContext cast(GameTestHelper helper, Player player) {
        return new PlayerCastContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, 0, new SpellModifiers());
    }

    /// Updraft fails on the ground and lifts the caster in mid-air.
    static void updraftNeedsAir(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);

        player.setOnGround(true);
        GST.assertFalse(helper, "Updraft shouldn't work on the ground", Spells.UPDRAFT.cast(cast(helper, player)));

        player.setOnGround(false);
        player.setDeltaMovement(0, -0.5, 0);
        GST.assertTrue(helper, "Updraft should work in mid-air", Spells.UPDRAFT.cast(cast(helper, player)));
        GST.assertTrue(helper, "Updraft should lift the caster, but their velocity is " + player.getDeltaMovement(),
                player.getDeltaMovement().y > 0.5);
        helper.succeed();
    }

    /// Transposition swaps the caster with the creature they look at.
    static void transpositionSwapsPlaces(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        player.setYRot(-90); // Facing east
        player.setXRot(0);
        player.setYHeadRot(-90);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, EAST);
        Vec3 playerStart = player.position();
        Vec3 zombieStart = zombie.position();

        GST.assertTrue(helper, "Transposition should hit the zombie", Spells.TRANSPOSITION.cast(cast(helper, player)));
        GST.assertTrue(helper, "The caster should now be where the zombie was, but is at " + player.position(),
                player.position().distanceTo(zombieStart) < 0.01);
        GST.assertTrue(helper, "The zombie should now be where the caster was, but is at " + zombie.position(),
                zombie.position().distanceTo(playerStart) < 0.01);
        zombie.discard();
        helper.succeed();
    }

    /// A ball of lightning zaps an enemy near it, but not its caster.
    static void ballLightningZapsNearbyEnemy(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, EAST);
        float playerHealth = player.getHealth();

        BallLightningEntity ball = new BallLightningEntity(helper.getLevel());
        ball.setOwner(player);
        Vec3 middle = helper.absoluteVec(new Vec3(1.5, 2.2, 1.5));
        ball.setPos(middle.x, middle.y, middle.z);
        ball.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(ball);

        helper.succeedWhen(() -> {
            GST.assertTrue(helper, "Ball lightning should zap the zombie", zombie.getHealth() < zombie.getMaxHealth());
            GST.assertTrue(helper, "Ball lightning shouldn't zap its caster", player.getHealth() == playerHealth);
            ball.discard();
            zombie.discard();
        });
    }

    /// An ice mirror hit by an enemy shatters, hurting and freezing the enemies around it.
    static void iceMirrorShattersWhenHit(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, EAST);

        IceMirror mirror = new IceMirror(helper.getLevel(), player, 100, 1);
        Vec3 middle = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        mirror.moveTo(middle.x, middle.y, middle.z);

        mirror.hurt(helper.getLevel().damageSources().mobAttack(zombie), 1);

        GST.assertTrue(helper, "The ice mirror should shatter when the zombie hits it", mirror.isRemoved());
        GST.assertTrue(helper, "The shattering mirror should hurt the zombie", zombie.getHealth() < zombie.getMaxHealth());
        GST.assertTrue(helper, "The shattering mirror should freeze the zombie", zombie.hasEffect(EBMobEffects.FROST.get()));
        zombie.discard();
        helper.succeed();
    }

    /// While soul siphon lasts, killing a hostile creature refills the caster's wand, but never past the cast's limit.
    static void soulSiphonRefillsWand(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        ItemStack wand = EBItems.MASTER_WAND.get().getDefaultInstance();
        IManaItem manaItem = (IManaItem) wand.getItem();
        manaItem.setMana(wand, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);

        player.addEffect(new MobEffectInstance(EBMobEffects.SOUL_SIPHON.get(), 600, 0));
        Services.OBJECT_DATA.getSpellManagerData(player).setVariable(SoulSiphon.REMAINING_MANA, 7);

        Zombie first = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, EAST);
        first.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
        int afterFirst = manaItem.getMana(player.getMainHandItem());
        GST.assertTrue(helper, "Killing a zombie should refill the wand, but it has " + afterFirst + " mana", afterFirst > 0);

        Zombie second = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, EAST);
        second.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
        int afterSecond = manaItem.getMana(player.getMainHandItem());
        GST.assertEquals(helper, "Soul siphon shouldn't give back more than the cast's limit", 7, afterSecond);
        helper.succeed();
    }
}
