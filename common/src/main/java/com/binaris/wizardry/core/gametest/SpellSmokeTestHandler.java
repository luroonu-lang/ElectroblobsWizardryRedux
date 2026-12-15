package com.binaris.wizardry.core.gametest;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.util.RegistryUtils;
import com.binaris.wizardry.core.EBLogger;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/// Casts every spell in a small arena and logs the spells that leave no trace, to find spells that do nothing.
///
/// One test runs per element and aiming scenario. Each test casts its element's spells one after another: it resets
/// the arena, spawns a fresh caster and a husk to aim at, casts the spell (holding continuous spells for a while), and
/// compares the arena, the caster and the husk before and after. Each spell produces one `[SpellSmoke]` log line.
///
/// The tests are optional and always succeed: their output is a report, not a pass/fail check, because some spells
/// legitimately need conditions the arena doesn't provide (a stone circle, a remembered location, and so on).
public final class SpellSmokeTestHandler {
    public static final String TEMPLATE = "ebwizardry:spell_arena";
    private static final String[] ELEMENTS = {"magic", "fire", "ice", "lightning", "necromancy", "earth", "sorcery", "healing"};

    /// Arena layout, in relative coordinates. The floor is at y = 1, so things stand at y = 2.
    private static final int SIZE = 21;
    private static final int HEIGHT = 8;
    private static final Vec3 CASTER_POS = new Vec3(10.5, 2, 5.5);
    private static final Vec3 TARGET_POS = new Vec3(10.5, 2, 10.5);

    /// How long a continuous spell is held for.
    private static final int CAST_TICKS = 30;
    /// The arena is compared again this many ticks after the cast started.
    private static final int OBSERVE_TICKS = 45;
    /// Ticks given to each spell, including setup and cleanup.
    private static final int WINDOW = 50;
    private static final int MAX_SPELLS_PER_ELEMENT = 60;

    private enum Scenario {
        TARGET(0), FLOOR(50);

        final float pitch;

        Scenario(float pitch) {
            this.pitch = pitch;
        }
    }

    private SpellSmokeTestHandler() {
    }

    /// Creates the tests. Doesn't touch any registry, since on Fabric tests are created before the mod's own content is
    /// registered: the spells are looked up when each test starts.
    public static Collection<TestFunction> generate() {
        List<TestFunction> tests = new ArrayList<>();
        for (String element : ELEMENTS) {
            for (Scenario scenario : Scenario.values()) {
                String name = "spellsmoke." + element + "." + scenario.name().toLowerCase(Locale.ROOT);
                tests.add(new TestFunction("spellsmoke", name, TEMPLATE, Rotation.NONE,
                        MAX_SPELLS_PER_ELEMENT * WINDOW + 40, 0, false, 1, 1, helper -> run(helper, element, scenario)));
            }
        }
        return tests;
    }

    private static void run(GameTestHelper helper, String elementId, Scenario scenario) {
        List<Spell> spells = RegistryUtils.getSpells(spell -> spell.getElement().getLocation().getPath().equals(elementId));
        List<String> silent = new ArrayList<>();

        for (int i = 0; i < spells.size(); i++) {
            Spell spell = spells.get(i);
            long start = 1 + (long) i * WINDOW;
            Run run = new Run(helper, spell, scenario);

            helper.runAtTickTime(start, run::begin);
            if (!spell.isInstantCast()) {
                for (int t = 1; t <= CAST_TICKS; t++) {
                    int castingTicks = t;
                    helper.runAtTickTime(start + t, () -> run.castContinuous(castingTicks));
                }
                helper.runAtTickTime(start + CAST_TICKS + 1, run::endCast);
            }
            helper.runAtTickTime(start + OBSERVE_TICKS, () -> {
                if (!run.finish()) silent.add(spell.getLocation().getPath());
            });
        }

        helper.runAtTickTime(1 + (long) spells.size() * WINDOW, () -> {
            EBLogger.info("[SpellSmoke] SUMMARY {} {}: {} of {} spells left no trace: {}", elementId,
                    scenario.name().toLowerCase(Locale.ROOT), silent.size(), spells.size(), silent);
            helper.succeed();
        });
    }

    /// One spell being cast in the arena.
    private static final class Run {
        private final GameTestHelper helper;
        private final Spell spell;
        private final Scenario scenario;
        private final SpellModifiers modifiers = new SpellModifiers();

        private ServerPlayer caster;
        private Husk target;
        private Snapshot before;
        private Snapshot afterCast;
        private int successfulCasts;
        private int casts;
        private final List<String> errors = new ArrayList<>();

        Run(GameTestHelper helper, Spell spell, Scenario scenario) {
            this.helper = helper;
            this.spell = spell;
            this.scenario = scenario;
        }

        void begin() {
            resetArena(helper);

            caster = helper.makeMockServerPlayerInLevel();
            Vec3 pos = helper.absoluteVec(CASTER_POS);
            caster.moveTo(pos.x, pos.y, pos.z, 0, scenario.pitch);
            caster.setYHeadRot(0);
            caster.setHealth(caster.getMaxHealth() / 2);
            caster.getFoodData().setFoodLevel(10);
            caster.getFoodData().setSaturation(0);
            caster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(EBItems.NOVICE_WAND.get()));
            caster.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
            caster.getInventory().setItem(2, new ItemStack(Items.BOW));
            caster.getInventory().setItem(3, new ItemStack(Items.IRON_ORE, 4));
            // Some spells remove or move negative effects
            caster.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200));
            caster.addEffect(new MobEffectInstance(EBMobEffects.CURSE_OF_UNDEATH.get(), 1200));

            target = helper.spawnWithNoFreeWill(EntityType.HUSK, TARGET_POS);
            target.setPersistenceRequired();

            before = Snapshot.take(helper, caster, target);

            if (spell.isInstantCast()) {
                cast(0);
            } else {
                castContinuous(0);
            }
            afterCast = Snapshot.take(helper, caster, target);
        }

        void castContinuous(int castingTicks) {
            if (caster == null || caster.isRemoved()) return;
            cast(castingTicks);
        }

        private void cast(int castingTicks) {
            casts++;
            // A mock player is never moved by a client, so the server never works out that it stands on the floor.
            // Spells like leap and the floor constructs need it.
            caster.setOnGround(true);
            try {
                if (spell.cast(new PlayerCastContext(helper.getLevel(), caster, InteractionHand.MAIN_HAND, castingTicks, modifiers))) {
                    successfulCasts++;
                }
            } catch (Throwable t) {
                if (errors.size() < 3) errors.add(t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }

        void endCast() {
            if (caster == null || caster.isRemoved()) return;
            try {
                spell.endCast(new CastContext(helper.getLevel(), caster, CAST_TICKS, modifiers));
            } catch (Throwable t) {
                if (errors.size() < 3) errors.add("endCast " + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }

        /// Logs the result and removes the caster. Returns whether the spell left any trace.
        boolean finish() {
            Snapshot after = Snapshot.take(helper, caster, target);
            Set<String> changes = new TreeSet<>();
            if (afterCast != null) changes.addAll(before.diff(afterCast));
            changes.addAll(before.diff(after));

            EBLogger.info("[SpellSmoke] {} {} {}: cast {}/{}, changes {}{}", spell.getElement().getLocation().getPath(),
                    scenario.name().toLowerCase(Locale.ROOT), spell.getLocation().getPath(), successfulCasts, casts,
                    changes.isEmpty() ? "NONE" : changes, errors.isEmpty() ? "" : ", errors " + errors);

            if (caster != null) helper.getLevel().getServer().getPlayerList().remove(caster);
            caster = null;
            return !changes.isEmpty();
        }
    }

    private static void resetArena(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getEntities((Entity) null, arenaBounds(helper), entity -> !(entity instanceof Player)).forEach(Entity::discard);

        BlockState floor = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                for (int y = 1; y <= HEIGHT; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState expected = y == 1 ? floor : air;
                    if (helper.getBlockState(pos) != expected) helper.setBlock(pos, expected);
                }
            }
        }
        level.setWeatherParameters(6000, 0, false, false);
    }

    private static AABB arenaBounds(GameTestHelper helper) {
        return new AABB(helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(SIZE, HEIGHT + 2, SIZE))).inflate(4);
    }

    /// Everything a spell might change, recorded so two snapshots can be compared.
    private record Snapshot(Map<BlockPos, BlockState> blocks, Map<String, Integer> entities, EntityState caster,
                            EntityState target, boolean targetAlive, boolean raining, boolean thundering,
                            long dayTime, long gameTime, boolean menuOpen) {

        static Snapshot take(GameTestHelper helper, ServerPlayer caster, Husk target) {
            Map<BlockPos, BlockState> blocks = new HashMap<>();
            for (int x = 0; x < SIZE; x++) {
                for (int z = 0; z < SIZE; z++) {
                    for (int y = 1; y <= HEIGHT; y++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        blocks.put(pos, helper.getBlockState(pos));
                    }
                }
            }

            Map<String, Integer> entities = new TreeMap<>();
            helper.getLevel().getEntities((Entity) null, arenaBounds(helper), entity -> entity != caster && entity != target)
                    .forEach(entity -> entities.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), 1, Integer::sum));

            ServerLevel level = helper.getLevel();
            return new Snapshot(blocks, entities, EntityState.of(caster), EntityState.of(target),
                    target != null && target.isAlive(), level.isRaining(), level.isThundering(), level.getDayTime(),
                    level.getGameTime(), caster != null && caster.containerMenu != caster.inventoryMenu);
        }

        List<String> diff(Snapshot other) {
            List<String> changes = new ArrayList<>();
            int changedBlocks = 0;
            Set<String> newBlocks = new TreeSet<>();
            for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
                BlockState now = other.blocks.get(entry.getKey());
                if (now != entry.getValue()) {
                    changedBlocks++;
                    newBlocks.add(BuiltInRegistries.BLOCK.getKey(now.getBlock()).getPath());
                }
            }
            if (changedBlocks > 0) changes.add("blocks:" + changedBlocks + newBlocks);

            Set<String> types = new TreeSet<>(entities.keySet());
            types.addAll(other.entities.keySet());
            for (String type : types) {
                int delta = other.entities.getOrDefault(type, 0) - entities.getOrDefault(type, 0);
                if (delta != 0) changes.add("entity:" + type + (delta > 0 ? "+" : "") + delta);
            }

            if (caster != null && other.caster != null) caster.diff("caster", other.caster, changes);
            if (target != null && other.target != null) target.diff("target", other.target, changes);
            if (targetAlive != other.targetAlive) changes.add("target:died");
            if (raining != other.raining || thundering != other.thundering) changes.add("weather");
            if (other.dayTime - dayTime > other.gameTime - gameTime + 5) changes.add("time");
            if (menuOpen != other.menuOpen) changes.add("menu");
            return changes;
        }
    }

    private record EntityState(Vec3 pos, Vec3 motion, float health, int food, boolean onFire, boolean flying,
                               Set<String> effects, List<String> items) {

        static EntityState of(LivingEntity entity) {
            if (entity == null) return null;
            Set<String> effects = new TreeSet<>();
            for (MobEffectInstance instance : entity.getActiveEffects()) {
                effects.add(BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect()) + "@" + instance.getAmplifier());
            }
            List<String> items = new ArrayList<>();
            int food = 0;
            boolean flying = false;
            if (entity instanceof Player player) {
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    items.add(stack.isEmpty() ? "" : stack.save(new CompoundTag()).toString());
                }
                food = player.getFoodData().getFoodLevel();
                flying = player.getAbilities().flying || player.getAbilities().mayfly;
            }
            return new EntityState(entity.position(), entity.getDeltaMovement(), entity.getHealth(), food,
                    entity.isOnFire(), flying, effects, items);
        }

        void diff(String who, EntityState other, List<String> changes) {
            if (pos.distanceToSqr(other.pos) > 0.01) changes.add(who + ":moved");
            // Creatures standing on the floor always have a small downward motion from gravity, which isn't a change
            double horizontal = Math.pow(motion.x - other.motion.x, 2) + Math.pow(motion.z - other.motion.z, 2);
            if (horizontal > 0.0004 || Math.abs(motion.y - other.motion.y) > 0.15) changes.add(who + ":motion");
            if (Math.abs(health - other.health) > 0.01) changes.add(who + ":health" + (other.health > health ? "+" : "-"));
            if (food != other.food) changes.add(who + ":food");
            if (onFire != other.onFire) changes.add(who + ":fire");
            if (flying != other.flying) changes.add(who + ":flying");
            if (!effects.equals(other.effects)) {
                Set<String> added = new TreeSet<>(other.effects);
                added.removeAll(effects);
                Set<String> removed = new TreeSet<>(effects);
                removed.removeAll(other.effects);
                changes.add(who + ":effects+" + added + "-" + removed);
            }
            if (!items.equals(other.items)) changes.add(who + ":items");
        }
    }
}
