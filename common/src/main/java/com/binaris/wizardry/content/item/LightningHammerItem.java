package com.binaris.wizardry.content.item;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.ConjureData;
import com.binaris.wizardry.api.content.event.EBPlayerAttackEvent;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.entity.construct.HammerConstruct;
import com.binaris.wizardry.content.spell.lightning.LightningHammer;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.EBSounds;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/// The lightning hammer as a weapon, which the caster of the lightning hammer spell gets by picking it up while
/// wearing the ring of the hammer. It is a conjured item: it vanishes when the hammer would have, can't be dropped
/// or stored, and shows its time left in the bar.
///
/// It hits hard and slowly and slows its wielder. A fully charged hit knocks the target back and chains lightning to
/// half as many nearby creatures as the landed hammer would; holding and releasing right click throws it, further
/// the longer it was held.
///
/// The attack damage is a fixed 10 (the spell's default direct damage), because item attributes are built before the
/// spell's properties are loaded.
public class LightningHammerItem extends Item {
    public static final String DAMAGE_MULTIPLIER_NBT_KEY = "damageMultiplier";

    private static final UUID MOVEMENT_SPEED_MODIFIER = UUID.fromString("d4c3bd93-c8e3-49c5-b35b-9356663bad1b");
    private static final double ATTACK_DAMAGE = 10;
    private static final double ATTACK_SPEED = -3.2;
    private static final double CHAINING_RANGE = 4;
    private static final float CHAINING_DAMAGE = 4;
    private static final int MAX_THROW_CHARGE_TICKS = 45;
    private static final double MIN_THROW_SPEED = 0.75;
    private static final double MAX_THROW_SPEED = 1.85;
    private static final double MOVEMENT_SPEED_REDUCTION = -0.25;

    private final Multimap<Attribute, AttributeModifier> modifiers;

    public LightningHammerItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        this.modifiers = ImmutableMultimap.<Attribute, AttributeModifier>builder()
                .put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", ATTACK_DAMAGE, AttributeModifier.Operation.ADDITION))
                .put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", ATTACK_SPEED, AttributeModifier.Operation.ADDITION))
                .put(Attributes.MOVEMENT_SPEED, new AttributeModifier(MOVEMENT_SPEED_MODIFIER, "Weapon modifier", MOVEMENT_SPEED_REDUCTION, AttributeModifier.Operation.MULTIPLY_BASE))
                .build();
    }

    /// Makes a conjured hammer that lasts `lifetime` ticks (-1 for ever) and keeps the hammer's damage multiplier.
    public static ItemStack create(Level level, int lifetime, float damageMultiplier) {
        ItemStack stack = new ItemStack(EBItems.LIGHTNING_HAMMER.get());
        stack.getOrCreateTag().putFloat(DAMAGE_MULTIPLIER_NBT_KEY, damageMultiplier);

        ConjureData data = Services.OBJECT_DATA.getConjureData(stack);
        if (data != null) {
            data.setExpireTime(lifetime < 0 ? -1 : level.getGameTime() + lifetime);
            data.setDuration(Math.max(lifetime, 0));
            data.setSummoned(true);
        }
        return stack;
    }

    private static float getDamageMultiplier(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(DAMAGE_MULTIPLIER_NBT_KEY) ? stack.getTag().getFloat(DAMAGE_MULTIPLIER_NBT_KEY) : 1;
    }

    @Override
    public @NotNull Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(@NotNull EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 72000;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    /// How charged the throw is, from 0 to 1.
    private float getThrowCharge(ItemStack stack, int timeLeft) {
        return Mth.clamp((getUseDuration(stack) - timeLeft) / (float) MAX_THROW_CHARGE_TICKS, 0, 1);
    }

    /// Sparks gather around the wielder while the throw is charged.
    @Override
    public void onUseTick(@NotNull Level level, @NotNull LivingEntity entity, @NotNull ItemStack stack, int timeLeft) {
        if (!level.isClientSide || timeLeft % 2 != 0) return;

        int count = 1 + (int) (getThrowCharge(stack, timeLeft) * 2);
        for (int i = 0; i < count; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            double radius = 0.8 + level.random.nextDouble() * 0.8;
            ParticleBuilder.create(EBParticles.SPARK)
                    .pos(entity.getX() + Math.cos(angle) * radius, entity.getRandomY(), entity.getZ() + Math.sin(angle) * radius)
                    .time(4 + level.random.nextInt(4)).color(0.2f, 0.6f, 1).spawn(level);
        }
    }

    @Override
    public void releaseUsing(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) return;

        if (!level.isClientSide) {
            HammerConstruct hammer = new HammerConstruct(level);
            Vec3 look = player.getLookAngle();
            Vec3 vec = player.getEyePosition(1).add(look);
            hammer.setPos(vec.x, vec.y - hammer.getBbHeight() / 2, vec.z);
            hammer.setYRot(player.getYHeadRot() - 90);
            // moveTo would clamp the pitch to between -90 and 90
            hammer.setXRot(180 + player.getXRot());
            hammer.xRotO = hammer.getXRot();
            hammer.setDeltaMovement(look.scale(Mth.lerp(getThrowCharge(stack, timeLeft), MIN_THROW_SPEED, MAX_THROW_SPEED)));
            ConjureData data = Services.OBJECT_DATA.getConjureData(stack);
            hammer.setLifetime(data == null || data.getExpireTime() < 0 ? -1 : data.getRemainingLifetime(level.getGameTime()));
            hammer.setCaster(player);
            hammer.damageMultiplier = getDamageMultiplier(stack);
            hammer.setSpinning(true);
            level.addFreshEntity(hammer);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(), EBSounds.ENTITY_HAMMER_THROW.get(), SoundSource.PLAYERS, 1, 0.8f);
        // Works whether or not the player is in creative mode
        player.setItemInHand(player.getUsedItemHand(), ItemStack.EMPTY);
    }

    @Override
    public boolean isValidRepairItem(@NotNull ItemStack stack, @NotNull ItemStack repair) {
        return false;
    }

    @Override
    public int getEnchantmentValue() {
        return 0;
    }

    @Override
    public boolean isEnchantable(@NotNull ItemStack stack) {
        return false;
    }

    /// The attack meter is reset before the target is hurt, so `hurtEnemy` would always see it empty.
    public static void onPlayerAttack(EBPlayerAttackEvent event) {
        if (event.isCanceled()) return;
        Player wielder = event.getPlayer();
        ItemStack stack = wielder.getMainHandItem();
        if (!(stack.getItem() instanceof LightningHammerItem) || !(event.getTarget() instanceof LivingEntity hit)) return;

        float attackStrength = wielder.getAttackStrengthScale(0);

        if (!wielder.level().isClientSide) {
            double dx = wielder.getX() - hit.getX();
            double dz = wielder.getZ() - hit.getZ();
            while (dx * dx + dz * dz < 1.0E-4D) {
                dx = (Math.random() - Math.random()) * 0.01D;
                dz = (Math.random() - Math.random()) * 0.01D;
            }
            hit.knockback(2 * attackStrength, dx, dz);
        }

        if (attackStrength < 1) return; // Only chains when the attack meter is full

        List<LivingEntity> nearby = EntityUtil.getLivingWithinRadius(CHAINING_RANGE, hit.getX(), hit.getY(), hit.getZ(), hit.level());
        nearby.remove(hit);
        nearby.remove(wielder);
        // When held, the number of chaining targets is halved
        int maxTargets = Spells.LIGHTNING_HAMMER.property(LightningHammer.SECONDARY_MAX_TARGETS) / 2;
        while (nearby.size() > maxTargets) nearby.remove(nearby.size() - 1);

        for (LivingEntity chained : nearby) {
            if (!wielder.level().isClientSide) {
                chained.hurt(MagicDamageSource.causeDirectMagicDamage(wielder, EBDamageSources.SHOCK), CHAINING_DAMAGE * getDamageMultiplier(stack));
            } else {
                ParticleBuilder.create(EBParticles.LIGHTNING).pos(hit.position().add(0, hit.getBbHeight() / 2, 0))
                        .target(chained).spawn(hit.level());
                ParticleBuilder.spawnShockParticles(hit.level(), chained.getX(), chained.getY() + chained.getBbHeight() / 2, chained.getZ());
            }
        }
    }
}
