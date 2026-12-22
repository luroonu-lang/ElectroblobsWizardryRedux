package com.binaris.wizardry.gametest;

import com.binaris.wizardry.core.gametest.EBTestCentral;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@SuppressWarnings("unused")
public class GameplayRulesTest {
    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void reachedTiersIncludeLowerOnes(GameTestHelper helper) {
        EBTestCentral.GameplayRules.reachedTiersIncludeLowerOnes(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void alliesCanBeToggled(GameTestHelper helper) {
        EBTestCentral.GameplayRules.alliesCanBeToggled(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void onlyTamedWolvesAreProtected(GameTestHelper helper) {
        EBTestCentral.GameplayRules.onlyTamedWolvesAreProtected(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void arcaneLockCoversDoubleChests(GameTestHelper helper) {
        EBTestCentral.GameplayRules.arcaneLockCoversDoubleChests(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void healingAuraMatchesItsRadius(GameTestHelper helper) {
        EBTestCentral.GameplayRules.healingAuraMatchesItsRadius(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void firebombDirectHitHurtsMore(GameTestHelper helper) {
        EBTestCentral.GameplayRules.firebombDirectHitHurtsMore(helper);
    }

    @GameTest(template = "ebwizardry:spell_arena", batch = "castwithoutcaster")
    public static void spellsCastWithoutCaster(GameTestHelper helper) {
        EBTestCentral.GameplayRules.spellsCastWithoutCaster(helper);
    }
}
