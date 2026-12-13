package com.binaris.wizardry.content.worldgen;

import com.binaris.wizardry.setup.registries.EBStructureTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/// Port of 1.12's `WorldGenUndergroundLibraryRuins` placement (`WorldGenUndergroundStructure#attemptPosition`): a
/// small ruined library buried between y 20 and 59 that can only be reached through a cave. A spot is valid when the
/// whole floor is solid and there is at least one gap at floor level in the walls (but only a few, so it isn't just
/// sitting in an open cavern).
///
/// Structures are placed before the terrain exists, so the check reads the terrain noise instead of the world. That
/// covers the noise caves (most of the caves since 1.18) but not the carved ones; [LibraryRuinsProcessor] takes care of
/// those by leaving cave space open when the ruin is placed.
///
/// The ruin is a single template piece using the vanilla jigsaw piece type, so nothing else needs registering for it.
public class UndergroundLibraryStructure extends Structure {
    public static final Codec<UndergroundLibraryStructure> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.listOf().fieldOf("templates").forGetter(s -> s.templates),
            StructureProcessorType.LIST_CODEC.fieldOf("processors").forGetter(s -> s.processors),
            Codec.INT.optionalFieldOf("min_y", 20).forGetter(s -> s.minY),
            Codec.INT.optionalFieldOf("max_y", 59).forGetter(s -> s.maxY)
    ).apply(instance, UndergroundLibraryStructure::new));

    /// Different (x, z) positions tried within the chunk; every floor height in range is tried at each
    private static final int POSITION_ATTEMPTS = 3;
    /// Distance between the sampled columns along the edge of the ruin
    private static final int EDGE_SAMPLE_SPACING = 2;
    /// Most edge samples that may open into a cave, so the ruin doesn't end up in the middle of a cavern
    private static final int MAX_ENTRANCES = 3;

    private final List<ResourceLocation> templates;
    private final Holder<StructureProcessorList> processors;
    private final int minY;
    private final int maxY;

    public UndergroundLibraryStructure(StructureSettings settings, List<ResourceLocation> templates,
                                       Holder<StructureProcessorList> processors, int minY, int maxY) {
        super(settings);
        this.templates = templates;
        this.processors = processors;
        this.minY = minY;
        this.maxY = maxY;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (templates.isEmpty() || maxY < minY) return Optional.empty();

        RandomSource random = context.random();
        ResourceLocation location = templates.get(random.nextInt(templates.size()));
        StructureTemplate template = context.structureTemplateManager().getOrCreate(location);
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) return Optional.empty();

        Rotation rotation = Rotation.getRandom(random);
        // Where the ruin ends up relative to the template's origin once rotated
        BoundingBox localBox = template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), BlockPos.ZERO);
        ChunkPos chunkPos = context.chunkPos();

        for (int attempt = 0; attempt < POSITION_ATTEMPTS; attempt++) {
            int centreX = chunkPos.getMinBlockX() + random.nextInt(16);
            int centreZ = chunkPos.getMinBlockZ() + random.nextInt(16);
            int originX = centreX - localBox.minX() - localBox.getXSpan() / 2;
            int originZ = centreZ - localBox.minZ() - localBox.getZSpan() / 2;

            int floorY = findFloorY(context, localBox.moved(originX, 0, originZ), random);
            if (floorY == Integer.MIN_VALUE) continue;

            BlockPos origin = new BlockPos(originX, floorY, originZ);
            BoundingBox box = localBox.moved(originX, floorY, originZ);
            StructurePoolElement element = StructurePoolElement.single(location.toString(), processors)
                    .apply(StructureTemplatePool.Projection.RIGID);

            return Optional.of(new GenerationStub(new BlockPos(centreX, floorY + 1, centreZ), builder ->
                    builder.addPiece(new PoolElementStructurePiece(context.structureTemplateManager(), element,
                            origin, 0, rotation, box))));
        }

        return Optional.empty();
    }

    /// Picks a random floor height in range where the ruin fits, or [Integer#MIN_VALUE] if there is none. The floor is
    /// the bottom layer of the template, and an entrance is a sampled edge column with two blocks of air above it.
    private int findFloorY(GenerationContext context, BoundingBox footprint, RandomSource random) {
        List<NoiseColumn> edge = new ArrayList<>();
        for (int x = footprint.minX(); x <= footprint.maxX(); x += EDGE_SAMPLE_SPACING) {
            edge.add(column(context, x, footprint.minZ()));
            edge.add(column(context, x, footprint.maxZ()));
        }
        for (int z = footprint.minZ() + EDGE_SAMPLE_SPACING; z < footprint.maxZ(); z += EDGE_SAMPLE_SPACING) {
            edge.add(column(context, footprint.minX(), z));
            edge.add(column(context, footprint.maxX(), z));
        }
        BlockPos centre = footprint.getCenter();
        NoiseColumn middle = column(context, centre.getX(), centre.getZ());

        IntList candidates = new IntArrayList();

        for (int y = minY; y <= maxY; y++) {
            if (!isSolid(middle.getBlock(y))) continue;

            int entrances = 0;
            boolean solidFloor = true;

            for (NoiseColumn column : edge) {
                if (!isSolid(column.getBlock(y))) {
                    solidFloor = false;
                    break;
                }
                if (column.getBlock(y + 1).isAir() && column.getBlock(y + 2).isAir()) entrances++;
            }

            if (solidFloor && entrances > 0 && entrances <= MAX_ENTRANCES) candidates.add(y);
        }

        return candidates.isEmpty() ? Integer.MIN_VALUE : candidates.getInt(random.nextInt(candidates.size()));
    }

    private static NoiseColumn column(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
    }

    /// The terrain noise only gives stone (or the dimension's default block), fluids and air
    private static boolean isSolid(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty();
    }

    @Override
    public StructureType<?> type() {
        return EBStructureTypes.UNDERGROUND_LIBRARY_RUINS;
    }
}
