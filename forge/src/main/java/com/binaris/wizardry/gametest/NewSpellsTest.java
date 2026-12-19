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
public class NewSpellsTest {
    @GameTest(template = "empty_3x3x3")
    public static void updraftNeedsAir(GameTestHelper helper) {
        EBTestCentral.NewSpells.updraftNeedsAir(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void transpositionSwapsPlaces(GameTestHelper helper) {
        EBTestCentral.NewSpells.transpositionSwapsPlaces(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void ballLightningZapsNearbyEnemy(GameTestHelper helper) {
        EBTestCentral.NewSpells.ballLightningZapsNearbyEnemy(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void iceMirrorShattersWhenHit(GameTestHelper helper) {
        EBTestCentral.NewSpells.iceMirrorShattersWhenHit(helper);
    }

    @GameTest(template = "empty_3x3x3")
    public static void soulSiphonRefillsWand(GameTestHelper helper) {
        EBTestCentral.NewSpells.soulSiphonRefillsWand(helper);
    }
}
