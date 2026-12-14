package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.data.IStoredSpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.StoredSpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.util.BlockUtil;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/// Base for the spirit wolf/horse spells: only one spirit creature of each kind exists per player, so casting again
/// dismisses the previous one (tracked by UUID in the caster's spell data) before summoning a new one next to them.
/// Unlike [com.binaris.wizardry.content.spell.abstr.MinionSpell] these creatures use the vanilla taming system and have
/// no lifetime.
public abstract class SpiritSummonSpell<T extends Mob> extends Spell {
    private final IStoredSpellVar<UUID> uuidKey;

    protected SpiritSummonSpell(String uuidKey) {
        this.uuidKey = StoredSpellVar.ofUUID(uuidKey, VarPersistence.ALWAYS);
        Services.OBJECT_DATA.spellStoredVariables(this.uuidKey);
        this.soundValues(0.7f, 1.2f, 0.4f);
    }

    /// Creates the creature (not yet positioned nor added to the world) and applies the caster's modifiers to it.
    protected abstract T createCreature(Level level, Player caster, SpellModifiers modifiers);

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Level level = ctx.world();
        Player caster = ctx.caster();

        if (!level.isClientSide) {
            SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(caster);

            Entity old = EntityUtil.getEntityByUUID(level, data.getVariable(uuidKey));
            if (old != null) old.discard();

            int radius = property(DefaultProperties.SUMMON_RADIUS);
            BlockPos pos = BlockUtil.findNearbyFloorSpace(caster, radius, radius * 2);
            if (pos == null) return false;

            T creature = createCreature(level, caster, ctx.modifiers());
            creature.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, caster.getYRot(), 0);
            creature.setCustomName(Component.translatable("entity.ebwizardry.minion_name", caster.getDisplayName(),
                    creature.getType().getDescription()));
            level.addFreshEntity(creature);

            data.setVariable(uuidKey, creature.getUUID());
        }

        this.playSound(level, caster, ctx.castingTicks(), -1);
        return true;
    }

    @Override
    public boolean requiresPacket() {
        return false;
    }
}
