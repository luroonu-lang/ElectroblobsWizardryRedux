package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.content.spell.necromancy.CurseOfSoulbinding;
import com.binaris.wizardry.core.ArtifactEffectContext;
import com.binaris.wizardry.core.IArtifactEffect;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import com.binaris.wizardry.setup.registries.Elements;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.concurrent.atomic.AtomicBoolean;

/// Ring of soulbinding: creatures hurt by the wearer's necromancy spells are cursed with soulbinding. Like in the
/// original mod there is no way to know for sure which spell dealt the damage, so this is a best guess: either it is
/// wither magic damage, or it is direct, non-melee damage while the wearer holds a wand with a necromancy spell selected.
public class SoulBindingRingEffect implements IArtifactEffect {
    @Override
    public void onHurtEntity(LivingEntity user, LivingEntity damagedEntity, DamageSource source, AtomicDouble amount, AtomicBoolean canceled, ArtifactEffectContext context) {
        if (damagedEntity.level().isClientSide || !(user instanceof Player player)) return;
        if (!isNecromancyDamage(player, source)) return;

        damagedEntity.addEffect(new MobEffectInstance(EBMobEffects.CURSE_OF_SOULBINDING.get(), 400));
        CurseOfSoulbinding.getSoulboundCreatures(Services.OBJECT_DATA.getSpellManagerData(player)).add(damagedEntity.getUUID());
    }

    private static boolean isNecromancyDamage(Player player, DamageSource source) {
        if (source.is(EBDamageSources.WITHER)) return true;

        boolean melee = source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK);
        if (source.getDirectEntity() != player || melee) return false;

        return holdsNecromancySpell(player.getMainHandItem()) || holdsNecromancySpell(player.getOffhandItem());
    }

    private static boolean holdsNecromancySpell(ItemStack stack) {
        if (!(stack.getItem() instanceof ICastItem castItem)) return false;
        Spell spell = castItem.getCurrentSpell(stack);
        return spell != null && spell.getElement() == Elements.NECROMANCY;
    }
}
