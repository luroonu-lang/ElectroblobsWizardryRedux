package com.binaris.wizardry.core.gametest;

import com.binaris.wizardry.content.spell.necromancy.Possession;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/// Tests for the abilities a player gets from the creature they possess.
public final class PossessionTestHandler {
    private static final Vec3 POS = new Vec3(1.5, 1, 1.5);
    private static final float FALL_DAMAGE = 4;

    private PossessionTestHandler() {
    }

    /// A player possessing a slime jumps higher and its body isn't hurt by falling, while a zombie's body is. The mock
    /// player is in creative mode, so it's the body's health that is checked.
    static void slimeJumpsHigherAndIgnoresFalls(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, POS);

        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, POS);
        GST.assertTrue(helper, "The player should be able to possess a zombie", Possession.possess(player, zombie, 200));
        GST.assertTrue(helper, "A player possessing a zombie should jump normally", Possession.getJumpMultiplier(player) == 1);
        float zombieHealth = bodyHealth(helper, player);
        player.hurt(player.damageSources().fall(), FALL_DAMAGE);
        GST.assertTrue(helper, "A possessed zombie should be hurt by falling, but its health stayed at " + zombieHealth,
                bodyHealth(helper, player) < zombieHealth);
        discard(Possession.endPossession(player));

        Slime slime = helper.spawnWithNoFreeWill(EntityType.SLIME, POS);
        slime.setSize(2, true);
        GST.assertTrue(helper, "The player should be able to possess a slime", Possession.possess(player, slime, 200));
        GST.assertTrue(helper, "A player possessing a slime should jump higher, but the multiplier is "
                + Possession.getJumpMultiplier(player), Possession.getJumpMultiplier(player) > 1);
        float slimeHealth = bodyHealth(helper, player);
        player.hurt(player.damageSources().fall(), FALL_DAMAGE);
        GST.assertTrue(helper, "A possessed slime shouldn't be hurt by falling, but its health went from " + slimeHealth
                + " to " + bodyHealth(helper, player), bodyHealth(helper, player) == slimeHealth);

        Mob released = Possession.endPossession(player);
        GST.assertTrue(helper, "Ending the possession should release the slime", released instanceof Slime);
        GST.assertTrue(helper, "The jump bonus should end with the possession", Possession.getJumpMultiplier(player) == 1);
        discard(released);
        helper.succeed();
    }

    /// Every possessed creature can hit, even the ones that never attack on their own.
    static void everyCreatureCanHit(GameTestHelper helper) {
        Player player = GST.mockPlayer(helper, POS);
        for (EntityType<? extends Mob> type : List.of(EntityType.COW, EntityType.CREEPER, EntityType.ZOMBIE)) {
            GST.assertTrue(helper, "The player should be able to possess " + type,
                    Possession.possess(player, helper.spawnWithNoFreeWill(type, POS), 200));
            Mob target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, POS);
            float health = target.getHealth();
            target.hurt(player.damageSources().playerAttack(player), 1);
            GST.assertTrue(helper, "A player possessing " + type + " should be able to hit", target.getHealth() < health);
            target.discard();
            discard(Possession.endPossession(player));
        }
        helper.succeed();
    }

    private static float bodyHealth(GameTestHelper helper, Player player) {
        Mob body = Possession.getPossessee(player);
        GST.assertNotNull(helper, "The player should be possessing something", body);
        return body.getHealth();
    }

    private static void discard(Mob mob) {
        if (mob != null) mob.discard();
    }
}
