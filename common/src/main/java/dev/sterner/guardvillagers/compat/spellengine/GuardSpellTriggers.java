package dev.sterner.guardvillagers.compat.spellengine;

import com.google.common.base.Suppliers;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.goal.spell.BaseSpellGoal;
import dev.sterner.guardvillagers.common.entity.goal.spell.GuardCastVisuals;
import dev.sterner.guardvillagers.common.entity.goal.spell.SpellContext;
import dev.sterner.guardvillagers.common.entity.goal.spell.SpellDelivery;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.Platform;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.fx.ReleaseFx;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.casting.SpellBatcher;
import net.spell_engine.internals.delivery.SpellStash;
import net.spell_engine.internals.delivery.arrow.ArrowHelper;
import net.spell_engine.internals.impact.SpellImpacts;
import net.spell_engine.internals.target.SpellIntents;
import net.spell_engine.internals.target.SpellTarget;
import net.spell_engine.utils.StatusEffectUtil;
import net.spell_engine.utils.WorldScheduler;
import net.spell_power.api.SpellPower;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class GuardSpellTriggers implements SpellBatcher {

    private static final float FULL_PROGRESS = 1.0F;
    private static final int TICKS_PER_SECOND = 20;
    private static final int NEXT_TICK = 1;

    private static final Set<ResourceLocation> REPORTED = ConcurrentHashMap.newKeySet();

    private final GuardEntity guard;
    private final SpellEngineGuardBrain brain;
    private final Map<ResourceLocation, Batch> batches = new HashMap<>();

    public GuardSpellTriggers(GuardEntity guard, SpellEngineGuardBrain brain) {
        this.guard = guard;
        this.brain = brain;
    }

    @Override
    public Map<ResourceLocation, Batch> getSpellBatches() {
        return batches;
    }

    public void tick() {
        batches.clear();
    }

    public void schedule(int ticks, Runnable action) {
        ((WorldScheduler) guard.level()).schedule(ticks, action);
    }

    public void fire(GuardTriggerEvent event) {
        if (guard.level().isClientSide()) {
            return;
        }
        useStashes(event);
        for (Holder<Spell> entry : brain.getSpellManager().passiveSpellEntries()) {
            Spell.Passive passive = entry.value().passive;
            if (passive == null || passive.triggers == null || brain.getCooldownManager().isCoolingDown(entry)) {
                continue;
            }
            protect(entry, () -> runFirstMatch(entry, passive.triggers, event));
        }
    }

    public void completeCast(Holder<Spell> entry, @Nullable Entity target) {
        removeCostEffect(entry.value());
        fire(GuardTriggerEvent.spellCast(guard, entry, target));
    }

    private void runFirstMatch(Holder<Spell> entry, List<Spell.Trigger> triggers, GuardTriggerEvent event) {
        for (Spell.Trigger trigger : triggers) {
            if (GuardTriggerEvaluator.matches(entry, trigger, event, this)) {
                activate(entry, trigger, event);
                return;
            }
        }
    }

    private void activate(Holder<Spell> entry, Spell.Trigger trigger, GuardTriggerEvent event) {
        SpellTarget.SearchResult found = findTargets(entry, trigger, event);
        if (found == null) {
            return;
        }
        if (trigger.fire_delay > 0) {
            schedule(trigger.fire_delay - NEXT_TICK, () -> protect(entry, () -> perform(entry, found)));
        } else {
            perform(entry, found);
        }
    }

    @Nullable
    private SpellTarget.SearchResult findTargets(Holder<Spell> entry, Spell.Trigger trigger, GuardTriggerEvent event) {
        Spell spell = entry.value();
        if (spell.target.type == Spell.Target.Type.FROM_TRIGGER) {
            if (event.target() == null && event.location() != null) {
                return SpellTarget.SearchResult.of(event.location());
            }
            Entity target = event.targetFor(trigger);
            return target == null ? null : SpellTarget.SearchResult.of(List.of(target));
        }
        if (spell.target.type == Spell.Target.Type.AIM
                && SpellIntents.impactIntents(spell).contains(SpellTarget.Intent.HARMFUL)) {
            LivingEntity combatTarget = guard.getTarget();
            if (combatTarget != null && combatTarget.isAlive()
                    && guard.distanceTo(combatTarget) <= SpellParameters.getMaxRange(guard, entry)) {
                return SpellTarget.SearchResult.of(List.of(combatTarget));
            }
        }
        return SpellTarget.findTargets(guard, entry, SpellTarget.SearchResult.empty(), true);
    }

    private void perform(Holder<Spell> entry, SpellTarget.SearchResult found) {
        if (guard.isRemoved() || brain.getCooldownManager().isCoolingDown(entry)) {
            return;
        }
        Spell spell = entry.value();
        List<Entity> targets = GuardEngineDelivery.nearest(guard, spell, found.entities());
        SpellExecution.ImpactContext context = new SpellExecution.ImpactContext()
                .power(SpellPower.getSpellPower(spell.school, guard))
                .target(SpellIntents.focusMode(spell));
        imposeAttemptCooldown(entry);
        deliver(entry, new SpellTarget.SearchResult(targets, found.location()), context, success -> {
            if (success) {
                complete(entry, targets);
            }
        });
    }

    public void imposeAttemptCooldown(Holder<Spell> entry) {
        Spell.Cost cost = entry.value().cost;
        if (cost == null || cost.cooldown == null || cost.cooldown.attempt_duration <= 0) {
            return;
        }
        brain.getCooldownManager().set(entry, Math.round(cost.cooldown.attempt_duration * TICKS_PER_SECOND));
    }

    private void deliver(Holder<Spell> entry, SpellTarget.SearchResult found, SpellExecution.ImpactContext context,
                         Consumer<Boolean> completion) {
        Spell spell = entry.value();
        switch (spell.deliver.type) {
            case CUSTOM -> afterDelay(entry, () ->
                    completion.accept(GuardEngineDelivery.custom(guard, entry, found, context)));
            case AFFECT_ARROW -> afterDelay(entry, () -> {
                brain.getArrowShootContext().activeSpells.add(entry);
                completion.accept(true);
            });
            case MELEE -> afterDelay(entry, () -> {
                SpellDelivery.castMeleeDelivery(new SpellContext(SpellEngineGuards.idOf(entry), entry, spell, guard,
                        found.entities().stream().filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast)
                                .findFirst().orElse(null),
                        context));
                completion.accept(true);
            });
            default -> GuardEngineDelivery.resolve(guard, entry, found, context, completion);
        }
    }

    private void afterDelay(Holder<Spell> entry, Runnable action) {
        int delay = entry.value().deliver.delay;
        if (delay <= 0) {
            action.run();
            return;
        }
        schedule(delay, () -> {
            if (guard.isAlive()) {
                protect(entry, action);
            }
        });
    }

    private void complete(Holder<Spell> entry, List<Entity> targets) {
        Spell spell = entry.value();
        ReleaseFx.send(guard.level(), guard, entry, FULL_PROGRESS);
        if (GuardCastVisuals.hasReleaseAnimation(spell) && !guard.isSpellCastBusy()) {
            GuardCastVisuals.beginReleasePhase(guard, spell);
        }
        consumeCost(entry);
        fire(GuardTriggerEvent.spellCast(guard, entry, targets.isEmpty() ? null : targets.getFirst()));
    }

    private void consumeCost(Holder<Spell> entry) {
        Spell.Cost cost = entry.value().cost;
        if (cost == null || !cost.batching) {
            applyCost(entry);
            return;
        }
        ResourceLocation id = SpellEngineGuards.idOf(entry);
        if (!hasBatchedCost(id)) {
            batchCost(id, true);
            schedule(0, () -> applyCost(entry));
        }
    }

    private void applyCost(Holder<Spell> entry) {
        int ticks = BaseSpellGoal.resolveCooldownTicks(guard, entry);
        if (ticks > 0) {
            brain.getCooldownManager().set(entry, ticks);
        }
        removeCostEffect(entry.value());
    }

    private void removeCostEffect(Spell spell) {
        if (spell.cost == null || spell.cost.effect_id == null) {
            return;
        }
        BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(spell.cost.effect_id))
                .ifPresent(guard::removeEffect);
    }

    private void useStashes(GuardTriggerEvent event) {
        Map<MobEffectInstance, StatusEffectUtil.Diff> changes = new HashMap<>();
        for (Map.Entry<Holder<MobEffect>, MobEffectInstance> active
                : List.copyOf(guard.getActiveEffectsMap().entrySet())) {
            for (SpellStash.Entry stash : List.copyOf(SpellStash.getStashedSpells(active.getKey().value()))) {
                if (stash.spell() != null && stash.triggers() != null) {
                    protect(stash.spell(), () -> useStash(stash, active.getValue(), event, changes));
                }
            }
        }
        if (!changes.isEmpty()) {
            StatusEffectUtil.applyChanges(guard, new ArrayList<>(changes.values()));
        }
    }

    private void useStash(SpellStash.Entry stash, MobEffectInstance instance, GuardTriggerEvent event,
                          Map<MobEffectInstance, StatusEffectUtil.Diff> changes) {
        for (Spell.Trigger trigger : stash.triggers()) {
            if (trigger == null || !GuardTriggerEvaluator.matches(stash.spell(), trigger, event, this)) {
                continue;
            }
            StatusEffectUtil.Diff change = changes.get(instance);
            int amplifier = change != null ? change.newAmplifier() : instance.getAmplifier();
            if (!stash.consume_any_stacks() && amplifier + 1 < stash.consume()) {
                continue;
            }
            release(stash, trigger, event);
            if (stash.consume() != 0) {
                changes.put(instance, new StatusEffectUtil.Diff(instance, amplifier - stash.consume(),
                        stash.delayConsume() ? NEXT_TICK : 0));
            }
            return;
        }
    }

    private void release(SpellStash.Entry stash, Spell.Trigger trigger, GuardTriggerEvent event) {
        Holder<Spell> entry = stash.spell();
        switch (stash.impactMode()) {
            case PERFORM -> {
                Entity target = event.targetFor(trigger);
                Entity aoeSource = event.aoeSourceFor(trigger);
                SpellImpacts.performImpacts(guard.level(), guard, target, aoeSource, entry, entry.value().impacts,
                        new SpellExecution.ImpactContext()
                                .power(SpellPower.getSpellPower(entry.value().school, guard))
                                .position(positionOf(target, aoeSource)));
            }
            case TRANSFER -> {
                if (event.arrow() != null) {
                    ArrowHelper.onArrowShot(event.arrow(), guard, entry, trackers());
                }
            }
        }
    }

    private Vec3 positionOf(@Nullable Entity target, @Nullable Entity aoeSource) {
        if (target != null) {
            return target.position();
        }
        return aoeSource != null ? aoeSource.position() : guard.position();
    }

    public Supplier<Collection<ServerPlayer>> trackers() {
        return Suppliers.memoize(() -> Platform.tracking(guard));
    }

    private static void protect(Holder<Spell> entry, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError error) {
            ResourceLocation id = SpellEngineGuards.idOf(entry);
            if (REPORTED.add(id)) {
                GuardVillagers.LOGGER.error("Spell {} failed when a guard triggered it", id, error);
            }
        }
    }
}
