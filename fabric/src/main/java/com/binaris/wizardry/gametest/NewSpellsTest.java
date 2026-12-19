package com.binaris.wizardry.gametest;

import com.binaris.wizardry.core.gametest.EBTestCentral;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@SuppressWarnings("unused")
public class NewSpellsTest {
    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void updraftNeedsAir(GameTestHelper helper) {
        EBTestCentral.NewSpells.updraftNeedsAir(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void transpositionSwapsPlaces(GameTestHelper helper) {
        EBTestCentral.NewSpells.transpositionSwapsPlaces(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void ballLightningZapsNearbyEnemy(GameTestHelper helper) {
        EBTestCentral.NewSpells.ballLightningZapsNearbyEnemy(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void iceMirrorShattersWhenHit(GameTestHelper helper) {
        EBTestCentral.NewSpells.iceMirrorShattersWhenHit(helper);
    }

    @GameTest(template = "ebwizardry:empty_3x3x3")
    public static void soulSiphonRefillsWand(GameTestHelper helper) {
        EBTestCentral.NewSpells.soulSiphonRefillsWand(helper);
    }
}
