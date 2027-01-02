package com.binaris.wizardry.gametest;

import com.binaris.wizardry.core.gametest.EBTestCentral;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@SuppressWarnings("unused")
public class PossessionTest {
    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void slimeJumpsHigherAndIgnoresFalls(GameTestHelper helper) {
        EBTestCentral.Possession.slimeJumpsHigherAndIgnoresFalls(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void everyCreatureCanHit(GameTestHelper helper) {
        EBTestCentral.Possession.everyCreatureCanHit(helper);
    }
}
