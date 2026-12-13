package com.binaris.wizardry.setup.registries;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.content.worldgen.LibraryRuinsProcessor;
import com.binaris.wizardry.content.worldgen.UndergroundLibraryStructure;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;

/// Custom structure types and structure processor types. The structures themselves are data driven, see
/// `data/ebwizardry/worldgen`.
public final class EBStructureTypes {
    public static final StructureType<UndergroundLibraryStructure> UNDERGROUND_LIBRARY_RUINS = () -> UndergroundLibraryStructure.CODEC;
    public static final StructureProcessorType<LibraryRuinsProcessor> LIBRARY_RUINS_PROCESSOR = () -> LibraryRuinsProcessor.CODEC;

    private EBStructureTypes() {
    }

    public static void registerStructureTypes(RegisterFunction<StructureType<?>> function) {
        function.register(BuiltInRegistries.STRUCTURE_TYPE, WizardryMainMod.location("underground_library_ruins"), UNDERGROUND_LIBRARY_RUINS);
    }

    public static void registerProcessorTypes(RegisterFunction<StructureProcessorType<?>> function) {
        function.register(BuiltInRegistries.STRUCTURE_PROCESSOR, WizardryMainMod.location("library_ruins"), LIBRARY_RUINS_PROCESSOR);
    }
}
