package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardSpellManager;
import dev.sterner.guardvillagers.common.entity.goal.spell.BaseSpellGoal;
import dev.sterner.guardvillagers.common.entity.goal.spell.ConditionalSpellGoal;
import dev.sterner.guardvillagers.common.entity.goal.spell.GuardCastVisuals;
import dev.sterner.guardvillagers.common.entity.goal.spell.GuardSpellTimings;
import dev.sterner.guardvillagers.common.entity.goal.spell.SpellDelivery;
import dev.sterner.guardvillagers.common.magic.GuardRangedSpellWeaving;
import dev.sterner.guardvillagers.common.magic.RangedWeaponHandle;
import dev.sterner.guardvillagers.common.magic.RangedWeaponKind;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.spell_engine.api.spell.Spell;

import java.util.Optional;
import java.util.function.Predicate;

public final class SpellEngineRangedWeaving extends BaseSpellGoal implements GuardRangedSpellWeaving {

    private static final int MIN_POST_CAST_DELAY = 10;

    private enum State { NONE, WINDING_UP, CHANNELING }

    private final RangedWeaponKind kind;
    private final RangedWeaponHandle handle;
    private final ConditionalSpellGoal conditionalSpells;
    private State state = State.NONE;
    private int postCastDelay = MIN_POST_CAST_DELAY;

    public SpellEngineRangedWeaving(GuardEntity guard, RangedWeaponKind kind, RangedWeaponHandle handle) {
        super(guard);
        this.kind = kind;
        this.handle = handle;
        this.conditionalSpells = new ConditionalSpellGoal(guard);
    }

    @Override
    public boolean canUse() {
        return false;
    }

    @Override
    public boolean isCasting() {
        return state != State.NONE;
    }

    @Override
    public int postCastDelay() {
        return postCastDelay;
    }

    @Override
    public boolean tryStart(LivingEntity target) {
        ResourceLocation spellId = pickSpellId();
        if (spellId == null) {
            return false;
        }
        return getSpellEntry(spellId).map(entry -> {
            Spell spell = entry.value();
            currentSpellId = spellId;
            cachedSpellEntry = entry;
            windUpTicks = getWindUpTicks(spell);
            isChanneled = isSpellChanneled(spell);
            channelTicksLeft = getChannelDuration(spell);
            castingDelayTicks = 0;
            channelHitsDelivered = 0;

            handle.draw();
            if (windUpTicks > 0) {
                state = State.WINDING_UP;
                beginCastVisuals(entry, spell);
            } else if (isChanneled && channelTicksLeft > 0) {
                state = State.CHANNELING;
                beginCastVisuals(entry, spell);
                configureChannelCastVisuals();
            } else {
                finishCast(target, spell);
            }
            return true;
        }).orElse(false);
    }

    @Override
    public boolean tickCast(LivingEntity target) {
        if (cachedSpellEntry == null) {
            resetSpellState();
            return false;
        }

        Spell spell = cachedSpellEntry.value();

        switch (state) {
            case WINDING_UP -> {
                if (windUpTicks % 2 == 0) {
                    spawnCastingParticles(spell);
                }
                if (--windUpTicks <= 0) {
                    if (isChanneled && channelTicksLeft > 0) {
                        state = State.CHANNELING;
                        configureChannelCastVisuals();
                    } else {
                        finishCast(target, spell);
                        return true;
                    }
                }
            }
            case CHANNELING -> {
                if (channelTicksLeft % 2 == 0) {
                    spawnCastingParticles(spell);
                }
                if (channelTicksLeft > 0) {
                    if (--castingDelayTicks <= 0) {
                        deliver(target);
                        castingDelayTicks = ticksUntilNextHit();
                    }
                    channelTicksLeft--;
                } else {
                    completeCast(spell);
                    return true;
                }
            }
            default -> resetSpellState();
        }
        return false;
    }

    @Override
    public void cancel(boolean allowInterrupt) {
        if (allowInterrupt && shouldInterruptCastOnStop()) {
            guard.interruptSpellCast();
        }
        resetSpellState();
    }

    @Override
    protected boolean shouldInterruptCastOnStop() {
        if (kind == RangedWeaponKind.CROSSBOW && state != State.NONE) {
            return false;
        }
        return super.shouldInterruptCastOnStop();
    }

    @Override
    protected void resetSpellState() {
        super.resetSpellState();
        state = State.NONE;
    }

    private void beginCastVisuals(Holder<Spell> entry, Spell spell) {
        if (kind == RangedWeaponKind.CROSSBOW) {
            GuardCastVisuals.beginCrossbowCast(guard, entry, spell);
        } else {
            GuardCastVisuals.beginBowCast(guard, entry, spell);
        }
    }

    private void finishCast(LivingEntity target, Spell spell) {
        deliver(target);
        completeCast(spell);
    }

    private void deliver(LivingEntity target) {
        SpellDelivery.deliverSpell(createSpellContext(currentSpellId, cachedSpellEntry, target).build(),
                nextChannelIndex());
        if (kind == RangedWeaponKind.CROSSBOW) {
            handle.clearCharge();
        }
    }

    private void completeCast(Spell spell) {
        handle.release();
        if (!GuardCastVisuals.hasReleaseAnimation(spell)) {
            GuardCastVisuals.completeCastWithRelease(guard, spell);
        }
        scheduleSpellCooldownOnComplete(currentSpellId, spell);
        postCastDelay = kind == RangedWeaponKind.CROSSBOW
                ? Math.max(MIN_POST_CAST_DELAY, GuardSpellTimings.postDeliverWaitTicks(guard, spell))
                : MIN_POST_CAST_DELAY;
        resetSpellState();
    }

    private ResourceLocation pickSpellId() {
        ResourceLocation stashSpellId = getStashEffectSpellId();
        if (stashSpellId != null && !isSpellOnCooldown(stashSpellId)) {
            return stashSpellId;
        }

        ResourceLocation supportSpellId = getSupportSpellId();
        if (supportSpellId != null && !isSpellOnCooldown(supportSpellId)) {
            return supportSpellId;
        }

        ResourceLocation spellId = getArcherySpellId();
        if (spellId == null || isSpellOnCooldown(spellId)) {
            return null;
        }
        return spellId;
    }

    private static boolean isStashEffect(Spell spell) {
        return spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.STASH_EFFECT;
    }

    private ResourceLocation getStashEffectSpellId() {
        Predicate<GuardSpellManager.CategorizedSpell> isStashArrowSpell = spell ->
                isStashEffect(spell.entry().value()) && !isSpellOnCooldown(spell.spellId());

        GuardSpellManager manager = SpellEngineGuards.of(guard).getSpellManager();
        Optional<GuardSpellManager.CategorizedSpell> bestSpell = manager.getBestSpell(
                GuardSpellManager.SpellCategory.RANGED_BOW,
                isStashArrowSpell
        );
        if (bestSpell.isEmpty()) {
            bestSpell = manager.getBestSpell(GuardSpellManager.SpellCategory.SUPPORT, isStashArrowSpell);
        }
        return bestSpell.map(GuardSpellManager.CategorizedSpell::spellId).orElse(null);
    }

    private ResourceLocation getSupportSpellId() {
        return SpellEngineGuards.of(guard).getSpellManager().getBestSpell(
                GuardSpellManager.SpellCategory.SUPPORT,
                spell -> !isStashEffect(spell.entry().value())
                        && conditionalSpells.canCastSpell(spell.spellId())
                        && !isSpellOnCooldown(spell.spellId())
        ).map(GuardSpellManager.CategorizedSpell::spellId).orElse(null);
    }

    private ResourceLocation getArcherySpellId() {
        return SpellEngineGuards.of(guard).getSpellManager().getBestSpell(
                GuardSpellManager.SpellCategory.RANGED_BOW,
                spell -> !isStashEffect(spell.entry().value())
                        && !isSpellOnCooldown(spell.spellId())
                        && GuardSpellManager.isArcheryArchetype(spell.entry().value())
        ).map(GuardSpellManager.CategorizedSpell::spellId).orElse(null);
    }
}
