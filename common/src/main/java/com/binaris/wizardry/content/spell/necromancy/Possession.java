package com.binaris.wizardry.content.spell.necromancy;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.ISpellVar;
import com.binaris.wizardry.api.content.data.IStoredSpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.SpellVar;
import com.binaris.wizardry.api.content.data.StoredSpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.event.EBLivingDeathEvent;
import com.binaris.wizardry.api.content.event.EBLivingHurtEvent;
import com.binaris.wizardry.api.content.event.EBPlayerBreakBlockEvent;
import com.binaris.wizardry.api.content.event.EBPlayerInteractEntityEvent;
import com.binaris.wizardry.api.content.event.EBPlayerUseBlockEvent;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.client.ScreenOverlays;
import com.binaris.wizardry.content.entity.living.IceWraith;
import com.binaris.wizardry.content.entity.living.LightningWraith;
import com.binaris.wizardry.content.entity.living.ShadowWraith;
import com.binaris.wizardry.content.entity.living.StormElemental;
import com.binaris.wizardry.content.entity.projectile.DarknessOrbEntity;
import com.binaris.wizardry.content.entity.projectile.IceShardEntity;
import com.binaris.wizardry.content.entity.projectile.LightningDiscEntity;
import com.binaris.wizardry.content.entity.projectile.MagicFireballEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.core.networking.c2s.ControlInputPacketC2S;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.EBTags;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/// The caster takes over the body of the target creature for a while: they take its size, speed and abilities (spiders
/// climb walls, chickens float down, flying creatures fly, fire-immune ones don't burn, slimes and rabbits jump higher,
/// aquatic creatures swim fast, cats don't take fall damage, wither skeletons wither what they hit...), mobs that
/// wouldn't attack the creature leave them alone, and right-clicking makes ranged creatures shoot (endermen teleport and
/// evokers summon fangs). Damage goes to the possessed body and half of it to the caster too. Sneaking, or the timer
/// running out, ends the possession and releases the creature.
///
/// Differences from the 1.12.2 version:
/// - The caster's inventory is kept and locked (items can't be used, blocks can't be broken or used) instead of being
///   swapped for the creature's held item, so nothing can be lost if something goes wrong. Skeletons and strays shoot
///   arrows with right click instead of using a bow, and melee damage is always the creature's own attack damage.
/// - The possessed creature is stored as NBT in the caster's spell data, so it survives logging out or a restart. The
///   saved copy is brought up to date every time the body is hurt, and if the body dies (dropping its loot) the
///   possession ends right away, so logging out can never bring back a body, or the items it carried, that are gone.
/// - The possession shader isn't ported; dark particles surround the caster instead.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Possession extends RaySpell {
    /// The health (in half-hearts) at or below which the possessor is forced out of the possessed body.
    public static final SpellProperty<Float> CRITICAL_HEALTH = SpellProperty.floatProperty("critical_health", 1F);

    private static final int PROJECTILE_COOLDOWN = 30;
    /// The cooldown after a right-click spell (an enderman's teleport, an evoker's fangs...), longer than for projectiles.
    private static final int SPELL_COOLDOWN = 60;
    /// The push given every tick to an aquatic creature swimming forwards, and the speed it stops adding at.
    private static final double SWIM_BOOST = 0.03;
    private static final double MAX_SWIM_SPEED = 0.7;
    private static final double TARGET_RESET_RADIUS = 16;
    /// The movement speed of most mobs, which corresponds to the player's normal walking speed.
    private static final double TYPICAL_MOB_SPEED = 0.25;

    /// The possessed creature, saved with its id so it can be recreated on either side. Synced so the client can
    /// render it and size the player to match.
    public static final IStoredSpellVar<CompoundTag> POSSESSEE_KEY = StoredSpellVar.ofNBT("possessee", VarPersistence.ALWAYS).setSynced();
    public static final IStoredSpellVar<Integer> TIMER_KEY = StoredSpellVar.ofInt("possessionTimer", VarPersistence.ALWAYS).setSynced().withTicker(Possession::update);
    public static final ISpellVar<Integer> SHOOT_COOLDOWN_KEY = new SpellVar<Integer>(VarPersistence.NEVER).withTicker((p, n) -> n == null ? 0 : Math.max(n - 1, 0));

    /// Key in the possessee's saved data for the effects the player already had when the possession started.
    private static final String POSSESSOR_EFFECTS_TAG = "ebwizardry:PossessorEffects";

    private static final UUID SPEED_MODIFIER = UUID.fromString("f65cfcaf-e7ec-4dfb-aa6c-711735d007e3");
    private static final UUID KNOCKBACK_MODIFIER = UUID.fromString("05529535-9bcf-42bb-8822-45f5ce6a8f08");

    // The live instance of each possessed creature, one map per side as they're used from different threads
    private static final Map<Player, Mob> SERVER_POSSESSEES = new WeakHashMap<>();
    private static final Map<Player, Mob> CLIENT_POSSESSEES = new WeakHashMap<>();

    private static final Map<Class<? extends Mob>, BiConsumer<Mob, Player>> ABILITIES = new LinkedHashMap<>();
    private static final Map<Class<? extends Mob>, Function<Player, ? extends Projectile>> PROJECTILES = new LinkedHashMap<>();
    private static final Map<Class<? extends Mob>, Supplier<Spell>> SPELLS = new LinkedHashMap<>();
    private static final Map<Class<? extends Mob>, BiConsumer<Player, LivingEntity>> MELEE_EFFECTS = new LinkedHashMap<>();
    private static final Map<Class<? extends Mob>, Float> JUMP_MULTIPLIERS = new LinkedHashMap<>();

    static {
        addAbility(Spider.class, (spider, player) -> {
            if (player.horizontalCollision) player.setDeltaMovement(player.getDeltaMovement().x, 0.2, player.getDeltaMovement().z);
        });
        addAbility(Chicken.class, (chicken, player) -> {
            if (!player.onGround() && player.getDeltaMovement().y < 0) player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0.6, 1));
            if (player.level().isClientSide) flapWings(chicken, player.onGround());
        });
        // A bat possessed while hanging from the ceiling would be drawn upside down all the time
        addAbility(Bat.class, (bat, player) -> {
            if (bat.isResting()) bat.setResting(false);
        });
        addAbility(Mob.class, (mob, player) -> {
            if (mob.fireImmune()) player.clearFire();
            if (mob.canBreatheUnderwater()) player.setAirSupply(player.getMaxAirSupply());
            // The player's own client moves them, so this only does anything there (zza is the forward input)
            if (isAquatic(mob) && player.isInWater() && player.zza > 0 && player.getDeltaMovement().length() < MAX_SWIM_SPEED) {
                player.setDeltaMovement(player.getDeltaMovement().add(player.getLookAngle().scale(SWIM_BOOST)));
            }
        });

        addMeleeEffect(WitherSkeleton.class, (player, target) -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 200), player));
        addMeleeEffect(Husk.class, (player, target) -> target.addEffect(new MobEffectInstance(MobEffects.HUNGER, 140), player));
        addMeleeEffect(CaveSpider.class, (player, target) -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 140), player));
        addMeleeEffect(Bee.class, (player, target) -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 200), player));
        addMeleeEffect(IronGolem.class, (player, target) -> {
            target.setDeltaMovement(target.getDeltaMovement().add(0, 0.4, 0)); // Iron golems throw what they hit into the air
            target.hurtMarked = true;
        });

        addJumpMultiplier(Slime.class, 1.5f); // Magma cubes too
        addJumpMultiplier(Rabbit.class, 1.4f);
        addJumpMultiplier(Frog.class, 1.5f);
        addJumpMultiplier(Goat.class, 1.5f);

        addSpell(EnderMan.class, () -> Spells.BLINK);
        addSpell(Evoker.class, () -> Spells.FANGS);
        addSpell(LightningWraith.class, () -> Spells.ARC);

        // More specific classes first, the first match is used
        addProjectile(Stray.class, player -> {
            Arrow arrow = createArrow(player);
            arrow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600));
            return arrow;
        });
        addProjectile(Skeleton.class, Possession::createArrow);
        addProjectile(Pillager.class, Possession::createArrow);
        addProjectile(SnowGolem.class, player -> {
            Snowball snowball = new Snowball(player.level(), player);
            snowball.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.6f, 1);
            return snowball;
        });
        // The wraiths and the storm elemental extend Blaze, so they must come before it
        addProjectile(IceWraith.class, player -> {
            IceShardEntity shard = new IceShardEntity(player.level());
            shard.aim(player, 1.6f);
            return shard;
        });
        addProjectile(ShadowWraith.class, player -> {
            DarknessOrbEntity orb = new DarknessOrbEntity(player.level());
            orb.aim(player, 1.6f);
            return orb;
        });
        addProjectile(StormElemental.class, player -> {
            LightningDiscEntity disc = new LightningDiscEntity(player.level());
            disc.aim(player, 1.6f);
            return disc;
        });
        addProjectile(Blaze.class, player -> {
            MagicFireballEntity fireball = new MagicFireballEntity(player.level());
            fireball.aim(player, 1.6f);
            return fireball;
        });
        addProjectile(Ghast.class, player -> {
            Vec3 look = player.getLookAngle();
            LargeFireball fireball = new LargeFireball(player.level(), player, look.x, look.y, look.z, 1);
            fireball.setPos(player.getX() + look.x, player.getEyeY() + look.y, player.getZ() + look.z);
            return fireball;
        });
        addProjectile(Witch.class, player -> {
            Potion[] potions = {Potions.HARMING, Potions.POISON, Potions.SLOWNESS, Potions.WEAKNESS};
            ThrownPotion potion = new ThrownPotion(player.level(), player);
            potion.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), potions[player.getRandom().nextInt(potions.length)]));
            potion.shootFromRotation(player, player.getXRot(), player.getYRot(), -20, 0.75f, 1);
            return potion;
        });
    }

    public Possession() {
        Services.OBJECT_DATA.spellStoredVariables(POSSESSEE_KEY, TIMER_KEY);
    }

    @Override
    public boolean canCastByEntity() {
        return false;
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    /// Other mods (or addons) can add an ability: something that happens every tick while a creature of the given type
    /// is possessed.
    @SuppressWarnings("unchecked")
    public static <T extends Mob> void addAbility(Class<T> type, BiConsumer<T, Player> ability) {
        ABILITIES.put(type, (BiConsumer<Mob, Player>) ability);
    }

    /// Other mods (or addons) can add the projectile shot by right-clicking while possessing a creature of the given type.
    /// The factory must return an aimed projectile; it is spawned afterwards.
    public static void addProjectile(Class<? extends Mob> type, Function<Player, ? extends Projectile> factory) {
        PROJECTILES.put(type, factory);
    }

    /// Other mods (or addons) can add the spell cast by right-clicking while possessing a creature of the given type. It's
    /// checked before the projectiles.
    public static void addSpell(Class<? extends Mob> type, Supplier<Spell> spell) {
        SPELLS.put(type, spell);
    }

    /// Other mods (or addons) can add something that happens to whatever a player possessing a creature of the given type
    /// hits in melee, on top of the creature's attack damage.
    public static void addMeleeEffect(Class<? extends Mob> type, BiConsumer<Player, LivingEntity> effect) {
        MELEE_EFFECTS.put(type, effect);
    }

    /// Other mods (or addons) can make players jump higher (or lower) while possessing a creature of the given type.
    public static void addJumpMultiplier(Class<? extends Mob> type, float multiplier) {
        JUMP_MULTIPLIERS.put(type, multiplier);
    }

    /// The registered value for the creature's type: an exact match first, then the first registered superclass.
    private static <V> @Nullable V findFor(Map<Class<? extends Mob>, V> map, Mob mob) {
        V value = map.get(mob.getClass());
        if (value != null) return value;
        for (Map.Entry<Class<? extends Mob>, V> entry : map.entrySet()) {
            if (entry.getKey().isInstance(mob)) return entry.getValue();
        }
        return null;
    }

    private static Arrow createArrow(Player player) {
        Arrow arrow = new Arrow(player.level(), player);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.6f, 1);
        return arrow;
    }

    // ================================================ Casting ================================================

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof Mob target) || !(ctx.caster() instanceof Player player)) return false;
        if (!canPossess(target) || isPossessing(player) || player.isShiftKeyDown()) return false;

        if (!player.isCreative() && player.getHealth() <= property(CRITICAL_HEALTH)) {
            if (!ctx.world().isClientSide) {
                player.displayClientMessage(Component.translatable(getDescriptionId() + ".insufficienthealth", target.getDisplayName()), true);
            }
            return false;
        }

        if (ctx.world().isClientSide) return true;

        int duration = (int) (property(DefaultProperties.EFFECT_DURATION) * ctx.modifiers().getFactor(SpellModifiers.DURATION));
        return possess(player, target, duration);
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected void playSound(Level world, LivingEntity entity, int castTicks, int duration) {
        // There's no plain cast sound, the possess and end sounds are played by possess() and endPossession()
    }

    /// Whether the given creature can be possessed at all (bosses and blacklisted creatures can't).
    public static boolean canPossess(Mob target) {
        return target.isAlive() && target.canChangeDimensions() && !target.getType().is(EBTags.POSSESSION_BLACKLIST);
    }

    // ================================================ Possession ================================================

    /// Makes the player start possessing the target for the given number of ticks. Server side only.
    ///
    /// @return true if the possession started
    public static boolean possess(Player player, Mob target, int duration) {
        Level level = player.level();
        if (level.isClientSide || player.isShiftKeyDown() || isPossessing(player)) return false;

        target.stopRiding();
        target.ejectPassengers();
        target.setTarget(null);
        // The leash snaps, so the lead isn't lost if the body dies
        if (target.isLeashed()) target.dropLeash(true, true);
        CompoundTag tag = saveMob(target);
        // Remember the effects the player already had, so only the ones picked up while possessing go to the body
        ListTag ownEffects = new ListTag();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect());
            if (id != null) ownEffects.add(StringTag.valueOf(id.toString()));
        }
        tag.put(POSSESSOR_EFFECTS_TAG, ownEffects);

        // The body is a copy made from the saved data, the same as after logging in, so it always behaves the same:
        // if it dies it drops its loot once, and the possession ends there and then
        Mob body = createMob(tag, level);
        if (body == null) return false;
        target.discard(); // The creature lives on inside the player until the possession ends

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        data.setVariable(POSSESSEE_KEY, tag);
        data.setVariable(TIMER_KEY, duration);
        data.sync();
        SERVER_POSSESSEES.put(player, body);

        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.teleport(target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot());
        }
        player.refreshDimensions();
        applyAttributes(player, body);

        if (canFly(body)) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }

        // Mobs are dumb: if a player possesses something they're like "Huh?! Where'd you go?"
        for (Mob creature : EntityUtil.getEntitiesWithinRadius(TARGET_RESET_RADIUS, player.getX(), player.getY(), player.getZ(), level, Mob.class)) {
            if (creature.getTarget() == player && !wouldTarget(creature, body)) creature.setTarget(null);
        }

        playSound(player, EBSounds.SPELL_POSSESSION_POSSESS.get());
        player.displayClientMessage(Component.translatable(Spells.POSSESSION.getDescriptionId() + ".success",
                Component.keybind("key.sneak")), true);
        return true;
    }

    /// Ends the player's possession, releasing the creature where the player is unless it died. Server side only.
    ///
    /// @return the released creature, or null if there was none or it died
    public static @Nullable Mob endPossession(Player player) {
        Level level = player.level();
        if (level.isClientSide) return null;

        Mob victim = getPossessee(player);
        if (victim == null) return null; // Not possessing anything (or it already ended)
        SERVER_POSSESSEES.remove(player);

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        CompoundTag possesseeTag = data.getVariable(POSSESSEE_KEY);
        Set<String> ownEffects = new HashSet<>();
        if (possesseeTag != null) {
            ListTag list = possesseeTag.getList(POSSESSOR_EFFECTS_TAG, Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) ownEffects.add(list.getString(i));
        }
        // Effects picked up while possessing belong to the body; slow time is never transferred
        List<MobEffectInstance> gained = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect());
            if (id != null && !ownEffects.contains(id.toString()) && effect.getEffect() != EBMobEffects.SLOW_TIME.get()) {
                gained.add(new MobEffectInstance(effect));
            }
        }

        data.setVariable(POSSESSEE_KEY, null);
        data.setVariable(TIMER_KEY, 0);
        data.sync();

        removeAttributes(player);
        // Only takes away the flight the body gave, not flight from somewhere else
        if (canFly(victim) && !player.isCreative() && !player.isSpectator()) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        player.refreshDimensions();

        Mob released = null;
        if (victim.getHealth() > 0) {
            released = createMob(saveMob(victim), level);
            if (released != null) {
                released.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
                for (MobEffectInstance effect : gained) released.addEffect(effect);
                // It keeps its UUID, which the level should have forgotten when it was discarded; if not, a new one
                // makes sure the creature is never lost
                if (!level.addFreshEntity(released)) {
                    released.setUUID(UUID.randomUUID());
                    level.addFreshEntity(released);
                }
            }
        }
        for (MobEffectInstance effect : gained) player.removeEffect(effect.getEffect());

        playSound(player, EBSounds.SPELL_POSSESSION_END.get());
        return released;
    }

    /// Returns the creature the player is possessing, or null if none. Keeps the live instance in step with the synced
    /// data, recreating it from NBT if needed (after logging in or changing dimension, or on the client).
    public static @Nullable Mob getPossessee(Player player) {
        Map<Player, Mob> live = player.level().isClientSide ? CLIENT_POSSESSEES : SERVER_POSSESSEES;
        CompoundTag tag = Services.OBJECT_DATA.getSpellManagerData(player).getVariable(POSSESSEE_KEY);
        Mob mob = live.get(player);

        if (tag == null || tag.isEmpty()) {
            if (mob != null) {
                live.remove(player);
                player.refreshDimensions();
                if (player.level().isClientSide) {
                    spawnPossessionParticles(player);
                    ScreenOverlays.playBlinkEffect(player);
                }
            }
            return null;
        }

        if (mob != null && mob.level() != player.level()) {
            // The player changed dimension: the body is made again in the new one from its saved data (which is kept
            // up to date), so anything it drops ends up where the player is
            mob = null;
        }

        if (mob == null) {
            mob = createMob(tag, player.level());
            if (mob == null) {
                live.remove(player);
                // The creature can't be loaded any more (its mod was removed, for example), so the possession is over
                if (!player.level().isClientSide) {
                    SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
                    data.setVariable(POSSESSEE_KEY, null);
                    data.setVariable(TIMER_KEY, 0);
                    data.sync();
                    removeAttributes(player);
                    player.refreshDimensions();
                }
                return null;
            }
            live.put(player, mob);
            if (!player.level().isClientSide) {
                // Attribute modifiers are transient, so they're gone after logging in or a restart, and flight is lost
                // when the game makes a new player object (when leaving the End, for example)
                applyAttributes(player, mob);
                if (canFly(mob) && !player.getAbilities().mayfly && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
                    player.getAbilities().mayfly = true;
                    player.onUpdateAbilities();
                }
            }
            player.refreshDimensions();
            if (player.level().isClientSide) {
                spawnPossessionParticles(player);
                ScreenOverlays.playBlinkEffect(player);
            }
        }
        return mob;
    }

    /// Like [#getPossessee] but only looks at the live instance, without touching the player's data. Used by the
    /// mixins, some of which run while the player is still being constructed.
    public static @Nullable Mob getLivePossessee(Player player) {
        return (player.level().isClientSide ? CLIENT_POSSESSEES : SERVER_POSSESSEES).get(player);
    }

    public static boolean isPossessing(Player player) {
        return getPossessee(player) != null;
    }

    private static Integer update(Player player, Integer timer) {
        if (timer == null) timer = 0;
        Mob possessee = getPossessee(player);
        if (possessee == null) return 0;

        // Updating these won't move the player, but some mob logic and the renderer rely on them
        possessee.setPos(player.getX(), player.getY(), player.getZ());
        possessee.setDeltaMovement(player.getDeltaMovement());
        possessee.setOnGround(player.onGround());
        possessee.tickCount++;

        performAbilities(possessee, player);

        if (player.level().isClientSide) {
            // This runs at the start of the player's tick, when xo already equals x, so the distance walked can't be
            // measured here (the body never moved its legs). The game has already worked out the player's own walk
            // animation, for this and other players alike, so the body copies that.
            possessee.walkAnimation.update(player.walkAnimation.speed(), 1);
            ParticleBuilder.create(EBParticles.DARK_MAGIC, player).color(0.1f, 0, 0.3f).spawn(player.level());
            return timer; // The server does the counting
        }

        if (timer <= 0 || player.isShiftKeyDown() || possessee.getHealth() <= 0) {
            endPossession(player);
            return 0;
        }
        return timer - 1;
    }

    private static void performAbilities(Mob possessee, Player player) {
        ABILITIES.forEach((type, ability) -> {
            if (type.isInstance(possessee)) ability.accept(possessee, player);
        });
    }

    private static boolean canFly(Mob mob) {
        return mob instanceof FlyingMob || mob instanceof FlyingAnimal || mob instanceof Bat;
    }

    private static boolean isAquatic(Mob mob) {
        return mob instanceof WaterAnimal || mob instanceof Axolotl || mob instanceof Turtle || mob instanceof Drowned
                || mob instanceof Guardian;
    }

    /// Creatures that don't get hurt by falling (or, like slimes, bounce), so neither does a player possessing them.
    private static boolean ignoresFallDamage(Mob mob) {
        return canFly(mob) || mob instanceof Chicken || mob instanceof Slime || mob instanceof Cat || mob instanceof Ocelot
                || mob instanceof Blaze;
    }

    /// Called by `LivingEntityMixin`: how much higher than normal a possessing player jumps.
    public static float getJumpMultiplier(Player player) {
        Mob possessee = getLivePossessee(player);
        if (possessee == null) return 1;
        Float multiplier = findFor(JUMP_MULTIPLIERS, possessee);
        return multiplier == null ? 1 : multiplier;
    }

    /// The same as [Chicken#aiStep()] does to flap the wings, which the body never runs since it doesn't tick on its own.
    private static void flapWings(Chicken chicken, boolean onGround) {
        chicken.oFlap = chicken.flap;
        chicken.oFlapSpeed = chicken.flapSpeed;
        chicken.flapSpeed = Mth.clamp(chicken.flapSpeed + (onGround ? -1 : 4) * 0.3f, 0, 1);
        if (!onGround && chicken.flapping < 1) chicken.flapping = 1;
        chicken.flapping *= 0.9f;
        chicken.flap += chicken.flapping * 2;
    }

    /// Whether the given mob would still want to attack a player disguised as the given creature.
    private static boolean wouldTarget(Mob attacker, Mob disguise) {
        return attacker.canAttackType(disguise.getType()) && !(attacker instanceof Enemy && disguise instanceof Enemy);
    }

    /// Called by `MobMixin`: mobs can't pick a possessing player as a target if they wouldn't attack the possessed
    /// creature, unless the player attacked them first.
    public static boolean isDisguisedFrom(Mob mob, LivingEntity target) {
        if (!(target instanceof Player player)) return false;
        Mob possessee = getLivePossessee(player);
        return possessee != null && mob.getLastHurtByMob() != player && !wouldTarget(mob, possessee);
    }

    private static void applyAttributes(Player player, Mob target) {
        removeAttributes(player);

        AttributeInstance targetSpeed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (targetSpeed != null) {
            double multiplier = Mth.clamp(targetSpeed.getValue() / TYPICAL_MOB_SPEED, 0.2, 3);
            addModifier(player, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER, multiplier - 1, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }

        AttributeInstance targetKnockback = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (targetKnockback != null && targetKnockback.getValue() > 0) {
            addModifier(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_MODIFIER, targetKnockback.getValue(), AttributeModifier.Operation.ADDITION);
        }
    }

    private static void addModifier(Player player, Attribute attribute, UUID id, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) instance.addTransientModifier(new AttributeModifier(id, "Possession", amount, operation));
    }

    private static void removeAttributes(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SPEED_MODIFIER);
        AttributeInstance knockback = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) knockback.removeModifier(KNOCKBACK_MODIFIER);
    }

    /// Saves the body as it is now in the player's data, which is what comes back after logging in, keeping the list of
    /// the possessor's own effects.
    private static void saveBody(Player player, Mob body) {
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        CompoundTag old = data.getVariable(POSSESSEE_KEY);
        CompoundTag tag = saveMob(body);
        Tag ownEffects = old == null ? null : old.get(POSSESSOR_EFFECTS_TAG);
        if (ownEffects != null) tag.put(POSSESSOR_EFFECTS_TAG, ownEffects.copy());
        data.setVariable(POSSESSEE_KEY, tag);
    }

    private static CompoundTag saveMob(Mob mob) {
        CompoundTag tag = new CompoundTag();
        mob.saveWithoutId(tag);
        tag.putString("id", EntityType.getKey(mob.getType()).toString());
        return tag;
    }

    private static @Nullable Mob createMob(CompoundTag tag, Level level) {
        return EntityType.create(tag, level).filter(e -> e instanceof Mob).map(e -> (Mob) e).orElse(null);
    }

    private static void playSound(Player player, SoundEvent sound) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1, 1);
    }

    private static void spawnPossessionParticles(Player player) {
        for (int i = 0; i < 20; i++) {
            ParticleBuilder.create(EBParticles.DARK_MAGIC, player).color(0.1f, 0, 0.3f).spawn(player.level());
        }
    }

    // ================================================ Controls ================================================

    /// Called on the client when the player presses the use key. While possessing, the use key shoots the creature's
    /// projectile (if it has one) instead of using items.
    ///
    /// @return true if the input was taken over by the possession
    public static boolean onClientUseInput(Player player) {
        if (getLivePossessee(player) == null) return false;

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        Integer cooldown = data.getVariable(SHOOT_COOLDOWN_KEY);
        if (cooldown == null || cooldown == 0) {
            Services.NETWORK_HELPER.sendToServer(new ControlInputPacketC2S(ControlInputPacketC2S.ControlType.POSSESSION_PROJECTILE));
            data.setVariable(SHOOT_COOLDOWN_KEY, PROJECTILE_COOLDOWN);
        }
        return true;
    }

    /// Called on the client when the player starts or keeps attacking: blocks can't be broken while possessing.
    public static boolean isBlockBreakingBlocked(Player player) {
        return getLivePossessee(player) != null;
    }

    /// Called from the control input packet: shoots the possessed creature's projectile, if it has one.
    public static void shootProjectile(ServerPlayer player) {
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        Integer cooldown = data.getVariable(SHOOT_COOLDOWN_KEY);
        if (cooldown != null && cooldown > 0) return;

        Mob possessee = getPossessee(player);
        if (possessee == null) return;
        data.setVariable(SHOOT_COOLDOWN_KEY, PROJECTILE_COOLDOWN);

        if (possessee instanceof Creeper) {
            // Aaaaaaand.... RUN!
            if (endPossession(player) instanceof Creeper creeper) creeper.ignite();
            return;
        }

        Supplier<Spell> spell = findFor(SPELLS, possessee);
        if (spell != null) {
            data.setVariable(SHOOT_COOLDOWN_KEY, SPELL_COOLDOWN);
            spell.get().cast(new PlayerCastContext(player.level(), player, InteractionHand.MAIN_HAND, 0, new SpellModifiers()));
            return;
        }

        Function<Player, ? extends Projectile> factory = findFor(PROJECTILES, possessee);
        if (factory != null) player.level().addFreshEntity(factory.apply(player));
    }

    // ================================================ Events ================================================

    /// Damage to a possessing player goes to the possessed body (with its armour and immunities), and the player takes
    /// half of it. Melee attacks by a possessing player deal the creature's attack damage instead of the weapon's.
    public static void onLivingHurt(EBLivingHurtEvent event) {
        if (event.getDamagedEntity().level().isClientSide) return;
        DamageSource source = event.getSource();

        if (source.getDirectEntity() instanceof Player attacker && source.getEntity() == attacker && source.is(DamageTypes.PLAYER_ATTACK)) {
            Mob possessee = getPossessee(attacker);
            if (possessee != null) {
                AttributeInstance attackDamage = possessee.getAttribute(Attributes.ATTACK_DAMAGE);
                if (possessee instanceof Creeper || attackDamage == null) {
                    event.setCanceled(true); // Can't melee as a creature that doesn't attack that way
                    return;
                }
                event.setAmount((float) attackDamage.getValue());
                BiConsumer<Player, LivingEntity> meleeEffect = findFor(MELEE_EFFECTS, possessee);
                if (meleeEffect != null) meleeEffect.accept(attacker, event.getDamagedEntity());
            }
        }

        if (!(event.getDamagedEntity() instanceof Player player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Mob possessee = getPossessee(player);
        if (possessee == null) return;

        if (source.is(DamageTypeTags.IS_FALL) && ignoresFallDamage(possessee)) {
            event.setCanceled(true);
            return;
        }

        if (possessee.fireImmune() && source.is(DamageTypeTags.IS_FIRE)) {
            event.setCanceled(true);
            return;
        }

        possessee.invulnerableTime = 0; // It doesn't tick on its own, so the invulnerability would never wear off
        possessee.setPos(player.getX(), player.getY(), player.getZ()); // Anything it drops lands where the player is
        possessee.hurt(source, event.getAmount());

        // Straight away, before the player can log out or the server can save: if the body died (dropping its loot) the
        // possession ends, otherwise the saved copy is brought up to date. Either way the saved data can never bring
        // back a body, or the items it was carrying, that are gone.
        if (getLivePossessee(player) == possessee) {
            if (possessee.isDeadOrDying()) endPossession(player);
            else saveBody(player, possessee);
        }

        if (player.isCreative()) {
            event.setCanceled(true);
            return;
        }

        float damage = event.getAmount() / 2;
        float criticalHealth = Spells.POSSESSION.property(CRITICAL_HEALTH);
        if (player.getHealth() - damage <= criticalHealth) {
            // Forced out of the body instead of dying (if it's still there)
            event.setAmount(Math.max(0, player.getHealth() - criticalHealth));
            endPossession(player);
        } else {
            event.setAmount(damage);
        }
    }

    /// Releases the creature if the player dies while possessing it.
    public static void onLivingDeath(EBLivingDeathEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide && isPossessing(player)) {
            endPossession(player);
        }
    }

    public static void onPlayerUseBlock(EBPlayerUseBlockEvent event) {
        if (isPossessing(event.getPlayer())) event.setCanceled(true);
    }

    public static void onPlayerBreakBlock(EBPlayerBreakBlockEvent event) {
        if (isPossessing(event.getPlayer())) event.setCanceled(true);
    }

    public static void onPlayerInteractEntity(EBPlayerInteractEntityEvent event) {
        if (isPossessing(event.getPlayer())) event.setCanceled(true);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.NECROMANCY, SpellTypes.ALTERATION, SpellAction.POINT, 100, 15, 300)
                .add(DefaultProperties.RANGE, 8F)
                .add(DefaultProperties.EFFECT_DURATION, 600)
                .add(CRITICAL_HEALTH)
                .build();
    }
}
