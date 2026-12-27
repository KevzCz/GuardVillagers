package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.compat.CriticalStrikeCompat;
import net.spell_engine.internals.delivery.arrow.ArrowExtension;
import net.spell_engine.mixin.entity.LivingEntityAccessor;
import org.jetbrains.annotations.Nullable;

public final class GuardTriggerEvent {

    private final Spell.Trigger.Type type;
    private final GuardEntity guard;
    @Nullable
    private final Entity aoeSource;
    @Nullable
    private final Entity target;
    private Spell.Trigger.Stage stage = Spell.Trigger.Stage.POST;
    @Nullable
    private ArrowExtension arrow;
    private boolean arrowFiredBySpell;
    @Nullable
    private Vec3 location;
    @Nullable
    private Holder<Spell> spell;
    @Nullable
    private Spell.Impact impact;
    private boolean critical;
    @Nullable
    private DamageSource damageSource;
    private float damageAmount;
    private boolean damageFatal;
    private boolean combo;
    private boolean offhand;
    @Nullable
    private Holder<MobEffect> effect;

    private GuardTriggerEvent(Spell.Trigger.Type type, GuardEntity guard, @Nullable Entity aoeSource,
                              @Nullable Entity target) {
        this.type = type;
        this.guard = guard;
        this.aoeSource = aoeSource;
        this.target = target;
    }

    public static GuardTriggerEvent arrowShot(GuardEntity guard, ArrowExtension arrow, boolean firedBySpell) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.ARROW_SHOT, guard, guard, null);
        event.arrow = arrow;
        event.arrowFiredBySpell = firedBySpell;
        return event;
    }

    public static GuardTriggerEvent arrowImpact(GuardEntity guard, ArrowExtension arrow, Entity target,
                                                DamageSource source, float amount) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.ARROW_IMPACT, guard, target, target);
        event.arrow = arrow;
        event.damage(source, amount);
        return event;
    }

    public static GuardTriggerEvent meleeImpact(GuardEntity guard, LivingEntity target, boolean combo, boolean offhand,
                                                @Nullable Holder<Spell> meleeSkill) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.MELEE_IMPACT, guard, target, target);
        LivingEntityAccessor accessor = (LivingEntityAccessor) target;
        event.damage(accessor.spellEngine_getLastDamageSource(), accessor.spellEngine_getLastDamageTaken());
        event.combo = combo;
        event.offhand = offhand;
        event.spell = meleeSkill;
        return event;
    }

    public static GuardTriggerEvent spellImpactAny(GuardEntity guard, Entity target, @Nullable Entity aoeSource,
                                                   Holder<Spell> spell) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.SPELL_IMPACT_ANY, guard, aoeSource, target);
        event.spell = spell;
        return event;
    }

    public static GuardTriggerEvent spellImpactSpecific(GuardEntity guard, Entity target, Holder<Spell> spell,
                                                        Spell.Impact impact, boolean critical,
                                                        Spell.Trigger.Stage stage) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.SPELL_IMPACT_SPECIFIC, guard, target, target);
        event.spell = spell;
        event.impact = impact;
        event.critical = critical;
        event.stage = stage;
        return event;
    }

    public static GuardTriggerEvent spellCast(GuardEntity guard, Holder<Spell> spell, @Nullable Entity target) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.SPELL_CAST, guard, guard,
                target != null ? target : guard);
        event.spell = spell;
        return event;
    }

    public static GuardTriggerEvent spellAreaImpact(GuardEntity guard, @Nullable Entity target, Vec3 location,
                                                    Holder<Spell> spell) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.SPELL_AREA_IMPACT, guard, target, target);
        event.location = location;
        event.spell = spell;
        return event;
    }

    public static GuardTriggerEvent effectTick(GuardEntity guard, Holder<MobEffect> effect) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.EFFECT_TICK, guard, guard, null);
        event.effect = effect;
        return event;
    }

    public static GuardTriggerEvent damageIncoming(GuardEntity guard, DamageSource source, Entity attacker,
                                                   float amount) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.DAMAGE_TAKEN, guard, guard, attacker);
        event.stage = Spell.Trigger.Stage.PRE;
        event.damage(source, amount);
        event.damageFatal = amount >= guard.getHealth();
        return event;
    }

    public static GuardTriggerEvent damageTaken(GuardEntity guard, DamageSource source, Entity attacker, float amount) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.DAMAGE_TAKEN, guard, attacker, attacker);
        event.damage(source, amount);
        return event;
    }

    public static GuardTriggerEvent shieldBlock(GuardEntity guard, DamageSource source, Entity attacker, float amount) {
        GuardTriggerEvent event = new GuardTriggerEvent(Spell.Trigger.Type.SHIELD_BLOCK, guard, guard, attacker);
        event.damage(source, amount);
        return event;
    }

    private void damage(@Nullable DamageSource source, float amount) {
        this.damageSource = source;
        this.damageAmount = amount;
        this.critical = source != null && CriticalStrikeCompat.isCriticalStrike(source);
    }

    @Nullable
    public Entity targetFor(Spell.Trigger trigger) {
        if (trigger.target_override != null) {
            return select(trigger.target_override);
        }
        return firstPresent(target, aoeSource);
    }

    @Nullable
    public Entity aoeSourceFor(Spell.Trigger trigger) {
        if (trigger.aoe_source_override != null) {
            return select(trigger.aoe_source_override);
        }
        return firstPresent(aoeSource, target);
    }

    @Nullable
    private Entity select(Spell.Trigger.TargetSelector selector) {
        return switch (selector) {
            case CASTER -> guard;
            case AOE_SOURCE -> aoeSource;
            case TARGET -> target;
        };
    }

    private Entity firstPresent(@Nullable Entity first, @Nullable Entity second) {
        if (first != null) {
            return first;
        }
        return second != null ? second : guard;
    }

    public Spell.Trigger.Type type() {
        return type;
    }

    public Spell.Trigger.Stage stage() {
        return stage;
    }

    public GuardEntity guard() {
        return guard;
    }

    @Nullable
    public Entity target() {
        return target;
    }

    @Nullable
    public ArrowExtension arrow() {
        return arrow;
    }

    public boolean arrowFiredBySpell() {
        return arrowFiredBySpell;
    }

    @Nullable
    public Vec3 location() {
        return location;
    }

    @Nullable
    public Holder<Spell> spell() {
        return spell;
    }

    @Nullable
    public Spell.Impact impact() {
        return impact;
    }

    public boolean critical() {
        return critical;
    }

    @Nullable
    public DamageSource damageSource() {
        return damageSource;
    }

    public float damageAmount() {
        return damageAmount;
    }

    public boolean damageFatal() {
        return damageFatal;
    }

    public boolean combo() {
        return combo;
    }

    public boolean offhand() {
        return offhand;
    }

    @Nullable
    public Holder<MobEffect> effect() {
        return effect;
    }
}
