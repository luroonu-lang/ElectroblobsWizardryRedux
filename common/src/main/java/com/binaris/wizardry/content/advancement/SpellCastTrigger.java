package com.binaris.wizardry.content.advancement;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.core.platform.Services;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class SpellCastTrigger implements CriterionTrigger<SpellCastTrigger.TriggerInstance> {
    private final ResourceLocation ID;
    private final Map<PlayerAdvancements, Listeners> listeners = Maps.newHashMap();

    public SpellCastTrigger() {
        this.ID = WizardryMainMod.location("cast_spell");
    }

    @Override
    public @NotNull ResourceLocation getId() {
        return this.ID;
    }

    @Override
    public void addPlayerListener(@NotNull PlayerAdvancements advancements, @NotNull Listener<TriggerInstance> listener) {
        this.listeners.computeIfAbsent(advancements, Listeners::new).add(listener);
    }

    @Override
    public void removePlayerListener(@NotNull PlayerAdvancements advancements, @NotNull Listener<TriggerInstance> listener) {
        Listeners li = this.listeners.get(advancements);
        if (li == null) return;

        li.remove(listener);
        if (li.isEmpty()) this.listeners.remove(advancements);
    }

    @Override
    public void removePlayerListeners(@NotNull PlayerAdvancements advancements) {
        this.listeners.remove(advancements);
    }

    @Override
    public @NotNull SpellCastTrigger.TriggerInstance createInstance(@NotNull JsonObject json, @NotNull DeserializationContext context) {
        return new TriggerInstance(this.ID, SpellPredicate.deserialize(json.get("spell")), ItemPredicate.fromJson(json.get("item")), json, context);
    }

    public void trigger(ServerPlayer player, Spell spell, ItemStack stack) {
        Optional.ofNullable(this.listeners.get(player.getAdvancements())).ifPresent(li -> li.trigger(spell, stack));
    }

    public static class TriggerInstance extends AbstractCriterionTriggerInstance {
        private final SpellPredicate spell;
        private final ItemPredicate item;

        public TriggerInstance(ResourceLocation criterion, SpellPredicate spell, ItemPredicate item, JsonObject json, DeserializationContext context) {
            super(criterion, EntityPredicate.fromJson(json, "player", context));
            this.spell = spell;
            this.item = item;
        }

        public TriggerInstance(ResourceLocation criterion, SpellPredicate spell, ItemPredicate item) {
            super(criterion, ContextAwarePredicate.ANY);
            this.spell = spell;
            this.item = item;
        }

        /// Criterion matching any cast of the given spell, used by data generation.
        public static TriggerInstance castSpell(Spell spell) {
            SpellPredicate predicate = new SpellPredicate(spell, new HashSet<>(Services.REGISTRY_UTIL.getTiers()), new HashSet<>(Services.REGISTRY_UTIL.getElements()));
            return new TriggerInstance(WizardryMainMod.location("cast_spell"), predicate, ItemPredicate.ANY);
        }

        @Override
        public @NotNull JsonObject serializeToJson(@NotNull SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            JsonElement spellJson = spell.serialize();
            if (spellJson != null) json.add("spell", spellJson);
            if (item != ItemPredicate.ANY) json.add("item", item.serializeToJson());
            return json;
        }

        public boolean test(Spell spell, ItemStack stack) {
            return this.spell.test(spell) && item.matches(stack);
        }
    }

    static class Listeners {
        private final PlayerAdvancements playerAdvancements;
        private final Set<Listener<TriggerInstance>> listeners = Sets.newHashSet();

        public Listeners(PlayerAdvancements advancements) {
            this.playerAdvancements = advancements;
        }

        public boolean isEmpty() {
            return this.listeners.isEmpty();
        }

        public void add(Listener<TriggerInstance> listener) {
            this.listeners.add(listener);
        }

        public void remove(Listener<TriggerInstance> listener) {
            this.listeners.remove(listener);
        }

        public void trigger(Spell spell, ItemStack stack) {
            List<Listener<TriggerInstance>> list = this.listeners.stream()
                    .filter(li -> li.getTriggerInstance().test(spell, stack)).toList();
            list.forEach(li -> li.run(this.playerAdvancements));
        }
    }
}
