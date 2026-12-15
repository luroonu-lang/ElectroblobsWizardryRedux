package com.binaris.wizardry.gametest;

import com.binaris.wizardry.core.gametest.SpellSmokeTestHandler;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

import java.util.Collection;

/// Casts every spell and logs the ones that leave no trace. See [SpellSmokeTestHandler].
@SuppressWarnings("unused")
public class SpellSmokeTest {

    @GameTestGenerator
    public static Collection<TestFunction> spellSmoke() {
        return SpellSmokeTestHandler.generate();
    }
}
