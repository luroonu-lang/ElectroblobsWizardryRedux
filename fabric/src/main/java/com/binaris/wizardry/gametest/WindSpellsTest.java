package com.binaris.wizardry.gametest;

import com.binaris.wizardry.core.gametest.EBTestCentral;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@SuppressWarnings("unused")
public class WindSpellsTest {
    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void barrierDeflectsArrow(GameTestHelper helper) {
        EBTestCentral.WindSpells.barrierDeflectsArrow(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void barrierLetsCasterArrowThrough(GameTestHelper helper) {
        EBTestCentral.WindSpells.barrierLetsCasterArrowThrough(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void windChargeLaunchesCaster(GameTestHelper helper) {
        EBTestCentral.WindSpells.windChargeLaunchesCaster(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void wingsAllowGliding(GameTestHelper helper) {
        EBTestCentral.WindSpells.wingsAllowGliding(helper);
    }
}
