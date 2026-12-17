package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.setup.registries.EBTags;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;

/// Points the caster towards the most valuable ore nearby (any block in the `ebwizardry:divination_ores` tag). The
/// stronger the "signal", the stronger the chat message and particle hint; a very strong signal also nudges the caster.
/// Potency makes valuable ores weigh more than close ones.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry. The ore whitelist config of the original is replaced by the
/// block tag, and an ore's value is estimated from its smelting experience (vanilla has no per-block XP drop query).
public class Divination extends Spell {
    private static final float NUDGE_SPEED = 0.2f;
    /// Value given to ores without a smelting recipe (for example magic crystal ore).
    private static final float DEFAULT_ORE_XP = 2;

    /// The different 'signal strengths', which mean different chat readouts and effects.
    protected enum Strength {
        NOTHING("nothing", -1),
        WEAK("weak", 0),
        MODERATE("moderate", 0.25f),
        STRONG("strong", 0.5f),
        VERY_STRONG("very_strong", 0.75f);

        final String key;
        final float minWeight;

        Strength(String key, float minWeight) {
            this.key = key;
            this.minWeight = minWeight;
        }

        static Strength forWeight(float weight) {
            Strength result = NOTHING;
            for (Strength s : values()) if (s.minWeight < weight) result = s;
            return result;
        }
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level world = ctx.world();
        double range = ctx.modifiers().get(SpellModifiers.RANGE, property(DefaultProperties.RANGE));
        float potency = ctx.modifiers().getFactor(SpellModifiers.POTENCY);

        List<BlockPos> sphere = BlockUtil.getBlockSphere(caster.blockPosition(), range);
        sphere.removeIf(b -> !world.getBlockState(b).is(EBTags.DIVINATION_ORES));

        Strength strength = Strength.NOTHING;
        Direction direction = Direction.DOWN; // Doesn't matter what this is

        if (!sphere.isEmpty()) {
            BlockPos target = sphere.stream().max(Comparator.comparingDouble(b -> weight(world, caster, b, range, potency))).get();
            direction = Direction.getNearest((float) (target.getX() + 0.5 - caster.getX()),
                    (float) (target.getY() + 0.5 - (caster.getY() + caster.getEyeHeight())),
                    (float) (target.getZ() + 0.5 - caster.getZ()));
            strength = Strength.forWeight(weight(world, caster, target, range, potency));
        }

        if (!world.isClientSide) {
            String base = "spell." + getLocation().getNamespace() + "." + getLocation().getPath() + ".";
            caster.displayClientMessage(Component.translatable(base + strength.key,
                    Component.translatable(base + relativise(direction, caster))), false);
        } else {
            switch (strength) {
                case MODERATE -> spawnHintParticles(world, caster, 3, direction);
                case STRONG -> spawnHintParticles(world, caster, 8, direction);
                case VERY_STRONG -> {
                    spawnHintParticles(world, caster, 12, direction);
                    caster.push(direction.getStepX() * NUDGE_SPEED, direction.getStepY() * NUDGE_SPEED,
                            direction.getStepZ() * NUDGE_SPEED);
                }
                default -> {
                }
            }
        }

        this.playSound(world, caster, ctx.castingTicks(), -1);
        return true;
    }

    /// Converts an absolute direction into one relative to where the caster is facing, as a lang key suffix.
    private static String relativise(Direction direction, Player caster) {
        if (direction == Direction.UP) return "up";
        if (direction == Direction.DOWN) return "down";
        Direction facing = caster.getDirection();
        if (direction == facing) return "front";
        if (direction == facing.getOpposite()) return "back";
        return direction == facing.getClockWise() ? "right" : "left";
    }

    private static void spawnHintParticles(Level world, Player caster, int count, Direction direction) {
        Vec3 vec = Vec3.atCenterOf(caster.blockPosition().above().relative(direction, 2));
        for (int i = 0; i < count; i++) {
            ParticleBuilder.create(EBParticles.FLASH, world.random, vec.x, vec.y, vec.z, 0.7, false)
                    .time(20 + world.random.nextInt(5)).color(0.6f + world.random.nextFloat() * 0.4f,
                            0.6f + world.random.nextFloat() * 0.4f, 0.6f + world.random.nextFloat() * 0.4f)
                    .scale(0.3f).spawn(world);
        }
    }

    /// How strongly an ore pulls the wand: closer is stronger, and with potency, more valuable ores pull harder.
    protected static float weight(Level world, Player caster, BlockPos pos, double range, float potency) {
        float weightModifier = potency - 1;
        float xp = 4 * smeltingExperience(world, pos);
        if (xp == 0) xp = DEFAULT_ORE_XP;
        double distance = Math.sqrt(caster.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
        return (float) (1 - distance / range + 0.2 * weightModifier * xp);
    }

    private static float smeltingExperience(Level world, BlockPos pos) {
        ItemStack stack = new ItemStack(world.getBlockState(pos).getBlock());
        if (stack.isEmpty()) return 0;
        return world.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(stack), world)
                .map(AbstractCookingRecipe::getExperience).orElse(0f);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.THRUST, 35, 0, 80)
                .add(DefaultProperties.RANGE, 8F)
                .build();
    }
}
