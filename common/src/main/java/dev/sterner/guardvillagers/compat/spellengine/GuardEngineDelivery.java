package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.GuardVillagers;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.event.SpellHandlers;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.delivery.SpellDelivery;
import net.spell_engine.internals.impact.SpellImpacts;
import net.spell_engine.internals.target.SpellTarget;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class GuardEngineDelivery {

    private static final double CENTER = 0.5;

    private static final Set<String> UNSUPPORTED = ConcurrentHashMap.newKeySet();

    private GuardEngineDelivery() {}

    public static void resolve(LivingEntity caster, Holder<Spell> entry, SpellTarget.SearchResult found,
                               SpellExecution.ImpactContext context, Consumer<Boolean> completion) {
        SpellDelivery.resolveAndDeliver(caster.level(), caster, entry, found, context,
                result -> completion.accept(result.success()));
    }

    public static boolean custom(LivingEntity caster, Holder<Spell> entry, SpellTarget.SearchResult found,
                                 SpellExecution.ImpactContext context) {
        Spell.Target target = entry.value().target;
        if (target.type == Spell.Target.Type.AIM && target.aim != null && target.aim.required
                && found.entities().isEmpty()) {
            return false;
        }
        List<SpellExecution.DeliveryTarget> targets = targetsOf(caster, target, found).stream()
                .map(entity -> new SpellExecution.DeliveryTarget(entity, context))
                .toList();
        boolean delivered = runHandler(caster, entry, targets, context, found);
        return delivered || target.type == Spell.Target.Type.AREA;
    }

    public static List<Entity> nearest(LivingEntity caster, Spell spell, List<Entity> targets) {
        if (spell.target.cap <= 0) {
            return targets;
        }
        return targets.stream()
                .sorted(Comparator.comparingDouble(target -> target.distanceToSqr(caster)))
                .limit(spell.target.cap)
                .toList();
    }

    private static List<Entity> targetsOf(LivingEntity caster, Spell.Target target, SpellTarget.SearchResult found) {
        return switch (target.type) {
            case NONE -> List.of();
            case CASTER -> List.of(caster);
            case AIM -> found.entities().stream().limit(1).toList();
            default -> found.entities();
        };
    }

    private static boolean runHandler(LivingEntity caster, Holder<Spell> entry,
                                      List<SpellExecution.DeliveryTarget> targets,
                                      SpellExecution.ImpactContext context, SpellTarget.SearchResult found) {
        String id = handlerId(entry.value());
        SpellHandlers.CustomDelivery handler =
                id == null || UNSUPPORTED.contains(id) ? null : SpellHandlers.customDelivery.get(id);
        if (handler != null) {
            try {
                return handler.onSpellDelivery(caster.level(), entry, caster, targets, context, found.location());
            } catch (RuntimeException | LinkageError error) {
                UNSUPPORTED.add(id);
                GuardVillagers.LOGGER.warn("Custom delivery {} does not support guards, using its impacts instead",
                        id, error);
            }
        }
        return performImpacts(caster, entry, targets);
    }

    @Nullable
    private static String handlerId(Spell spell) {
        return spell.deliver != null && spell.deliver.custom != null ? spell.deliver.custom.handler : null;
    }

    private static boolean performImpacts(LivingEntity caster, Holder<Spell> entry,
                                          List<SpellExecution.DeliveryTarget> targets) {
        boolean performed = false;
        for (SpellExecution.DeliveryTarget target : targets) {
            Entity entity = target.entity();
            performed |= SpellImpacts.performImpacts(caster.level(), caster, entity, entity, entry,
                    entry.value().impacts,
                    target.context().position(entity.position().add(0, entity.getBbHeight() * CENTER, 0)));
        }
        return performed;
    }
}
