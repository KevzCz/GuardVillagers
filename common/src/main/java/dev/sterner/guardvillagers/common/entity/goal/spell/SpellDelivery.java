package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardSpellManager;
import dev.sterner.guardvillagers.common.entity.LivingEntitySpellMeleeAccess;
import dev.sterner.guardvillagers.compat.spellengine.GuardEngineDelivery;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuardBrain;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.api.spell.ExternalSpellSchools;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.fx.Fx;
import net.spell_engine.api.spell.fx.ParticleGroup;
import net.spell_engine.fx.ModelEffectHelper;
import net.spell_engine.fx.ParticleHelper;
import net.spell_engine.fx.ReleaseFx;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.SpellModifiers;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.delivery.CloudPlacer;
import net.spell_engine.internals.delivery.ProjectileLauncher;
import net.spell_engine.internals.delivery.melee.Melee;
import net.spell_engine.internals.impact.SpellImpacts;
import net.spell_engine.internals.target.SpellIntents;
import net.spell_engine.internals.target.SpellTarget;
import net.spell_engine.utils.TargetHelper;
import net.spell_engine.utils.WorldScheduler;
import net.spell_power.api.SpellSchool;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SpellDelivery {

    private static final float FULL_CHARGE = 1.0F;
    private static final float ONE_TICK = 1.0F;
    private static final int UNCAPPED_IMPACT_SOUNDS = 999;
    private static final float DEFAULT_ATTACK_ARC = 120.0F;
    private static final float SPINNING_ATTACK_ARC = 270.0F;
    private static final int MIN_SLIDE_TICKS = 10;
    private static final int SLIDE_TAIL_TICKS = 5;
    private static final double FRESH_SUMMON_RADIUS = 6.0;
    private static final int FRESH_SUMMON_TICKS = 3;
    private static final String NO_ATTACK_ID = "";

    private static final String PROJECTILE_LABEL = "PROJECTILE";
    private static final String SHOOT_ARROW_LABEL = "SHOOT_ARROW";
    private static final String METEOR_LABEL = "METEOR";
    private static final String CLOUD_LABEL = "CLOUD";
    private static final String STASH_EFFECT_LABEL = "STASH_EFFECT";
    private static final String AFFECT_ARROW_LABEL = "AFFECT_ARROW";
    private static final String CUSTOM_LABEL = "CUSTOM";
    private static final String MELEE_LABEL = "MELEE";
    private static final String BEAM_HITS = "beam";
    private static final String AREA_HITS = "area";
    private static final String DIRECT_HITS = "direct";
    private static final String BOTH_DAMAGE = "spell+weapon";
    private static final String SPELL_DAMAGE = "spell";
    private static final String WEAPON_DAMAGE = "weapon";

    private static final ResourceLocation MELEE_DAMAGE_BONUS = GuardVillagers.id("spell_melee_damage");
    private static final ResourceLocation DUAL_WIELD_BONUS = GuardVillagers.id("spell_melee_dual_wield");

    public static boolean deliverSpell(SpellContext context, int channelIndex) {
        SpellContext prepared = withChannelProgress(context, channelIndex);
        Spell spell = prepared.spell();
        LivingEntity caster = prepared.caster();
        if (caster instanceof GuardEntity guard) {
            SpellEngineGuards.of(guard).triggers().imposeAttemptCooldown(prepared.entry());
        }

        int delay = spell.deliver.delay;
        if (delay <= 0 || spell.deliver.type == Spell.Delivery.Type.STASH_EFFECT) {
            return deliverSpellNow(prepared);
        }

        if (caster instanceof GuardEntity guard && GuardCastVisuals.holdsCastThroughDelivery(spell)) {
            holdCastPose(guard, spell);
        }
        runAfter(caster, delay, () -> deliverSpellNow(refreshContextForDelivery(prepared)));
        return true;
    }

    private static boolean deliverSpellNow(SpellContext context) {
        orientCasterTowardTarget(context);
        switch (context.spell().deliver.type) {
            case MELEE -> castMeleeDelivery(context);
            case SHOOT_ARROW -> castArrow(context);
            case PROJECTILE -> castProjectile(context);
            case METEOR -> castMeteor(context);
            case CLOUD -> castCloud(context);
            case AFFECT_ARROW -> castAffectArrow(context);
            case DIRECT -> castDirect(context);
            case STASH_EFFECT -> {
                castStashEffect(context);
                return true;
            }
            case CUSTOM -> {
                if (!castCustom(context)) {
                    return false;
                }
            }
        }
        finishDelivery(context);
        return true;
    }

    private static void finishDelivery(SpellContext context) {
        if (!releasesFx(context)) {
            return;
        }
        ReleaseFx.send(context.caster().level(), context.caster(), context.entry(), FULL_CHARGE);
        triggerGuardReleaseVisuals(context);
    }

    private static boolean releasesFx(SpellContext context) {
        Spell spell = context.spell();
        if (!SpellParameters.isChanneled(spell) || spell.active.cast.channelReleaseFx()) {
            return true;
        }
        int hits = GuardCastVisuals.channelHits(context.caster(), context.entry());
        return context.impactContext().channelTickIndex() >= hits - 1;
    }

    private static void runAfter(LivingEntity caster, int ticks, Runnable action) {
        if (ticks <= 0) {
            action.run();
            return;
        }
        ((WorldScheduler) caster.level()).schedule(ticks, () -> {
            if (caster.isAlive()) {
                action.run();
            }
        });
    }

    private static void holdCastPose(GuardEntity guard, Spell spell) {
        String pose = GuardCastVisuals.resolveCastAnimationId(guard, spell);
        GuardCastVisuals.beginCastPoseHold(guard,
                pose == null || pose.isEmpty() ? guard.getCastAnimationId() : pose);
    }

    private static void triggerGuardReleaseVisuals(SpellContext context) {
        Spell spell = context.spell();
        if (!(context.caster() instanceof GuardEntity guard) || !GuardCastVisuals.hasReleaseAnimation(spell)) {
            return;
        }
        if (!hasMeleeAttacks(spell)) {
            GuardCastVisuals.beginReleasePhase(guard, spell);
            return;
        }

        Spell.Delivery.Melee.Attack firstAttack = spell.deliver.melee.attacks.getFirst();
        String releaseId = GuardCastVisuals.resolveReleaseAnimationId(guard, spell);
        String attackId = GuardCastVisuals.resolveAnimationId(guard, firstAttack.animation);
        if (releaseId != null && releaseId.equals(attackId)) {
            int strikeDelay = GuardSpellTimings.strikeDelayTicks(guard, firstAttack);
            if (strikeDelay > 0) {
                GuardCastVisuals.scheduleAfterTicks(guard, strikeDelay, () -> {
                    if (guard.isAlive()) {
                        GuardCastVisuals.beginReleasePhase(guard, spell);
                    }
                });
            }
        } else if (attackId == null || releaseId != null) {
            GuardCastVisuals.beginReleasePhase(guard, spell);
        }
    }

    private static boolean hasMeleeAttacks(Spell spell) {
        return GuardSpellTimings.isMeleeDelivery(spell) && spell.deliver.melee != null
                && spell.deliver.melee.attacks != null && !spell.deliver.melee.attacks.isEmpty();
    }

    private static void orientCasterTowardTarget(SpellContext context) {
        if (context.target() == null || !context.target().isAlive()) {
            return;
        }
        LivingEntity caster = context.caster();
        float yaw = GuardMeleeTargeting.resolveStrikeYaw(caster, context.target());
        caster.setYRot(yaw);
        caster.setYBodyRot(yaw);
        caster.setYHeadRot(yaw);
    }

    private static SpellContext refreshContextForDelivery(SpellContext context) {
        LivingEntity target = context.target();
        if (context.caster() instanceof GuardEntity guard) {
            LivingEntity liveTarget = guard.getTarget();
            if (liveTarget != null && liveTarget.isAlive()) {
                target = liveTarget;
            }
        }
        return context.with(target, context.impactContext().position(resolveImpactPosition(context)));
    }

    private static SpellContext withChannelProgress(SpellContext context, int channelIndex) {
        Spell spell = context.spell();
        if (!SpellParameters.isChanneled(spell)) {
            return context;
        }
        float interval = GuardCastVisuals.channelDurationTicks(context.caster(), spell)
                / (float) SpellParameters.channelTicks(context.caster(), context.entry());
        float output = SpellParameters.channelValueMultiplier(spell) / Math.min(interval, ONE_TICK);
        SpellExecution.ImpactContext base = context.impactContext();
        return context.with(context.target(), new SpellExecution.ImpactContext(
                output,
                base.distance(),
                base.position(),
                base.power(),
                base.focusMode(),
                channelIndex,
                base.effectiveCasterId(),
                base.chargeModifier(),
                base.charge()
        ));
    }

    private static Vec3 resolveImpactPosition(SpellContext context) {
        LivingEntity caster = context.caster();
        Spell spell = context.spell();

        if (spell.target.type == Spell.Target.Type.AIM && spell.target.aim != null) {
            Vec3 aimPoint = context.target() != null
                    ? SpellCombatTargeting.casterCenter(context.target())
                    : caster.getEyePosition();
            if (spell.target.aim.reposition_vertically != 0) {
                Vec3 grounded = TargetHelper.findSolidBelow(
                        caster, aimPoint, caster.level(), spell.target.aim.reposition_vertically);
                if (grounded != null) {
                    return grounded;
                }
            }
            return aimPoint;
        }

        return context.impactContext().position() != null
                ? context.impactContext().position()
                : caster.position();
    }

    private static Vec3 groundTarget(SpellContext context) {
        return context.target() != null ? context.target().position() : context.caster().position();
    }

    private static void castArrow(SpellContext context) {
        if (context.spell().deliver.shoot_arrow == null) {
            logError(context, SHOOT_ARROW_LABEL, "Missing shoot_arrow configuration - attempting direct cast");
            castDirect(context);
            return;
        }
        logCast(context, SHOOT_ARROW_LABEL);
        try {
            GuardSpellArrowDelivery.shoot(context);
        } catch (Exception e) {
            logError(context, SHOOT_ARROW_LABEL, "Failed to shoot arrow: " + e.getMessage() + " - falling back to direct cast");
            castDirect(context);
            return;
        }
        swing(context);
    }

    private static void castProjectile(SpellContext context) {
        if (context.spell().deliver.projectile == null) {
            logError(context, PROJECTILE_LABEL, "Missing projectile configuration - attempting direct cast");
            castDirect(context);
            return;
        }
        logCast(context, PROJECTILE_LABEL);
        try {
            ProjectileLauncher.shootProjectile(
                    context.caster().level(),
                    context.caster(),
                    context.target(),
                    context.entry(),
                    context.impactContext()
            );
        } catch (Exception e) {
            logError(context, PROJECTILE_LABEL, "Failed to shoot projectile: " + e.getMessage() + " - falling back to direct cast");
            castDirect(context);
            return;
        }
        swing(context);
    }

    private static void castMeteor(SpellContext context) {
        if (context.spell().deliver.meteor == null) {
            logError(context, METEOR_LABEL, "Missing meteor configuration in spell deliver data");
            castDirect(context);
            return;
        }
        logCast(context, METEOR_LABEL);
        ProjectileLauncher.fallProjectile(
                context.caster().level(),
                context.caster(),
                context.target(),
                groundTarget(context),
                context.entry(),
                context.impactContext()
        );
        swing(context);
    }

    private static void castCloud(SpellContext context) {
        Spell spell = context.spell();
        if (spell.deliver.clouds == null || spell.deliver.clouds.isEmpty()) {
            logError(context, CLOUD_LABEL, "Missing cloud configuration in spell deliver data");
            castDirect(context);
            return;
        }
        logCast(context, CLOUD_LABEL);
        CloudPlacer.placeCloud(
                context.caster().level(),
                context.caster(),
                context.target(),
                groundTarget(context),
                context.entry(),
                context.impactContext()
        );
        swing(context);
    }

    private static void castDirect(SpellContext context) {
        Spell spell = context.spell();
        logCast(context, spell.target.type.name());
        switch (spell.target.type) {
            case BEAM -> deliverTo(context, SpellCombatTargeting.resolveSpellTargets(context), null, BEAM_HITS);
            case AREA -> deliverTo(context, SpellCombatTargeting.resolveSpellTargets(context),
                    SpellCombatTargeting.targetArea(spell), AREA_HITS);
            default -> {
                deliverTo(context, directTargets(context), null, DIRECT_HITS);
                registerFreshSpellSummons(context);
            }
        }
        swing(context);
    }

    private static void deliverTo(SpellContext context, List<Entity> targets, @Nullable Spell.Target.Area area,
                                  String label) {
        LivingEntity caster = context.caster();
        float range = SpellCombatTargeting.searchRange(caster, context.entry());
        int hits = SpellCombatTargeting.deliverImpacts(
                context, targets, area, SpellCombatTargeting.casterCenter(caster), range * range);
        if (caster instanceof GuardEntity guard) {
            SpellCombatTargeting.broadcastHitSummary(
                    guard, guard.level(), context.spellId().getPath(), label, hits, targets.size(), range);
        }
    }

    private static List<Entity> directTargets(SpellContext context) {
        Spell spell = context.spell();
        LivingEntity caster = context.caster();
        boolean aimed = spell.target.type == Spell.Target.Type.AIM || spell.target.type == Spell.Target.Type.CASTER;
        if (!aimed) {
            return List.of(hasSelfTargetingImpact(spell) || context.target() == null ? caster : context.target());
        }
        if (hasAssignedSupportTarget(spell, context)) {
            return List.of(context.target());
        }
        List<Entity> resolved = SpellCombatTargeting.resolveSpellTargets(context);
        if (resolved.isEmpty() && SpellIntents.impactIntents(spell).contains(SpellTarget.Intent.HELPFUL)) {
            return List.of(caster);
        }
        return resolved;
    }

    private static boolean hasAssignedSupportTarget(Spell spell, SpellContext context) {
        LivingEntity assigned = context.target();
        if (assigned == null || !assigned.isAlive() || spell.impacts.isEmpty()) {
            return false;
        }
        boolean heals = spell.impacts.stream().anyMatch(impact -> impact.action != null
                && impact.action.type == Spell.Impact.Action.Type.HEAL);
        return heals || !GuardSpellManager.hasDamageImpact(spell);
    }

    private static boolean hasSelfTargetingImpact(Spell spell) {
        if (GuardSpellManager.hasDamageImpact(spell)) {
            return false;
        }
        return spell.impacts.stream().anyMatch(impact -> impact.action != null
                && (impact.action.apply_to_caster
                || impact.action.type == Spell.Impact.Action.Type.HEAL
                || impact.action.type == Spell.Impact.Action.Type.SPAWN
                || impact.action.type == Spell.Impact.Action.Type.SUMMON));
    }

    private static void registerFreshSpellSummons(SpellContext context) {
        if (!(context.caster() instanceof GuardEntity guard) || guard.level().isClientSide()) {
            return;
        }
        Set<ResourceLocation> spawnTypes = collectSpawnEntityTypes(context.spell());
        if (spawnTypes.isEmpty()) {
            return;
        }
        AABB box = guard.getBoundingBox().inflate(FRESH_SUMMON_RADIUS);
        for (LivingEntity entity : guard.level().getEntitiesOfClass(LivingEntity.class, box,
                candidate -> candidate != guard && candidate.tickCount <= FRESH_SUMMON_TICKS)) {
            if (spawnTypes.contains(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
                guard.registerSpellSummon(entity);
            }
        }
    }

    private static Set<ResourceLocation> collectSpawnEntityTypes(Spell spell) {
        Set<ResourceLocation> types = new HashSet<>();
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action == null
                    || impact.action.type != Spell.Impact.Action.Type.SPAWN
                    || impact.action.spawns == null) {
                continue;
            }
            for (Spell.Impact.Action.Spawn spawn : impact.action.spawns) {
                ResourceLocation id = spawn.entity_type_id == null
                        ? null
                        : ResourceLocation.tryParse(spawn.entity_type_id);
                if (id != null) {
                    types.add(id);
                }
            }
        }
        return types;
    }

    private static void castStashEffect(SpellContext context) {
        Spell.Delivery.StashEffect stash = context.spell().deliver.stash_effect;
        ResourceLocation effectId = stash == null ? null : ResourceLocation.tryParse(stash.id);
        if (effectId == null || BuiltInRegistries.MOB_EFFECT.getHolder(effectId).isEmpty()) {
            logError(context, STASH_EFFECT_LABEL, "Missing stash_effect configuration or unknown status effect");
            return;
        }
        logCast(context, STASH_EFFECT_LABEL);
        GuardEngineDelivery.resolve(context.caster(), context.entry(),
                SpellTarget.SearchResult.of(SpellCombatTargeting.resolveSpellTargets(context)),
                context.impactContext(),
                success -> {
                    swing(context);
                    finishDelivery(context);
                });
    }

    private static void castAffectArrow(SpellContext context) {
        logCast(context, AFFECT_ARROW_LABEL);
        if (context.caster() instanceof GuardEntity guard) {
            SpellEngineGuards.of(guard).getArrowShootContext().activeSpells.add(context.entry());
        }
        swing(context);
    }

    private static boolean castCustom(SpellContext context) {
        logCast(context, CUSTOM_LABEL);
        boolean delivered = GuardEngineDelivery.custom(
                context.caster(), context.entry(), customTargets(context), context.impactContext());
        if (delivered && !GuardSpellManager.isSelfContainedAbility(context.spell())) {
            swing(context);
        }
        return delivered;
    }

    private static SpellTarget.SearchResult customTargets(SpellContext context) {
        LivingEntity caster = context.caster();
        return switch (context.spell().target.type) {
            case AIM -> context.target() != null && context.target().isAlive()
                    ? SpellTarget.SearchResult.of(context.target())
                    : SpellTarget.SearchResult.of(caster.getEyePosition().add(
                            caster.getLookAngle().scale(SpellCombatTargeting.searchRange(caster, context.entry()))));
            case AREA, BEAM -> SpellTarget.SearchResult.of(SpellCombatTargeting.resolveSpellTargets(context));
            default -> SpellTarget.SearchResult.empty();
        };
    }

    public static void castMeleeDelivery(SpellContext context) {
        Spell spell = context.spell();
        LivingEntity caster = context.caster();

        if (!hasMeleeAttacks(spell)) {
            logError(context, MELEE_LABEL, "Missing melee attack list - falling back to direct cast");
            castDirect(context);
            return;
        }
        if (caster instanceof GuardEntity guard && GuardCastVisuals.holdsCastThroughMeleeStrike(spell)) {
            holdCastPose(guard, spell);
        }
        logCast(context, MELEE_LABEL);

        int strikeAt = 0;
        for (Spell.Delivery.Melee.Attack attack : attacksOf(context)) {
            strikeAt += GuardSpellTimings.strikeDelayTicks(caster, attack);
            scheduleMeleeAttack(context, attack, strikeAt);
        }
    }

    private static List<Spell.Delivery.Melee.Attack> attacksOf(SpellContext context) {
        List<Spell.Delivery.Melee.Attack> authored = context.spell().deliver.melee.attacks;
        List<Spell.Delivery.Melee.Attack> attacks = new ArrayList<>();
        if (SpellParameters.isChanneled(context.spell())) {
            attacks.add(authored.get(Math.floorMod(context.impactContext().channelTickIndex(), authored.size())));
        } else {
            attacks.addAll(authored);
        }
        for (Spell.Modifier modifier : modifiersOf(context)) {
            if (modifier.melee_attacks != null) {
                attacks.addAll(modifier.melee_attacks);
            }
        }
        return attacks;
    }

    private static List<Spell.Modifier> modifiersOf(SpellContext context) {
        return SpellModifiers.of(context.caster(), context.entry(), context.impactContext().chargeModifier());
    }

    private static void scheduleMeleeAttack(SpellContext context, Spell.Delivery.Melee.Attack attack, int strikeAt) {
        LivingEntity caster = context.caster();
        Set<LivingEntity> alreadyHit = Collections.synchronizedSet(new HashSet<>());
        runAfter(caster, strikeAt, () -> {
            sendSwingVisuals(caster, attack);
            executeMeleeAttack(refreshContextForDelivery(context), attack, alreadyHit, true);
        });
        int step = GuardSpellTimings.strikeStepTicks(caster, attack);
        for (int strike = 1; strike <= attack.additional_strikes; strike++) {
            runAfter(caster, strikeAt + strike * step,
                    () -> executeMeleeAttack(refreshContextForDelivery(context), attack, alreadyHit, false));
        }
    }

    private static void sendSwingVisuals(LivingEntity caster, Spell.Delivery.Melee.Attack attack) {
        if (attack.visuals == null) {
            return;
        }
        Fx.Visuals visuals = attack.visuals.resolved(Fx.Context.NONE);
        List<ParticleGroup> particles = SpellParticleHelper.sanitize(visuals.particles);
        if (!SpellParticleHelper.isEmpty(particles)) {
            ParticleHelper.sendBatches(caster, particles);
        }
        ModelEffectHelper.spawn(caster.level(), caster.position(), caster.getYRot(), visuals.models, caster);
    }

    private static void executeMeleeAttack(SpellContext context, Spell.Delivery.Melee.Attack attack,
                                           Set<LivingEntity> alreadyHit, boolean primaryStrike) {
        LivingEntity caster = context.caster();
        orientCasterTowardTarget(context);

        float strikeYaw = GuardMeleeTargeting.resolveStrikeYaw(caster, context.target());
        List<LivingEntity> candidates = GuardMeleeTargeting.findTargets(
                caster,
                context.target(),
                attack.hitbox,
                SpellCombatTargeting.searchRange(caster, context.entry()),
                strikeYaw,
                caster.getXRot()
        );
        strikeTargets(context, attack, candidates, alreadyHit);

        if (primaryStrike) {
            playAttackAnimation(context, attack);
            applyMomentum(context, attack, strikeYaw);
            applySlide(context, attack);
            GuardSpellSounds.play(caster.level(), caster, attack.swing_sound);
        }
        swing(context);
    }

    private static void strikeTargets(SpellContext context, Spell.Delivery.Melee.Attack attack,
                                      List<LivingEntity> candidates, Set<LivingEntity> alreadyHit) {
        LivingEntity caster = context.caster();
        AttributeInstance damage = caster.getAttribute(Attributes.ATTACK_DAMAGE);
        SpellEngineGuardBrain brain = caster instanceof GuardEntity guard ? SpellEngineGuards.of(guard) : null;
        int impactSounds = attack.impact_sound_cap > 0 ? attack.impact_sound_cap : UNCAPPED_IMPACT_SOUNDS;

        applyDamageBonus(damage, DUAL_WIELD_BONUS, dualWieldBonus(caster, context.spell()));
        applyDamageBonus(damage, MELEE_DAMAGE_BONUS, meleeDamageBonus(context, attack));
        if (brain != null) {
            brain.setActiveMeleeSkill(context.entry());
        }
        try {
            for (LivingEntity target : candidates) {
                if (!attack.additional_hits_on_same_target && alreadyHit.contains(target)) {
                    continue;
                }
                if (!strike(context, attack, target)) {
                    continue;
                }
                alreadyHit.add(target);
                if (impactSounds > 0) {
                    GuardSpellSounds.play(caster.level(), target, attack.impact_sound);
                    impactSounds--;
                }
            }
        } finally {
            if (brain != null) {
                brain.setActiveMeleeSkill(null);
            }
            removeDamageBonus(damage, MELEE_DAMAGE_BONUS);
            removeDamageBonus(damage, DUAL_WIELD_BONUS);
        }
    }

    private static boolean strike(SpellContext context, Spell.Delivery.Melee.Attack attack, LivingEntity target) {
        LivingEntity caster = context.caster();
        clearMeleeDamageInvulnerability(target);

        boolean weaponHit = false;
        if (caster instanceof GuardEntity guard) {
            weaponHit = guard.trySpellMeleeWeaponHit(target);
        } else if (caster instanceof Mob mob) {
            weaponHit = mob.doHurtTarget(target);
        }
        boolean spellHit = !context.getImpacts().isEmpty()
                && SpellImpacts.meleeImpact(caster, List.of(target), context.entry(), context.impactContext());

        if (!weaponHit && !spellHit) {
            return false;
        }
        if (caster instanceof GuardEntity guard) {
            String dealt = weaponHit && spellHit ? BOTH_DAMAGE : spellHit ? SPELL_DAMAGE : WEAPON_DAMAGE;
            GuardDebugManager.broadcast(guard,
                    () -> "⚔️ " + context.spellId().getPath() + " ("
                            + SpellCombatTargeting.meleeAttackLabel(guard, attack) + ", " + dealt + ") → "
                            + target.getName().getString(),
                    ChatFormatting.GREEN);
        }
        return true;
    }

    private static float meleeDamageBonus(SpellContext context, Spell.Delivery.Melee.Attack attack) {
        float bonus = attack.damage_bonus;
        for (Spell.Modifier modifier : modifiersOf(context)) {
            bonus += modifier.melee_damage_multiplier;
        }
        return bonus;
    }

    private static float dualWieldBonus(LivingEntity caster, Spell spell) {
        if (spell.school != ExternalSpellSchools.PHYSICAL_MELEE_DUAL) {
            return 0.0F;
        }
        SpellSchool.QueryArgs query = new SpellSchool.QueryArgs(caster);
        double single = ExternalSpellSchools.PHYSICAL_MELEE.getValue(SpellSchool.Trait.POWER, query);
        double dual = ExternalSpellSchools.PHYSICAL_MELEE_DUAL.getValue(SpellSchool.Trait.POWER, query);
        return single <= 0 ? 0.0F : (float) (dual / single) - 1.0F;
    }

    private static void applyDamageBonus(@Nullable AttributeInstance damage, ResourceLocation id, float bonus) {
        if (damage != null && bonus != 0) {
            damage.addOrUpdateTransientModifier(
                    new AttributeModifier(id, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void removeDamageBonus(@Nullable AttributeInstance damage, ResourceLocation id) {
        if (damage != null) {
            damage.removeModifier(id);
        }
    }

    private static void playAttackAnimation(SpellContext context, Spell.Delivery.Melee.Attack attack) {
        if (!(context.caster() instanceof GuardEntity guard)) {
            return;
        }
        String attackAnimation = GuardCastVisuals.resolveAnimationId(guard, attack.animation);
        if (attackAnimation != null
                && !attackAnimation.equals(GuardCastVisuals.resolveReleaseAnimationId(guard, context.spell()))) {
            GuardCastVisuals.playPerAttackSwing(guard, attack);
        }
    }

    private static void applyMomentum(SpellContext context, Spell.Delivery.Melee.Attack attack, float strikeYaw) {
        LivingEntity caster = context.caster();
        float momentum = attack.forward_momentum;
        for (Spell.Modifier modifier : modifiersOf(context)) {
            momentum += modifier.melee_momentum_add;
        }
        float arc = attack.hitbox != null && attack.hitbox.arc > 0 ? attack.hitbox.arc : DEFAULT_ATTACK_ARC;
        boolean canPush = caster.onGround() || attack.allow_momentum_airborne
                || context.spell().deliver.melee.allow_airborne;
        if (momentum <= 0 || arc >= SPINNING_ATTACK_ARC || !canPush) {
            return;
        }
        Vec3 push = new Vec3(0, 0, 1)
                .yRot((float) Math.toRadians(-strikeYaw))
                .scale(momentum);
        caster.push(push.x, 0, push.z);
        caster.hurtMarked = true;
    }

    private static void applySlide(SpellContext context, Spell.Delivery.Melee.Attack attack) {
        if (!(context.caster() instanceof GuardEntity guard)) {
            return;
        }
        float slip = attack.movement_slipperiness;
        for (Spell.Modifier modifier : modifiersOf(context)) {
            slip += modifier.melee_slipperiness_add;
        }
        if (slip <= 0) {
            return;
        }
        int strikeDelay = GuardSpellTimings.strikeDelayTicks(guard, attack);
        int duration = attack.duration > 0
                ? attack.duration
                : Math.max(MIN_SLIDE_TICKS, strikeDelay + SLIDE_TAIL_TICKS);
        SpellEngineGuards.of(guard).setMeleeSkillAttack(new Melee.ActiveAttack(
                new Melee.Attack(
                        duration,
                        strikeDelay,
                        attack.additional_strikes,
                        GuardSpellTimings.strikeStepTicks(guard, attack),
                        attack.additional_hits_on_same_target,
                        attack.attack_speed_multiplier,
                        attack.forward_momentum,
                        attack.allow_momentum_airborne,
                        attack.movement_speed,
                        slip,
                        SpellCombatTargeting.searchRange(guard, context.entry()),
                        attack.hitbox,
                        attack.animation,
                        Melee.AttackContext.of(context.spellId(), attack.id != null ? attack.id : NO_ATTACK_ID,
                                context.impactContext().charge())
                ),
                guard.tickCount,
                guard.getMainHandItem().getItem()
        ));
    }

    private static void swing(SpellContext context) {
        context.caster().swing(InteractionHand.MAIN_HAND, true);
    }

    private static void clearMeleeDamageInvulnerability(LivingEntity target) {
        ((LivingEntitySpellMeleeAccess) target).guardvillagers$clearMeleeDamageInvulnerability();
    }

    private static void logCast(SpellContext context, String deliveryType) {
        if (context.caster() instanceof GuardEntity guard) {
            GuardDebugManager.broadcast(guard,
                    () -> "✨ " + context.spellId().getPath() + " [" + deliveryType + "] Power: "
                            + (float) context.impactContext().power().baseValue(),
                    ChatFormatting.LIGHT_PURPLE);
        }
    }

    private static void logError(SpellContext context, String deliveryType, String reason) {
        GuardVillagers.LOGGER.error("Failed to cast spell {} with delivery type {}: {}",
                context.spellId(), deliveryType, reason);
        if (context.caster() instanceof GuardEntity guard) {
            GuardDebugManager.broadcast(guard,
                    "❌ " + context.spellId().getPath() + " [" + deliveryType + "] - " + reason,
                    ChatFormatting.RED);
        }
    }
}
