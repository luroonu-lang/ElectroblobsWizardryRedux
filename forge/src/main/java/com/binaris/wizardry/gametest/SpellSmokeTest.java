package com.binaris.wizardry.gametest;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.core.gametest.SpellSmokeTestHandler;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraftforge.gametest.GameTestHolder;

import java.util.Collection;

/// Casts every spell and logs the ones that leave no trace. See [SpellSmokeTestHandler].
@SuppressWarnings("unused")
@GameTestHolder(WizardryMainMod.MOD_ID)
public class SpellSmokeTest {

    @GameTestGenerator
    public static Collection<TestFunction> spellSmoke() {
        return SpellSmokeTestHandler.generate();
    }
}
