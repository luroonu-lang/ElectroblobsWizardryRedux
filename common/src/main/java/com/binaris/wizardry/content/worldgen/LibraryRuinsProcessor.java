package com.binaris.wizardry.content.worldgen;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.content.block.BookShelfBlock;
import com.binaris.wizardry.setup.registries.EBBlocks;
import com.binaris.wizardry.setup.registries.EBStructureTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/// Port of the chain of template processors that 1.12's library ruin generators (`WorldGenLibraryRuins` and
/// `WorldGenUndergroundLibraryRuins`) applied to their templates, in the same order:
///
/// 1. (Underground only) skip every block that would fill in a cave, except the altar, receptacles and bookshelves,
///    so the ruin looks like it has been cut open by the cave instead of plugging it.
/// 2. Swap cobblestone for stone bricks, with a chance that is rolled once per ruin.
/// 3. Swap the oak blocks for the wood type of the biome.
/// 4. Turn cobblestone and stone bricks mossy, more often near the floor.
/// 5. Crack some of the stone bricks.
///
/// Every roll is seeded from the block's position (and the per-ruin roll from the ruin's position), so the result is
/// the same whichever chunk places a given part of the ruin.
public class LibraryRuinsProcessor extends StructureProcessor {
    public static final Codec<LibraryRuinsProcessor> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0, 1).fieldOf("mossiness").forGetter(p -> p.mossiness),
            Codec.BOOL.optionalFieldOf("keep_caves_open", false).forGetter(p -> p.keepCavesOpen)
    ).apply(instance, LibraryRuinsProcessor::new));

    /// How much less likely moss becomes for each block above the floor
    private static final float MOSS_HEIGHT_FALLOFF = 0.04f;
    /// Chance for each stone brick to be cracked
    private static final float CRACK_CHANCE = 0.1f;

    private final float mossiness;
    private final boolean keepCavesOpen;

    public LibraryRuinsProcessor(float mossiness, boolean keepCavesOpen) {
        this.mossiness = mossiness;
        this.keepCavesOpen = keepCavesOpen;
    }

    @Nullable
    @Override
    public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos,
                                                             StructureTemplate.StructureBlockInfo blockInfo,
                                                             StructureTemplate.StructureBlockInfo relativeBlockInfo,
                                                             StructurePlaceSettings settings) {
        BlockPos worldPos = relativeBlockInfo.pos();
        BlockState state = relativeBlockInfo.state();

        // Blocks outside the chunk being generated won't be placed now, and that part of the world may not be readable
        BoundingBox box = settings.getBoundingBox();
        if (box != null && !box.isInside(worldPos)) return relativeBlockInfo;

        if (keepCavesOpen && !isKeptInCaves(state) && level.getBlockState(worldPos).isAir()) return null;

        RandomSource ruinRandom = RandomSource.create(Mth.getSeed(offset));
        RandomSource random = RandomSource.create(Mth.getSeed(worldPos));
        float stoneBrickChance = ruinRandom.nextFloat();

        if (random.nextFloat() > stoneBrickChance) state = toStoneBrick(state);

        state = withWoodType(state, getWoodType(level.getBiome(offset)));

        float mossChance = mossiness - MOSS_HEIGHT_FALLOFF * (worldPos.getY() - (offset.getY() + 1));
        if (random.nextFloat() < mossChance) {
            if (state.is(Blocks.COBBLESTONE)) state = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            else if (state.is(Blocks.STONE_BRICKS)) state = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }

        if (state.is(Blocks.STONE_BRICKS) && random.nextFloat() < CRACK_CHANCE) {
            state = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }

        return state == relativeBlockInfo.state() ? relativeBlockInfo
                : new StructureTemplate.StructureBlockInfo(worldPos, state, relativeBlockInfo.nbt());
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return EBStructureTypes.LIBRARY_RUINS_PROCESSOR;
    }

    /// The blocks that 1.12 kept even where a cave runs through the ruin, so there is still something to find
    private static boolean isKeptInCaves(BlockState state) {
        return state.is(EBBlocks.IMBUEMENT_ALTAR.get()) || state.is(EBBlocks.RECEPTACLE.get())
                || state.is(EBBlocks.WALL_RECEPTACLE.get()) || state.getBlock() instanceof BookShelfBlock;
    }

    /// In 1.12 the "stone" stairs and slabs of the templates were really cobblestone, which the data fixer turns into
    /// the cobblestone variants
    private static BlockState toStoneBrick(BlockState state) {
        if (state.is(Blocks.COBBLESTONE)) return Blocks.STONE_BRICKS.defaultBlockState();
        if (state.is(Blocks.COBBLESTONE_SLAB)) return copyProperties(state, Blocks.STONE_BRICK_SLAB.defaultBlockState());
        if (state.is(Blocks.COBBLESTONE_STAIRS)) return copyProperties(state, Blocks.STONE_BRICK_STAIRS.defaultBlockState());
        return state;
    }

    /// Same choices as 1.12's `BlockUtils.getBiomeWoodVariant`
    private static String getWoodType(Holder<Biome> biome) {
        if (biome.is(BiomeTags.IS_TAIGA)) return "spruce";
        if (biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) return "birch";
        if (biome.is(BiomeTags.IS_JUNGLE)) return "jungle";
        if (biome.is(BiomeTags.IS_SAVANNA)) return "acacia";
        if (biome.is(Biomes.DARK_FOREST)) return "dark_oak";
        return "oak";
    }

    /// Swaps an oak block (vanilla or wizardry) for the same block in another wood, keeping its properties. Blocks that
    /// have no variant in that wood are left as they are.
    private static BlockState withWoodType(BlockState state, String woodType) {
        if (woodType.equals("oak")) return state;

        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String namespace = id.getNamespace();
        if (!namespace.equals("minecraft") && !namespace.equals(WizardryMainMod.MOD_ID)) return state;

        String path = id.getPath();
        String newPath;
        if (path.startsWith("oak_")) newPath = woodType + path.substring("oak".length());
        else if (path.equals("gilded_oak_wood")) newPath = "gilded_" + woodType + "_wood";
        else return state;

        Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(namespace, newPath));
        return block.map(b -> copyProperties(state, b.defaultBlockState())).orElse(state);
    }

    private static BlockState copyProperties(BlockState from, BlockState to) {
        for (Property<?> property : from.getProperties()) {
            if (to.hasProperty(property)) to = copyProperty(from, to, property);
        }
        return to;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(BlockState from, BlockState to, Property<T> property) {
        return to.setValue(property, from.getValue(property));
    }
}
