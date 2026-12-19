package com.binaris.wizardry.setup.registries;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.content.DeferredObject;
import com.binaris.wizardry.api.content.effect.CurseMobEffect;
import com.binaris.wizardry.content.effect.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class EBMobEffects {
    static Map<String, DeferredObject<MobEffect>> MOB_EFFECTS = new HashMap<>();

    public static final DeferredObject<MobEffect> ARCANE_JAMMER = mobEffect("arcane_jammer", ArcaneJammerMobEffect::new);
    public static final DeferredObject<MobEffect> FROST = mobEffect("frost", FrostMobEffect::new);
    public static final DeferredObject<MobEffect> PARALYSIS = mobEffect("paralysis", ParalysisMobEffect::new);
    public static final DeferredObject<MobEffect> STATIC_AURA = mobEffect("static_aura", StaticAuraMobEffect::new);
    public static final DeferredObject<MobEffect> WARD = mobEffect("ward", WardMobEffect::new);
    public static final DeferredObject<MobEffect> FIRESKIN = mobEffect("fireskin", FireSkinMobEffect::new);
    public static final DeferredObject<MobEffect> OAKFLESH = mobEffect("oakflesh", OakFleshMobEffect::new);
    public static final DeferredObject<MobEffect> IRONFLESH = mobEffect("ironflesh", IronFleshMobEffect::new);
    public static final DeferredObject<MobEffect> DIAMONDFLESH = mobEffect("diamondflesh", DiamondFleshMobEffect::new);
    public static final DeferredObject<MobEffect> CURSE_OF_ENFEEBLEMENT = mobEffect("curse_of_enfeeblement", EnfeeblementCurse::new);
    public static final DeferredObject<MobEffect> CURSE_OF_UNDEATH = mobEffect("curse_of_undeath", UndeathCurse::new);
    public static final DeferredObject<MobEffect> DECAY = mobEffect("decay", DecayMobEffect::new);
    public static final DeferredObject<MobEffect> CONTAINMENT = mobEffect("containment", ContainmentEffect::new);
    public static final DeferredObject<MobEffect> FONT_OF_MANA = mobEffect("font_of_mana", FontOfManaMobEffect::new);
    public static final DeferredObject<MobEffect> CURSE_OF_SOULBINDING = mobEffect("curse_of_soulbinding", () -> new CurseMobEffect(MobEffectCategory.HARMFUL, 0x0f000f));
    public static final DeferredObject<MobEffect> FROST_STEP = mobEffect("frost_step", FrostStepEffect::new);
    public static final DeferredObject<MobEffect> DISINTEGRATION = mobEffect("disintegration", DisintegrationMobEffect::new);
    public static final DeferredObject<MobEffect> EMPOWERMENT = mobEffect("empowerment", EmpowermentMobEffect::new);
    public static final DeferredObject<MobEffect> MARK_OF_SACRIFICE = mobEffect("mark_of_sacrifice", MarkOfSacrificeMobEffect::new);
    public static final DeferredObject<MobEffect> MIND_TRICK = mobEffect("mind_trick", MindTrickMobEffect::new);
    public static final DeferredObject<MobEffect> FEAR = mobEffect("fear", FearMobEffect::new);
    public static final DeferredObject<MobEffect> TRANSIENCE = mobEffect("transience", TransienceMobEffect::new);
    public static final DeferredObject<MobEffect> SIXTH_SENSE = mobEffect("sixth_sense", SixthSenseMobEffect::new);
    public static final DeferredObject<MobEffect> FROZEN_SOLID = mobEffect("frozen_solid", FrozenSolidMobEffect::new);
    public static final DeferredObject<MobEffect> MIND_CONTROL = mobEffect("mind_control", MindControlMobEffect::new);
    public static final DeferredObject<MobEffect> ICE_SHROUD = mobEffect("ice_shroud", IceShroudMobEffect::new);
    public static final DeferredObject<MobEffect> MUFFLE = mobEffect("muffle", MuffleMobEffect::new);
    public static final DeferredObject<MobEffect> MIRAGE = mobEffect("mirage", MirageMobEffect::new);
    public static final DeferredObject<MobEffect> SLOW_TIME = mobEffect("slow_time", SlowTimeMobEffect::new);
    public static final DeferredObject<MobEffect> AERIAL_PRISON = mobEffect("aerial_prison", AerialPrisonMobEffect::new);
    public static final DeferredObject<MobEffect> PETRIFIED = mobEffect("petrified", PetrifiedMobEffect::new);
    public static final DeferredObject<MobEffect> WIND_WINGS = mobEffect("wind_wings", WindWingsMobEffect::new);
    public static final DeferredObject<MobEffect> SOUL_SIPHON = mobEffect("soul_siphon", SoulSiphonMobEffect::new);

    // ======= Registry =======
    public static void register(RegisterFunction<MobEffect> function) {
        MOB_EFFECTS.forEach(((id, mobEffect) ->
                function.register(BuiltInRegistries.MOB_EFFECT, WizardryMainMod.location(id), mobEffect.get())));
    }

    // ======= Helpers =======
    private static DeferredObject<MobEffect> mobEffect(String name, Supplier<MobEffect> effect) {
        DeferredObject<MobEffect> ret = new DeferredObject<>(effect);
        MOB_EFFECTS.put(name, ret);
        return ret;
    }

}
