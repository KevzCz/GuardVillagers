package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellModifiers;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class SpellEngineGuards {

    private SpellEngineGuards() {}

    public static SpellEngineGuardBrain of(GuardEntity guard) {
        return (SpellEngineGuardBrain) guard.magic();
    }

    @Nullable
    public static SpellEngineGuardBrain find(GuardEntity guard) {
        return guard.magic() instanceof SpellEngineGuardBrain brain ? brain : null;
    }

    public static void fire(GuardEntity guard, Supplier<GuardTriggerEvent> event) {
        SpellEngineGuardBrain brain = find(guard);
        if (brain != null && !guard.level().isClientSide()) {
            brain.triggers().fire(event.get());
        }
    }

    public static List<Spell.Modifier> modifiersOf(GuardEntity guard, Holder<Spell> entry) {
        SpellEngineGuardBrain brain = find(guard);
        return brain == null ? List.of() : brain.getSpellManager().getModifiersFor(entry);
    }

    public static Spell.LaunchProperties modifyLaunch(GuardEntity guard, Holder<Spell> entry,
                                                       Spell.LaunchProperties launch) {
        for (Spell.Modifier modifier : modifiersOf(guard, entry)) {
            if (modifier.projectile_launch != null) {
                launch.mutatingCombine(modifier.projectile_launch);
            }
        }
        return launch;
    }

    @Nullable
    public static Spell.ArrowPerks modifyArrowPerks(GuardEntity guard, Holder<Spell> entry,
                                                    @Nullable Spell.ArrowPerks base) {
        Spell.ArrowPerks combined = null;
        for (Spell.Modifier modifier : modifiersOf(guard, entry)) {
            if (modifier.arrow_perks == null) {
                continue;
            }
            if (combined == null) {
                combined = base != null ? base.copy() : Spell.ArrowPerks.EMPTY();
            }
            combined.mutatingCombine(modifier.arrow_perks);
        }
        return combined != null ? combined : base;
    }

    public static SpellModifiers.ExtendedImpacts extendImpacts(GuardEntity guard, Holder<Spell> entry,
                                                               SpellModifiers.ExtendedImpacts base) {
        List<Spell.Modifier> modifiers = modifiersOf(guard, entry);
        if (modifiers.isEmpty()) {
            return base;
        }
        List<Spell.Impact> impacts = new ArrayList<>(base.impacts());
        Spell.AreaImpact areaImpact = base.areaImpact();
        for (Spell.Modifier modifier : modifiers) {
            if (modifier.mutate_impacts != null) {
                switch (modifier.mutate_impacts) {
                    case PREPEND -> impacts.addAll(0, modifier.impacts);
                    case APPEND -> impacts.addAll(modifier.impacts);
                }
            }
            if (modifier.replacing_area_impact != null) {
                areaImpact = modifier.replacing_area_impact;
            }
        }
        return new SpellModifiers.ExtendedImpacts(impacts, areaImpact);
    }

    public static ResourceLocation idOf(Holder<Spell> entry) {
        return entry.unwrapKey().orElseThrow().location();
    }
}
