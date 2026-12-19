package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.EntityCastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Creates a [com.binaris.wizardry.content.entity.living.Decoy] of the caster: the caster and the decoy dash apart
/// sideways, and nearby mobs targeting the caster may switch to the decoy instead.
public class Decoy extends Spell {
    public static final SpellProperty<Integer> DECOY_LIFETIME = SpellProperty.intProperty("decoy_lifetime", 600);
    public static final SpellProperty<Float> MOB_TRICK_CHANCE = SpellProperty.floatProperty("mob_trick_chance", 0.5F);

    public Decoy() {
        this.soundValues(1, 0.9f, 0.2f);
    }

    @Override
    public boolean canCastByEntity() {
        return true;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        // Whether the caster goes left and the decoy right or vice versa; uses the synced entity id so that it is the
        // same on client and server, but not always the same for everyone
        double splitSpeed = ctx.caster().getId() % 2 == 0 ? 0.3 : -0.3;
        spawnDecoy(ctx, splitSpeed);
        this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
        return true;
    }

    @Override
    public boolean cast(EntityCastContext ctx) {
        double splitSpeed = ctx.world().random.nextBoolean() ? 0.3 : -0.3;
        spawnDecoy(ctx, splitSpeed);
        this.playSound(ctx.world(), ctx.caster(), ctx.castingTicks(), -1);
        return true;
    }

    private void spawnDecoy(CastContext ctx, double splitSpeed) {
        Level level = ctx.world();
        LivingEntity caster = ctx.caster();
        Vec3 look = caster.getLookAngle();

        if (!level.isClientSide) {
            var decoy = createDecoy(ctx);
            decoy.moveTo(caster.getX(), caster.getY(), caster.getZ(), caster.getYRot(), caster.getXRot());
            decoy.yHeadRot = caster.yHeadRot;
            decoy.yBodyRot = caster.yBodyRot;
            decoy.push(-look.z * splitSpeed, 0, look.x * splitSpeed);
            level.addFreshEntity(decoy);

            // Tricks mobs targeting the caster into targeting the decoy instead; the base chance is 0.5, so potency
            // modifiers of 2 or more guarantee it
            float chance = property(MOB_TRICK_CHANCE) * ctx.modifiers().getFactor(SpellModifiers.POTENCY);
            for (Mob mob : EntityUtil.getEntitiesWithinRadius(16, caster.getX(), caster.getY(), caster.getZ(), level, Mob.class)) {
                if (mob.getTarget() == caster && level.random.nextFloat() < chance) mob.setTarget(decoy);
            }
        }

        caster.push(look.z * splitSpeed, 0, -look.x * splitSpeed);
    }

    /// Creates the decoy entity (not yet added to the level); subclasses can return their own kind of decoy.
    protected com.binaris.wizardry.content.entity.living.Decoy createDecoy(CastContext ctx) {
        return new com.binaris.wizardry.content.entity.living.Decoy(ctx.world(), ctx.caster(), property(DECOY_LIFETIME));
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.SUMMON, 40, 10, 200)
                .add(DECOY_LIFETIME)
                .add(MOB_TRICK_CHANCE)
                .build();
    }
}
