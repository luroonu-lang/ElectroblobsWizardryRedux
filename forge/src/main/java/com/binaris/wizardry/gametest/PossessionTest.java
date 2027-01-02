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
public class PossessionTest {
    @GameTest(template = "empty_3x3x3")
    public static void slimeJumpsHigherAndIgnoresFalls(GameTestHelper helper) {
        EBTestCentral.Possession.slimeJumpsHigherAndIgnoresFalls(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void everyCreatureCanHit(GameTestHelper helper) {
        EBTestCentral.Possession.everyCreatureCanHit(helper);
    }
}
