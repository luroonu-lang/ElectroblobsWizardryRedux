package com.binaris.wizardry.gametest;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.core.gametest.EBTestCentral;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@SuppressWarnings("unused")
@PrefixGameTestTemplate(false)
@GameTestHolder(WizardryMainMod.MOD_ID)
public class GameplayRulesTest {
    @GameTest(template = "empty_3x3x3")
    public static void reachedTiersIncludeLowerOnes(GameTestHelper helper) {
        EBTestCentral.GameplayRules.reachedTiersIncludeLowerOnes(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void alliesCanBeToggled(GameTestHelper helper) {
        EBTestCentral.GameplayRules.alliesCanBeToggled(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void onlyTamedWolvesAreProtected(GameTestHelper helper) {
        EBTestCentral.GameplayRules.onlyTamedWolvesAreProtected(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void arcaneLockCoversDoubleChests(GameTestHelper helper) {
        EBTestCentral.GameplayRules.arcaneLockCoversDoubleChests(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void healingAuraMatchesItsRadius(GameTestHelper helper) {
        EBTestCentral.GameplayRules.healingAuraMatchesItsRadius(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void firebombDirectHitHurtsMore(GameTestHelper helper) {
        EBTestCentral.GameplayRules.firebombDirectHitHurtsMore(helper);
    }

    @GameTest(template = "spell_arena", batch = "castwithoutcaster")
    public static void spellsCastWithoutCaster(GameTestHelper helper) {
        EBTestCentral.GameplayRules.spellsCastWithoutCaster(helper);
    }
}
