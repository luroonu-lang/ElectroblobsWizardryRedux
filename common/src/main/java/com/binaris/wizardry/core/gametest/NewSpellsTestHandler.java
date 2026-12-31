package com.binaris.wizardry.core.gametest;

import com.binaris.wizardry.api.content.item.IManaItem;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.content.entity.construct.HammerConstruct;
import com.binaris.wizardry.content.entity.construct.MagicLightConstruct;
import com.binaris.wizardry.content.entity.living.IceMirror;
import com.binaris.wizardry.content.entity.projectile.BallLightningEntity;
import com.binaris.wizardry.content.item.LightningHammerItem;
import com.binaris.wizardry.content.spell.necromancy.SoulSiphon;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBEnchantments;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/// Tests for the spells added after the wind spells: Updraft, Transposition, Ball Lightning, Ice Mirror and Soul Siphon,
/// and for the improvements merged from upstream 0.8.12.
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

    /// The imbuement spells work on every kind of weapon, but not on mining tools.
    static void imbuementsWorkOnEveryWeapon(GameTestHelper helper) {
        for (Item item : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.TRIDENT, Items.BOW, Items.CROSSBOW)) {
            assertImbued(helper, Spells.IMBUE_WEAPON, item,
                    item instanceof ProjectileWeaponItem ? EBEnchantments.MAGIC_BOW.get() : EBEnchantments.MAGIC_SWORD.get());
            assertImbued(helper, Spells.FREEZING_WEAPON, item, EBEnchantments.FREEZING_WEAPON.get());
            assertImbued(helper, Spells.FLAMING_WEAPON, item,
                    item instanceof ProjectileWeaponItem ? Enchantments.FLAMING_ARROWS : Enchantments.FIRE_ASPECT);
        }
        Player player = GST.mockPlayer(helper, WEST);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        GST.assertFalse(helper, "A pickaxe isn't a weapon", Spells.IMBUE_WEAPON.cast(cast(helper, player)));
        helper.succeed();
    }

    private static void assertImbued(GameTestHelper helper, Spell spell, Item item, Enchantment enchantment) {
        Player player = GST.mockPlayer(helper, WEST);
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        GST.assertTrue(helper, spell.getLocation() + " should work on " + item, spell.cast(cast(helper, player)));
        GST.assertEquals(helper, spell.getLocation() + " should enchant " + item, 1,
                EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack));
    }

    /// Arrows carry the imbuements of the crossbow that fired them.
    static void imbuedCrossbowImprovesArrows(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CROSSBOW));
        Spells.IMBUE_WEAPON.cast(cast(helper, player));
        Spells.FLAMING_WEAPON.cast(cast(helper, player));

        Arrow arrow = new Arrow(helper.getLevel(), player);
        double damage = arrow.getBaseDamage();
        helper.getLevel().addFreshEntity(arrow);
        GST.assertTrue(helper, "The bolt should deal more damage", arrow.getBaseDamage() > damage);
        GST.assertTrue(helper, "The bolt should burn", arrow.isOnFire());
        arrow.discard();
        helper.succeed();
    }

    /// Frost halves jumps, and stops them from level 2.
    static void frostLimitsJumps(GameTestHelper helper) {
        double normal = jumpVelocity(helper, -1);
        GST.assertTrue(helper, "Frost I should halve jumps", Math.abs(jumpVelocity(helper, 0) - normal / 2) < 0.001);
        GST.assertTrue(helper, "Frost II should stop jumps", jumpVelocity(helper, 1) == 0);
        helper.succeed();
    }

    private static double jumpVelocity(GameTestHelper helper, int frostAmplifier) {
        Player player = GST.mockPlayer(helper, WEST);
        if (frostAmplifier >= 0) player.addEffect(new MobEffectInstance(EBMobEffects.FROST.get(), 100, frostAmplifier));
        player.jumpFromGround();
        return player.getDeltaMovement().y;
    }

    /// A light cast while sneaking lights up the place it's in, and leaves no light block behind when it goes.
    static void followingLightCleansUp(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, WEST);
        player.setShiftKeyDown(true);
        GST.assertTrue(helper, "Light should work while sneaking", Spells.LIGHT.cast(cast(helper, player)));

        List<MagicLightConstruct> lights = helper.getLevel().getEntitiesOfClass(MagicLightConstruct.class,
                player.getBoundingBox().inflate(2), light -> player.getUUID().equals(light.getOwnerUUID()));
        GST.assertEquals(helper, "There should be one following light", 1, lights.size());
        MagicLightConstruct light = lights.get(0);
        light.tick();
        BlockPos pos = light.blockPosition();
        GST.assertTrue(helper, "The light should place a light block", helper.getLevel().getBlockState(pos).is(Blocks.LIGHT));

        light.discard();
        GST.assertTrue(helper, "The light block should go with the light", helper.getLevel().isEmptyBlock(pos));
        helper.succeed();
    }

    /// The lightning hammer flies faster the longer its throw is charged, and leaves the wielder's hand.
    static void hammerThrowIsCharged(GameTestHelper helper) {
        double quick = throwHammer(helper, 1);
        double charged = throwHammer(helper, 60);
        GST.assertTrue(helper, "A charged throw should be faster: " + charged + " against " + quick, charged > quick * 2);
        helper.succeed();
    }

    private static double throwHammer(GameTestHelper helper, int chargeTicks) {
        Player player = GST.mockPlayer(helper, WEST);
        ItemStack stack = LightningHammerItem.create(helper.getLevel(), 100, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        stack.releaseUsing(helper.getLevel(), player, stack.getUseDuration() - chargeTicks);
        GST.assertEmpty(helper, "The hammer should leave the hand", player.getMainHandItem());

        List<HammerConstruct> hammers = helper.getLevel().getEntitiesOfClass(HammerConstruct.class,
                player.getBoundingBox().inflate(4), hammer -> player.getUUID().equals(hammer.getOwnerUUID()));
        GST.assertEquals(helper, "There should be one thrown hammer", 1, hammers.size());
        double speed = hammers.get(0).getDeltaMovement().length();
        hammers.get(0).discard();
        return speed;
    }
}
