package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.common.magic.GuardSpellGoalInfo;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.fx.ParticleHelper;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.casting.SpellCast;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;

public abstract class BaseSpellGoal extends Goal implements GuardSpellGoalInfo {
    private static final String TARGET_LOST_ABORT_MESSAGE = "✖ %s aborted: target lost (dead, out of range, not visible, or no longer a valid target)";
    private static final int DEFAULT_COOLDOWN_TICKS = 60;
    private static final int TICKS_PER_SECOND = 20;
    private static final int REFUSED_RETRY_TICKS = 20;

    protected final GuardEntity guard;

    protected ResourceLocation currentSpellId;
    protected Holder<Spell> cachedSpellEntry;
    protected int windUpTicks;
    protected int channelTicksLeft;
    protected int castingDelayTicks;
    protected int channelHitsDelivered;
    protected boolean isChanneled;
    protected boolean spellFired;

    public BaseSpellGoal(GuardEntity guard) {
        this.guard = guard;
        this.setFlags(EnumSet.noneOf(Flag.class));
    }

    @Override
    public void stop() {
        guard.releaseUsingItem();
        if (shouldInterruptCastOnStop()) {
            guard.interruptSpellCast();
        }
        resetSpellState();
    }

    protected boolean shouldInterruptCastOnStop() {
        return guard.isSpellCastBusy() || currentSpellId != null;
    }

    protected void resetSpellState() {
        currentSpellId = null;
        cachedSpellEntry = null;
        windUpTicks = 0;
        channelTicksLeft = 0;
        castingDelayTicks = 0;
        channelHitsDelivered = 0;
        isChanneled = false;
        spellFired = false;
    }

    protected void tickCooldowns() {
    }

    protected boolean isSpellOnCooldown(ResourceLocation spellId) {
        return SpellEngineGuards.of(guard).isSpellOnCooldown(spellId);
    }

    protected void putSpellCooldown(ResourceLocation spellId, int ticks) {
        SpellEngineGuards.of(guard).getSpellManager().applySharedSpellCooldown(spellId, ticks);
    }

    protected void applySpellCooldownOnComplete(ResourceLocation spellId, Spell spell) {
        if (spellId != null) {
            putSpellCooldown(spellId, getCooldownTicks(spell));
            getSpellEntry(spellId).ifPresent(entry ->
                    SpellEngineGuards.of(guard).triggers().completeCast(entry, guard.getTarget()));
        }
    }

    protected void applySpellCooldownOnAbort(ResourceLocation spellId, Spell spell) {
        if (spellId == null) {
            return;
        }
        int ticks = resolveCooldownTicksForProgress(spell, getCastProgressRatio());
        if (ticks > 0) {
            putSpellCooldown(spellId, ticks);
        }
    }

    protected float getCastProgressRatio() {
        SpellCast.Process process = SpellEngineGuards.of(guard).getSpellCastProcess();
        if (process != null) {
            return process.progress(guard.level().getGameTime()).ratio();
        }
        if (isChanneled && cachedSpellEntry != null) {
            int total = getChannelDuration(cachedSpellEntry.value());
            if (total > 0) {
                return Math.min(1f, (total - channelTicksLeft) / (float) total);
            }
        }
        return spellFired ? 1f : 0f;
    }

    protected int resolveCooldownTicksForProgress(Spell spell, float progressRatio) {
        int fullTicks = getCooldownTicks(spell);
        if (!isProportionalCooldown(spell)) {
            return fullTicks;
        }
        float ratio = Math.min(1f, Math.max(0f, progressRatio));
        if (ratio <= 0f) {
            return 0;
        }
        return Math.max(1, Math.round(fullTicks * ratio));
    }

    protected boolean isProportionalCooldown(Spell spell) {
        return spell.cost != null && spell.cost.cooldown != null && spell.cost.cooldown.proportional;
    }

    protected void abortCastWithProgressCooldown(@Nullable Spell spell) {
        if (currentSpellId != null) {
            GuardDebugManager.broadcast(guard, String.format(TARGET_LOST_ABORT_MESSAGE, currentSpellId.getPath()), ChatFormatting.RED);
        }
        if (currentSpellId != null && spell != null) {
            applySpellCooldownOnAbort(currentSpellId, spell);
            finishAbortCastVisuals(spell);
        } else {
            guard.interruptSpellCast();
        }
        onCastAborted();
    }

    protected void abandonRefusedCast() {
        putSpellCooldown(currentSpellId, REFUSED_RETRY_TICKS);
        guard.interruptSpellCast();
        onCastAborted();
    }

    protected void finishAbortCastVisuals(Spell spell) {
        SpellEngineGuards.of(guard).setActiveBeam(null);
        SpellEngineGuards.of(guard).setSpellCastProcess(null);
        guard.setCastingSpell(false);
        guard.releaseUsingItem();
        GuardCastVisuals.completeCastWithRelease(guard, spell);
    }

    protected void onCastAborted() {
        resetSpellState();
    }

    protected float resolveCastRange(float fallbackRange) {
        if (cachedSpellEntry == null) {
            return fallbackRange;
        }
        float range = SpellParameters.getMaxRange(guard, cachedSpellEntry);
        return range > 0 ? range : fallbackRange;
    }

    protected void scheduleSpellCooldownOnComplete(ResourceLocation spellId, Spell spell) {
        if (spellId == null) {
            return;
        }
        applySpellCooldownOnComplete(spellId, spell);
        int wait = GuardSpellTimings.postDeliverWaitTicks(guard, spell);
        if (wait <= 0) {
            guard.setCastingSpell(false);
            SpellEngineGuards.of(guard).setSpellCastProcess(null);
            return;
        }
        GuardCastVisuals.scheduleAfterTicks(guard, wait, () -> {
            if (!guard.isAlive()) {
                return;
            }
            guard.setCastingSpell(false);
            SpellEngineGuards.of(guard).setSpellCastProcess(null);
        });
    }

    public void clearAllCooldowns() {
        SpellEngineGuards.of(guard).clearAllSpellCooldowns();
    }

    public void clearCooldown(ResourceLocation spellId) {
        SpellEngineGuards.of(guard).clearSpellCooldown(spellId);
    }

    public void setCooldown(ResourceLocation spellId, int ticks) {
        SpellEngineGuards.of(guard).setSpellCooldown(spellId, ticks);
    }

    public Map<ResourceLocation, Integer> getCooldowns() {
        return SpellEngineGuards.of(guard).getSpellCooldowns();
    }

    @Override
    public String getActiveSpellLabel() {
        if (currentSpellId == null) {
            return null;
        }
        return currentSpellId.getPath();
    }

    protected boolean checkCastInterrupt(boolean activelyCasting) {
        if (!activelyCasting) {
            return false;
        }
        if (currentSpellId != null && !SpellEngineGuards.of(guard).getSpellManager().knowsSpell(currentSpellId)) {
            abortActiveCast();
            return true;
        }
        return false;
    }

    protected void abortActiveCast() {
        guard.interruptSpellCast();
        resetSpellState();
    }

    protected void beginSpellCast(ResourceLocation spellId, Holder<Spell> entry, boolean meleeArchetype) {
        this.currentSpellId = spellId;
        this.cachedSpellEntry = entry;
        Spell spell = entry.value();
        this.windUpTicks = getWindUpTicks(spell);
        this.isChanneled = isSpellChanneled(spell);
        this.channelTicksLeft = getChannelDuration(spell);
        this.channelHitsDelivered = 0;
        this.spellFired = false;

        GuardCastVisuals.beginCast(guard, entry, spell, meleeArchetype);

        if (GuardDebugManager.hasWatchers(guard)) {
            GuardDebugManager.broadcast(guard,
                    "▶ " + spellId.getPath() + " via " + getClass().getSimpleName(),
                    ChatFormatting.LIGHT_PURPLE);
        }
    }

    protected int getWindUpTicks(Spell spell) {
        return GuardCastVisuals.windUpTicks(guard, spell);
    }

    protected int getChannelDuration(Spell spell) {
        return GuardCastVisuals.channelDurationTicks(guard, spell);
    }

    protected int ticksUntilNextHit() {
        int elapsed = getChannelDuration(cachedSpellEntry.value()) - channelTicksLeft;
        return GuardCastVisuals.ticksUntilHit(guard, cachedSpellEntry, channelHitsDelivered, elapsed);
    }

    protected int nextChannelIndex() {
        int index = isChanneled ? channelHitsDelivered : 0;
        channelHitsDelivered++;
        SpellEngineGuards.of(guard).setChannelTickIndex(index);
        return index;
    }

    protected int getCooldownTicks(Spell spell) {
        return cachedSpellEntry != null ? resolveCooldownTicks(guard, cachedSpellEntry) : DEFAULT_COOLDOWN_TICKS;
    }

    public static int resolveCooldownTicks(GuardEntity guard, Holder<Spell> entry) {
        Spell spell = entry.value();
        if (spell.cost.cooldown == null || spell.cost.cooldown.duration <= 0) {
            return spell.type == Spell.Type.PASSIVE ? 0 : DEFAULT_COOLDOWN_TICKS;
        }
        return Math.max(1, Math.round(SpellParameters.getCooldownDuration(guard, entry) * TICKS_PER_SECOND));
    }

    protected boolean isSpellChanneled(Spell spell) {
        return spell.active != null && spell.active.cast != null && spell.active.cast.channelTicks() > 0;
    }

    protected void configureChannelCastVisuals() {
        GuardCastVisuals.beginChannel(guard, cachedSpellEntry);
    }

    protected Optional<Holder.Reference<Spell>> getSpellEntry(ResourceLocation spellId) {
        return SpellRegistry.from(guard.level()).getHolder(spellId);
    }

    protected SpellContext.Builder createSpellContext(ResourceLocation spellId, Holder<Spell> entry, LivingEntity target) {
        return SpellContext.builder()
                .spellId(spellId)
                .entry(entry)
                .caster(guard)
                .target(target)
                .buildImpactContext();
    }

    protected void spawnCastingParticles(Spell spell) {
        if (spell.active == null || spell.active.cast == null || spell.active.cast.particles == null) {
            return;
        }
        if (guard.level().isClientSide()) {
            return;
        }
        ParticleHelper.sendBatches(guard, spell.active.cast.particles);
    }

    protected void deliverCastTick(@Nullable LivingEntity assignedTarget) {
        if (currentSpellId == null || cachedSpellEntry == null) {
            return;
        }
        SupportSpellCasting.deliver(guard, currentSpellId, cachedSpellEntry, assignedTarget, nextChannelIndex());
    }

    protected boolean tickChanneledCast(
            @Nullable LivingEntity lookTarget,
            @Nullable LivingEntity deliveryTarget,
            Runnable onComplete
    ) {
        if (currentSpellId == null || cachedSpellEntry == null) {
            return false;
        }

        Spell spell = cachedSpellEntry.value();
        guard.setCastingSpell(true);

        if (channelTicksLeft > 0) {
            if (lookTarget != null && lookTarget.isAlive()) {
                guard.getLookControl().setLookAt(lookTarget, 30.0F, 30.0F);
            }
            if (spell.target != null && spell.target.type == Spell.Target.Type.BEAM) {
                SpellEngineGuards.of(guard).setActiveBeam(spell.target.beam);
            }
            if (channelTicksLeft % 2 == 0) {
                spawnCastingParticles(spell);
            }

            if (channelTicksLeft == getChannelDuration(spell)) {
                configureChannelCastVisuals();
                deliverCastTick(deliveryTarget);
                castingDelayTicks = ticksUntilNextHit();
            } else if (--castingDelayTicks <= 0) {
                deliverCastTick(deliveryTarget);
                castingDelayTicks = ticksUntilNextHit();
            }
            channelTicksLeft--;
            return true;
        }

        SpellEngineGuards.of(guard).setActiveBeam(null);
        onComplete.run();
        return false;
    }
}