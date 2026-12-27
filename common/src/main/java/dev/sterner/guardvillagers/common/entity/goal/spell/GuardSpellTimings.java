package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.common.animation.GuardAnimationDurations;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.utils.AttributeModifierUtil;

import java.util.List;

public final class GuardSpellTimings {

    private static final int TICKS_PER_SECOND = 20;

    private GuardSpellTimings() {}

    public static int attackDurationTicks(LivingEntity caster, Spell.Delivery.Melee.Attack attack) {
        if (attack.duration > 0) {
            return attack.duration;
        }
        double speed = weaponAttackSpeed(caster);
        if (attack.attack_speed_multiplier > 0) {
            speed *= attack.attack_speed_multiplier;
        }
        return speed <= 0 ? TICKS_PER_SECOND : Math.max(1, (int) Math.round(TICKS_PER_SECOND / speed));
    }

    public static int strikeDelayTicks(LivingEntity caster, Spell.Delivery.Melee.Attack attack) {
        return Math.max(0, Math.round(attackDurationTicks(caster, attack) * attack.delay));
    }

    public static int strikeStepTicks(LivingEntity caster, Spell.Delivery.Melee.Attack attack) {
        return Math.max(1, Math.round(attackDurationTicks(caster, attack) * attack.additional_strike_delay));
    }

    private static double weaponAttackSpeed(LivingEntity caster) {
        if (caster.getAttributes().hasAttribute(Attributes.ATTACK_SPEED)) {
            return caster.getAttributeValue(Attributes.ATTACK_SPEED);
        }
        return Attributes.ATTACK_SPEED.value().getDefaultValue()
                + AttributeModifierUtil.flatBonusFrom(caster.getMainHandItem(), Attributes.ATTACK_SPEED);
    }

    public static int channeledMeleeFollowThroughTicks(GuardEntity guard, Spell spell) {
        if (!SpellParameters.isChanneled(spell)
                || spell.deliver == null
                || spell.deliver.type != Spell.Delivery.Type.MELEE
                || spell.deliver.melee == null
                || spell.deliver.melee.attacks == null
                || spell.deliver.melee.attacks.isEmpty()) {
            return 0;
        }
        Spell.Delivery.Melee.Attack last = spell.deliver.melee.attacks.get(spell.deliver.melee.attacks.size() - 1);
        int pendingDelay = strikeDelayTicks(guard, last);
        return pendingDelay + Math.min(6, attackAnimationTicks(guard, last) / 2) + 2;
    }

    public static int meleeFollowThroughTicks(GuardEntity guard, Spell spell) {
        if (spell.deliver == null || spell.deliver.type != Spell.Delivery.Type.MELEE
                || spell.deliver.melee == null || spell.deliver.melee.attacks == null) {
            return 0;
        }
        if (SpellParameters.isChanneled(spell)) {
            return 0;
        }

        List<Spell.Delivery.Melee.Attack> attacks = spell.deliver.melee.attacks;
        if (attacks.size() > 1) {
            return chainedAttackDurationTicks(guard, spell, attacks);
        }

        Spell.Delivery.Melee.Attack attack = attacks.get(0);
        int start = strikeDelayTicks(guard, attack);
        int strikeSpan = attack.additional_strikes * strikeStepTicks(guard, attack);
        int animTicks = attackAnimationTicks(guard, attack);
        return start + strikeSpan + animTicks + 2;
    }

    private static int chainedAttackDurationTicks(GuardEntity guard, Spell spell,
                                                  List<Spell.Delivery.Melee.Attack> attacks) {
        int scheduleAt = 0;
        int endAt = 0;
        for (Spell.Delivery.Melee.Attack attack : attacks) {
            scheduleAt += strikeDelayTicks(guard, attack);
            int strikeSpan = attack.additional_strikes * strikeStepTicks(guard, attack);
            int attackEnd = scheduleAt + Math.max(attackAnimationTicks(guard, attack), strikeSpan);
            endAt = Math.max(endAt, attackEnd);
        }
        return endAt + 2;
    }

    private static int attackAnimationTicks(GuardEntity guard, Spell.Delivery.Melee.Attack attack) {
        if (attack.animation == null) {
            return attackDurationTicks(guard, attack);
        }
        String id = GuardCastVisuals.resolveAnimationId(guard, attack.animation);
        float speed = GuardCastVisuals.effectiveAnimationSpeed(guard, attack.animation);
        return id != null ? GuardCastVisuals.swingDurationTicks(id, speed) : 8;
    }

    public static int postDeliverWaitTicks(GuardEntity guard, Spell spell) {
        int melee = meleeFollowThroughTicks(guard, spell);
        int releaseAnim = 0;
        if (spell.release != null && spell.release.animation != null) {
            String id = GuardCastVisuals.resolveReleaseAnimationId(guard, spell);
            if (id != null) {
                float speed = GuardCastVisuals.effectiveAnimationSpeed(guard, spell.release.animation);
                releaseAnim = GuardAnimationDurations.durationTicks(id, speed);
            }
        }
        return Math.max(Math.max(melee, releaseAnim), GuardCastVisuals.abilityAnimationTicks(guard, spell));
    }

    public static boolean isMeleeDelivery(Spell spell) {
        return spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.MELEE;
    }
}
