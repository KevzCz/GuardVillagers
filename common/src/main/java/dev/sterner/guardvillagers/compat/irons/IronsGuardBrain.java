package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.ai.GuardAllies;
import dev.sterner.guardvillagers.common.ai.GuardWeaponArchetype;
import dev.sterner.guardvillagers.common.animation.GuardAnimationTasks;
import dev.sterner.guardvillagers.common.entity.GrantedSpell;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardEntityLootTables;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import dev.sterner.guardvillagers.common.magic.GuardMagicBrain;
import dev.sterner.guardvillagers.common.magic.GuardRangedSpellWeaving;
import dev.sterner.guardvillagers.common.magic.IgnoredSpells;
import dev.sterner.guardvillagers.common.magic.RangedWeaponHandle;
import dev.sterner.guardvillagers.common.magic.RangedWeaponKind;
import dev.sterner.guardvillagers.common.special.GuardEffectiveConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.ISpellContainerMutable;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import io.redspace.ironsspellbooks.spells.CastingMobAimingData;
import io.redspace.ironsspellbooks.spells.ender.TeleportSpell;
import io.redspace.ironsspellbooks.spells.fire.BurningDashSpell;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class IronsGuardBrain implements GuardMagicBrain {

    private static final String NBT_COOLDOWNS = "IronsSpellCooldowns";
    private static final String NBT_RECASTS = "IronsSpellRecasts";
    private static final String NO_CAST = "-";
    private static final String PROGRESS_SEPARATOR = "/";
    private static final String LABEL_SEPARATOR = " ";
    private static final String LISTING_SEPARATOR = "  ";
    private static final String REACH_LABEL = "%.1f blocks";
    private static final String SUMMONS_LABEL = "%d summoned";
    private static final String POOL_TOKEN_SEPARATOR = "[_/]";
    private static final int CAST_GAP_MIN_TICKS = 30;
    private static final int CAST_GAP_JITTER_TICKS = 30;
    private static final int FOLLOW_UP_GAP_TICKS = 12;
    private static final int FAILED_PRECAST_RETRY_TICKS = 40;
    private static final int CONTINUOUS_PULSE_TICKS = 10;
    private static final int TELEPORT_BEHIND_DISTANCE = 10;
    private static final int BLOOD_STEP_DISTANCE = 3;
    private static final int TELEPORT_ATTEMPTS = 24;
    private static final int TELEPORT_ATTEMPTS_PER_RING = 8;
    private static final int TELEPORT_GROUND_SEARCH = 5;
    private static final float TELEPORT_ANGLE_STEP = 45.0F;
    private static final double TELEPORT_LIFT = 0.1D;
    private static final double TELEPORT_BOX_SHRINK = 0.05D;
    private static final float QUARTER_TURN_DEGREES = 90.0F;
    private static final float ANIMATION_SPEED = 1.0F;
    private static final double COOLDOWN_SCALE_BASE = 2.0D;
    private static final float SELF_HEAL_THRESHOLD = 0.5F;
    private static final float ALLY_HEAL_THRESHOLD = 0.6F;
    private static final float FULL_HEALTH = 1.0F;
    private static final int MIN_SPELL_LEVEL = 1;

    private static final Map<String, ResourceLocation> POOL_SCHOOLS = Map.ofEntries(
            Map.entry("fire", SchoolRegistry.FIRE_RESOURCE),
            Map.entry("phoenix", SchoolRegistry.FIRE_RESOURCE),
            Map.entry("frost", SchoolRegistry.ICE_RESOURCE),
            Map.entry("ice", SchoolRegistry.ICE_RESOURCE),
            Map.entry("deathchill", SchoolRegistry.ICE_RESOURCE),
            Map.entry("aqua", SchoolRegistry.ICE_RESOURCE),
            Map.entry("lightning", SchoolRegistry.LIGHTNING_RESOURCE),
            Map.entry("wind", SchoolRegistry.LIGHTNING_RESOURCE),
            Map.entry("arcane", SchoolRegistry.ENDER_RESOURCE),
            Map.entry("arcana", SchoolRegistry.ENDER_RESOURCE),
            Map.entry("ender", SchoolRegistry.ENDER_RESOURCE),
            Map.entry("holy", SchoolRegistry.HOLY_RESOURCE),
            Map.entry("healing", SchoolRegistry.HOLY_RESOURCE),
            Map.entry("priest", SchoolRegistry.HOLY_RESOURCE),
            Map.entry("paladin", SchoolRegistry.HOLY_RESOURCE),
            Map.entry("blood", SchoolRegistry.BLOOD_RESOURCE),
            Map.entry("soul", SchoolRegistry.ELDRITCH_RESOURCE),
            Map.entry("eldritch", SchoolRegistry.ELDRITCH_RESOURCE),
            Map.entry("nature", SchoolRegistry.NATURE_RESOURCE),
            Map.entry("terra", SchoolRegistry.NATURE_RESOURCE),
            Map.entry("druid", SchoolRegistry.NATURE_RESOURCE),
            Map.entry("evocation", SchoolRegistry.EVOCATION_RESOURCE)
    );

    public enum Source { SPELL_SLOT, MAIN_HAND, OFF_HAND, ARMOR, GRANTED }

    public record KnownSpell(AbstractSpell spell, int level, Source source) {
        public IronsSpellRole role() {
            return IronsSpellRoles.INSTANCE.roleOf(spell);
        }
    }

    public record PlannedCast(KnownSpell spell, @Nullable Entity aim) {}

    private final GuardEntity guard;
    private final GuardRecasts recasts;
    private final GuardSummonKeeper summons;
    private final MagicData magicData;
    private final IronsSpellReach reach;
    private final IronsTactics tactics;
    private final WornSpellBook spellBook;
    private final List<KnownSpell> knownSpells = new ArrayList<>();
    @Nullable
    private SpellData castingSpell;
    @Nullable
    private Entity castAim;
    @Nullable
    private String castStartAnimation;
    private boolean castIsFollowUp;
    private int castGapTicks;

    public IronsGuardBrain(GuardEntity guard) {
        this.guard = guard;
        this.reach = new IronsSpellReach(guard);
        this.recasts = new GuardRecasts(this::finishRecast);
        this.summons = new GuardSummonKeeper(guard, recasts);
        this.tactics = new IronsTactics(guard, recasts);
        this.spellBook = new WornSpellBook(guard);
        this.magicData = new GuardMagicData(recasts);
        this.magicData.setSyncedData(new SyncedSpellData(guard));
    }

    public MagicData magicData() {
        return magicData;
    }

    public void acceptSyncedData(SyncedSpellData data) {
        if (!guard.level().isClientSide()) {
            return;
        }
        boolean wasCasting = magicData.isCasting();
        magicData.setSyncedData(data);
        if (!wasCasting && data.isCasting()) {
            showInstantCast(SpellRegistry.getSpell(data.getCastingSpellId()), data.getCastingSpellLevel());
        }
    }

    private void showInstantCast(AbstractSpell spell, int level) {
        if (spell.getCastType() == CastType.INSTANT) {
            spell.onClientPreCast(guard.level(), level, guard, InteractionHand.MAIN_HAND, magicData);
            spell.onClientCast(guard.level(), level, guard, null);
        }
    }

    public boolean isIronsCasting() {
        return castingSpell != null || magicData.isCasting();
    }

    public boolean isChanneling() {
        if (castingSpell == null) {
            return false;
        }
        CastType type = castingSpell.getSpell().getCastType();
        return type == CastType.LONG || type == CastType.CONTINUOUS;
    }

    @Nullable
    public String castingSpellLabel() {
        return castingSpell != null ? castingSpell.getSpell().getSpellId() : null;
    }

    public List<KnownSpell> knownSpells() {
        return List.copyOf(knownSpells);
    }

    @Override
    public void refresh() {
        knownSpells.clear();
        collect(guard.getSpellSlotStack(), Source.SPELL_SLOT);
        collect(guard.getMainHandItem(), Source.MAIN_HAND);
        collect(guard.getOffhandItem(), Source.OFF_HAND);
        for (ItemStack armor : guard.getArmorSlots()) {
            collect(armor, Source.ARMOR);
        }
        for (GrantedSpell granted : guard.getGrantedSpells()) {
            if (granted.passiveOnly()) {
                continue;
            }
            AbstractSpell spell = SpellRegistry.getSpell(granted.spellId());
            add(spell, Math.max(MIN_SPELL_LEVEL, spell.getMinLevel()), Source.GRANTED);
        }
        spellBook.refresh();
    }

    private void collect(ItemStack stack, Source source) {
        if (!ISpellContainer.isSpellContainer(stack)) {
            return;
        }
        for (SpellSlot slot : ISpellContainer.get(stack).getActiveSpells()) {
            add(slot.getSpell(), slot.getLevel(), source);
        }
    }

    private void add(AbstractSpell spell, int level, Source source) {
        if (spell == SpellRegistry.none() || !spell.isEnabled() || IgnoredSpells.contains(spell.getSpellResource())) {
            return;
        }
        for (int i = 0; i < knownSpells.size(); i++) {
            KnownSpell existing = knownSpells.get(i);
            if (existing.spell() == spell) {
                if (level > existing.level()) {
                    knownSpells.set(i, new KnownSpell(spell, level, source));
                }
                return;
            }
        }
        knownSpells.add(new KnownSpell(spell, level, source));
    }

    @Override
    public void tick() {
        if (guard.level().isClientSide()) {
            return;
        }
        magicData.getPlayerCooldowns().tick(1);
        recasts.tick(1);
        summons.tick();
        if (summons.hasNothingLeftToFight()) {
            endForgottenSummons();
        }
        if (castGapTicks > 0) {
            castGapTicks--;
        }
        tactics.leaveShelterWhenHealed();
        if (castingSpell != null) {
            tickCast();
        }
    }

    private void endForgottenSummons() {
        for (GuardRecast recast : recasts.active()) {
            if (recast.summons() != null && knownSpells.stream().noneMatch(known -> recasts.activeFor(known.spell()) == recast)) {
                recasts.removeRecast(recast, RecastResult.USER_CANCEL);
            }
        }
    }

    private void finishRecast(GuardRecast recast, RecastResult result) {
        AbstractSpell spell = SpellRegistry.getSpell(recast.getSpellId());
        if (recast.summons() != null) {
            summons.dismissGroup(recast.summons());
        } else {
            GuardRecastEffects.finish(guard, spell, recast, result);
        }
        if (spell != SpellRegistry.none()) {
            startCooldown(spell);
        }
    }

    private void startCooldown(AbstractSpell spell) {
        magicData.getPlayerCooldowns().addCooldown(spell, effectiveCooldown(spell));
    }

    public Optional<PlannedCast> planCast() {
        if (knownSpells.isEmpty() || castingSpell != null) {
            return Optional.empty();
        }
        Optional<PlannedCast> reaction = planReaction();
        if (reaction.isPresent() || castGapTicks > 0) {
            return reaction;
        }
        if (guard.getHealth() < guard.getMaxHealth() * SELF_HEAL_THRESHOLD) {
            Optional<KnownSpell> heal = pickReady(IronsSpellRole.HEAL);
            if (heal.isPresent()) {
                return Optional.of(new PlannedCast(heal.get(), guard));
            }
        }
        LivingEntity hurtAlly = mostHurtAlly(IronsSpellRole.ALLY_HEAL.sharedReach());
        if (hurtAlly != null) {
            Optional<KnownSpell> allyHeal = pickReady(IronsSpellRole.ALLY_HEAL);
            if (allyHeal.isPresent()) {
                return Optional.of(new PlannedCast(allyHeal.get(), hurtAlly));
            }
        }
        LivingEntity target = guard.getTarget();
        boolean inCombat = target != null && target.isAlive() && guard.canAttack(target);
        boolean alliesNearby = mostHurtAlly(IronsSpellRole.ALLY_SUPPORT.sharedReach()) != null
                || (inCombat && hasAllyWithin(IronsSpellRole.ALLY_SUPPORT.sharedReach()));
        if (alliesNearby) {
            Optional<KnownSpell> support = pickReady(IronsSpellRole.ALLY_SUPPORT);
            if (support.isPresent()) {
                return Optional.of(new PlannedCast(support.get(), guard));
            }
        }
        if (!inCombat) {
            return planDismissal();
        }
        Optional<PlannedCast> sacrifice = pickReady(IronsSpellRole.SACRIFICE).flatMap(known ->
                tactics.findSacrifice(known.spell(), levelOf(known)).map(summon -> new PlannedCast(known, summon)));
        if (sacrifice.isPresent()) {
            return sacrifice;
        }
        double distance = guard.distanceTo(target);
        boolean canSee = guard.hasLineOfSight(target);
        List<KnownSpell> options = new ArrayList<>();
        List<KnownSpell> followUps = new ArrayList<>();
        for (KnownSpell known : knownSpells) {
            if (!isReadyForCombat(known)) {
                continue;
            }
            boolean inReach = isWithinReach(known, distance) && (canSee || !known.role().needsLineOfSight());
            GuardRecast recast = recasts.activeFor(known.spell());
            if (recast == null) {
                if (inReach) {
                    options.add(known);
                }
            } else if ((inReach || GuardRecastEffects.followsUpAnywhere(known.spell()))
                    && GuardRecastEffects.isReadyToFollowUp(guard, known.spell(), recast, target)) {
                followUps.add(known);
            }
        }
        if (!followUps.isEmpty()) {
            return pickRandom(followUps).map(chosen -> new PlannedCast(chosen, target));
        }
        List<KnownSpell> advised = options.stream()
                .filter(known -> !known.spell().shouldAIStopCasting(known.level(), guard, target))
                .toList();
        if (advised.isEmpty()) {
            advised = options.stream()
                    .filter(known -> known.spell().getCastType() != CastType.CONTINUOUS)
                    .toList();
        }
        return pickRandom(advised).map(chosen -> new PlannedCast(chosen,
                chosen.role() == IronsSpellRole.SELF_BUFF ? guard : target));
    }

    private Optional<PlannedCast> planReaction() {
        if (tactics.needsLastResort() && pickReady(IronsSpellRole.HEAL).isEmpty()) {
            Optional<KnownSpell> shelter = pickReady(IronsSpellRole.LAST_RESORT);
            if (shelter.isPresent()) {
                return shelter.map(known -> new PlannedCast(known, guard));
            }
        }
        return pickReady(IronsSpellRole.COUNTER)
                .flatMap(known -> tactics.findCounterTarget().map(enemy -> new PlannedCast(known, enemy)));
    }

    public boolean hasShotsLeft() {
        return recasts.active().stream().anyMatch(recast -> recast.summons() == null);
    }

    private Optional<PlannedCast> planDismissal() {
        if (!summons.hasNothingLeftToFight()) {
            return Optional.empty();
        }
        return pickRandom(knownSpells.stream().filter(known -> summons.holds(known.spell())).toList())
                .map(chosen -> new PlannedCast(chosen, guard));
    }

    private boolean isReadyForCombat(KnownSpell known) {
        IronsSpellRole role = known.role();
        return role.isCombat() && !isOnCooldown(known.spell()) && !summons.holds(known.spell())
                && !(role.isRepositioning() && (guard.isPassenger() || shouldUseProjectileCasting()));
    }

    private boolean isWithinReach(KnownSpell known, double distance) {
        return distance >= known.role().minDistance() && distance <= reachOf(known);
    }

    private double reachOf(KnownSpell known) {
        return reach.of(known.spell(), known.level(), known.role());
    }

    private Optional<KnownSpell> pickReady(IronsSpellRole role) {
        return pickRandom(knownSpells.stream()
                .filter(known -> known.role() == role && !isOnCooldown(known.spell()))
                .toList());
    }

    private Optional<KnownSpell> pickRandom(List<KnownSpell> spells) {
        return spells.isEmpty() ? Optional.empty() : Optional.of(spells.get(guard.getRandom().nextInt(spells.size())));
    }

    private float healThreshold(LivingEntity ally) {
        return guard.isHired() && guard.isOwnedBy(ally)
                ? GuardEffectiveConfig.hiredOwnerHealThreshold(guard)
                : ALLY_HEAL_THRESHOLD;
    }

    @Nullable
    private LivingEntity mostHurtAlly(double range) {
        LivingEntity best = null;
        float lowest = FULL_HEALTH;
        for (LivingEntity candidate : guard.level().getEntitiesOfClass(LivingEntity.class,
                guard.getBoundingBox().inflate(range), entity -> GuardAllies.isAlly(guard, entity))) {
            float ratio = candidate.getHealth() / candidate.getMaxHealth();
            if (ratio < lowest && ratio < healThreshold(candidate) && guard.hasLineOfSight(candidate)) {
                lowest = ratio;
                best = candidate;
            }
        }
        return best;
    }

    private boolean hasAllyWithin(double range) {
        return !guard.level().getEntitiesOfClass(LivingEntity.class,
                guard.getBoundingBox().inflate(range), entity -> GuardAllies.isAlly(guard, entity)).isEmpty();
    }

    public boolean beginCast(PlannedCast plan) {
        return castNow(plan.spell().spell(), levelOf(plan.spell()), plan.aim());
    }

    private int levelOf(KnownSpell known) {
        return known.spell().getLevelFor(known.level(), guard) + spellBook.levelBonusFor(known.spell());
    }

    public boolean castNow(AbstractSpell spell, int level, @Nullable Entity aim) {
        if (guard.level().isClientSide() || spell == SpellRegistry.none() || castingSpell != null) {
            return false;
        }
        Level world = guard.level();
        castAim = aim;
        castingSpell = new SpellData(spell, level);
        castIsFollowUp = recasts.hasRecastForSpell(spell);
        faceAim();
        if (!spell.checkPreCastConditions(world, level, guard, magicData)) {
            castingSpell = null;
            castAim = null;
            magicData.resetAdditionalCastData();
            magicData.getPlayerCooldowns().addCooldown(spell, FAILED_PRECAST_RETRY_TICKS);
            return false;
        }
        prepareCastData(spell);
        magicData.initiateCast(spell, level, spell.getEffectiveCastTime(level, guard), CastSource.MOB,
                EquipmentSlot.MAINHAND.getName());
        spell.onServerPreCast(world, level, guard, magicData);
        startVisuals(spell);
        return true;
    }

    private void prepareCastData(AbstractSpell spell) {
        ResourceLocation id = spell.getSpellResource();
        if (id.equals(IronsIds.TELEPORT) || id.equals(IronsIds.FROST_STEP)) {
            teleportBehindTarget(TELEPORT_BEHIND_DISTANCE);
        } else if (id.equals(IronsIds.BLOOD_STEP)) {
            teleportBehindTarget(BLOOD_STEP_DISTANCE);
        } else if (id.equals(IronsIds.RAY_OF_SIPHONING)) {
            magicData.setAdditionalCastData(new CastingMobAimingData());
        }
    }

    public boolean teleportBehindTarget(int distance) {
        LivingEntity target = guard.getTarget();
        Vec3 destination = guard.position();
        boolean found = false;
        if (target != null) {
            Level world = guard.level();
            for (int attempt = 0; attempt < TELEPORT_ATTEMPTS && !found; attempt++) {
                float yaw = target.getYRot() + attempt * TELEPORT_ANGLE_STEP;
                double reach = distance / (double) (attempt / TELEPORT_ATTEMPTS_PER_RING + 1);
                Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0.0F, yaw).scale(reach));
                Vec3 ground = Utils.moveToRelativeGroundLevel(world, behind, TELEPORT_GROUND_SEARCH)
                        .add(0.0D, TELEPORT_LIFT, 0.0D);
                AABB box = guard.getBoundingBox().move(ground.subtract(guard.position())).deflate(TELEPORT_BOX_SHRINK);
                if (!world.collidesWithSuffocatingBlock(guard, box)) {
                    destination = ground;
                    found = true;
                }
            }
        }
        magicData.setAdditionalCastData(new TeleportSpell.TeleportData(destination));
        return found;
    }

    public void setBurningDashData() {
        magicData.setAdditionalCastData(new BurningDashSpell.BurningDashDirectionOverrideCastData());
    }

    private void tickCast() {
        SpellData casting = castingSpell;
        AbstractSpell spell = casting.getSpell();
        int level = casting.getLevel();
        Level world = guard.level();
        magicData.handleCastDuration();
        faceAim();
        if (spell.getCastType() == CastType.CONTINUOUS && shouldStopChanneling(spell, level)) {
            cancelCast();
            return;
        }
        if (magicData.isCasting()) {
            spell.onServerCastTick(world, level, guard, magicData);
        }
        if (castingSpell != casting) {
            return;
        }
        if (magicData.getCastDurationRemaining() <= 0) {
            boolean released = spell.getCastType() == CastType.CONTINUOUS || release(spell, level);
            if (castingSpell == casting) {
                finishCast(!released);
            }
        } else if (spell.getCastType() == CastType.CONTINUOUS
                && (magicData.getCastDurationRemaining() + 1) % CONTINUOUS_PULSE_TICKS == 0) {
            spell.onCast(world, level, guard, CastSource.MOB, magicData);
        }
    }

    private boolean release(AbstractSpell spell, int level) {
        if (castIsFollowUp && !recasts.hasRecastForSpell(spell)) {
            return false;
        }
        spell.onCast(guard.level(), level, guard, CastSource.MOB, magicData);
        if (castIsFollowUp) {
            recasts.decrementRecastCount(spell);
        }
        return true;
    }

    private boolean shouldStopChanneling(AbstractSpell spell, int level) {
        if (castAim == guard) {
            return false;
        }
        LivingEntity aim = castAim instanceof LivingEntity living ? living : guard.getTarget();
        if (aim == null || !aim.isAlive()) {
            return true;
        }
        return spell.shouldAIStopCasting(level, guard, aim);
    }

    private void faceAim() {
        Entity aim = castAim != null && castAim.isAlive() ? castAim : guard.getTarget();
        if (aim == null || aim == guard) {
            return;
        }
        Vec3 point = aimPoint(aim);
        double dx = point.x - guard.getX();
        double dz = point.z - guard.getZ();
        double dy = point.y - guard.getEyeY();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - QUARTER_TURN_DEGREES;
        float pitch = (float) -(Mth.atan2(dy, horizontal) * Mth.RAD_TO_DEG);
        guard.setYRot(yaw);
        guard.setXRot(pitch);
        guard.setYHeadRot(yaw);
        guard.setYBodyRot(yaw);
    }

    private Vec3 aimPoint(Entity aim) {
        Vec3 wallAnchor = castingSpell == null ? null : GuardRecastEffects.wallAnchorAim(guard, castingSpell.getSpell(), aim,
                recasts.activeFor(castingSpell.getSpell()));
        return wallAnchor != null ? wallAnchor : IronsTactics.aimPoint(aim);
    }

    private int effectiveCooldown(AbstractSpell spell) {
        double reduction = BuiltInRegistries.ATTRIBUTE.getHolder(IronsIds.COOLDOWN_REDUCTION)
                .filter(holder -> guard.getAttributes().hasAttribute(holder))
                .map(holder -> guard.getAttributeValue(holder))
                .orElse(1.0D);
        return (int) (spell.getSpellCooldown() * (COOLDOWN_SCALE_BASE - Utils.softCapFormula(reduction)));
    }

    public boolean isOnCooldown(AbstractSpell spell) {
        return magicData.getPlayerCooldowns().isOnCooldown(spell);
    }

    private void startVisuals(AbstractSpell spell) {
        guard.releaseUsingItem();
        guard.nextAnimationTaskGeneration();
        guard.clearTransientClips();
        guard.setSyncedCastSpellId(spell.getSpellResource());
        guard.setCastingSpell(true);
        castStartAnimation = spell.getCastStartAnimation().getForPlayer().map(ResourceLocation::toString).orElse(null);
        if (castStartAnimation != null) {
            guard.setCastAnimationId(castStartAnimation);
            guard.setCastAnimationSpeed(ANIMATION_SPEED);
        }
        guard.bumpAnimationSequence();
    }

    private void finishVisuals(@Nullable AbstractSpell spell, boolean cancelled) {
        AnimationHolder finish = spell != null ? spell.getCastFinishAnimation() : AnimationHolder.none();
        Optional<ResourceLocation> finishId = finish.getForPlayer();
        if (cancelled || (!finish.isPass && finishId.isEmpty())) {
            guard.nextAnimationTaskGeneration();
            guard.clearTransientClips();
            guard.bumpAnimationSequence();
            return;
        }
        if (finish.isPass || finishId.isEmpty()) {
            if (castStartAnimation != null) {
                GuardAnimationTasks.scheduleReleaseClear(guard,
                        GuardAnimationTasks.releaseDurationTicks(castStartAnimation, ANIMATION_SPEED));
            }
            return;
        }
        String releaseId = finishId.get().toString();
        guard.setCastAnimationId(null);
        guard.setReleaseAnimationId(releaseId);
        guard.bumpAnimationSequence();
        GuardAnimationTasks.scheduleReleaseClear(guard, GuardAnimationTasks.releaseDurationTicks(releaseId, ANIMATION_SPEED));
    }

    private void finishCast(boolean cancelled) {
        SpellData casting = castingSpell;
        castingSpell = null;
        castAim = null;
        if (casting != null) {
            casting.getSpell().onServerCastComplete(guard.level(), casting.getLevel(), guard, magicData, cancelled);
        } else {
            magicData.resetCastingState();
        }
        castGapTicks = CAST_GAP_MIN_TICKS + guard.getRandom().nextInt(CAST_GAP_JITTER_TICKS);
        if (casting != null && recasts.hasRecastForSpell(casting.getSpell())) {
            if (!summons.holds(casting.getSpell())) {
                castGapTicks = FOLLOW_UP_GAP_TICKS;
            }
        } else if (casting != null) {
            startCooldown(casting.getSpell());
        }
        finishVisuals(casting != null ? casting.getSpell() : null, cancelled);
        castStartAnimation = null;
        guard.setCastingSpell(false);
    }

    public void cancelCast() {
        if (castingSpell != null) {
            finishCast(true);
        }
    }

    public void completeCast() {
        if (castingSpell != null) {
            finishCast(false);
        }
    }

    @Override
    public boolean hasSpellSources() {
        return !knownSpells.isEmpty();
    }

    private boolean hasRole(IronsSpellRole role) {
        for (KnownSpell known : knownSpells) {
            if (known.role() == role) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean shouldUseProjectileCasting() {
        return hasRole(IronsSpellRole.ATTACK) && GuardWeaponArchetype.usesMagicCasting(guard.getMainHandItem());
    }

    @Override
    public boolean hasCastablePhysicalMeleeSpell() {
        return false;
    }

    @Override
    public boolean isMagicCastingWeapon() {
        ItemStack main = guard.getMainHandItem();
        if (GuardWeaponArchetype.resolve(main) == GuardWeaponArchetype.Role.MAGE) {
            return true;
        }
        return ISpellContainer.isSpellContainer(main) && !ISpellContainer.get(main).getActiveSpells().isEmpty();
    }

    @Override
    public boolean hasSupportSpells() {
        return hasRole(IronsSpellRole.ALLY_HEAL) || hasRole(IronsSpellRole.ALLY_SUPPORT);
    }

    @Override
    public boolean hasHealingSpells() {
        return hasRole(IronsSpellRole.HEAL) || hasRole(IronsSpellRole.ALLY_HEAL);
    }

    @Override
    public boolean hasSupportBuffSpells() {
        return hasRole(IronsSpellRole.ALLY_SUPPORT);
    }

    @Override
    public boolean hasAllyBuffSong() {
        return false;
    }

    @Override
    public float combatSongCastRange(LivingEntity target) {
        return 0.0F;
    }

    @Override
    public boolean hasArcherySpells() {
        return false;
    }

    @Override
    public boolean hasProjectileSpells() {
        return hasRole(IronsSpellRole.ATTACK);
    }

    @Override
    public boolean hasAnyCastableCombatMagic(@Nullable LivingEntity target) {
        double distance = target != null ? guard.distanceTo(target) : 0.0D;
        for (KnownSpell known : knownSpells) {
            if (isReadyForCombat(known) && (target == null || isWithinReach(known, distance))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean shouldCloseInToCast(LivingEntity target) {
        if (guard.isPatrolling()) {
            return false;
        }
        double distance = guard.distanceTo(target);
        return knownSpells.stream().anyMatch(known -> known.role() == IronsSpellRole.ATTACK
                && isReadyForCombat(known) && distance > reachOf(known));
    }

    @Override
    public boolean isSpellbladeActive() {
        return false;
    }

    @Override
    public boolean isEngineCasting() {
        return castingSpell != null;
    }

    @Override
    public String castProgressLabel() {
        if (castingSpell == null) {
            return NO_CAST;
        }
        int duration = magicData.getCastDuration();
        int elapsed = duration - magicData.getCastDurationRemaining();
        return castingSpell.getSpell().getSpellId() + LABEL_SEPARATOR + elapsed + PROGRESS_SEPARATOR + duration;
    }

    @Override
    public void interruptCast() {
        cancelCast();
    }

    @Override
    public void endCastProcess() {
        cancelCast();
    }

    @Override
    public void onMeleeHit(LivingEntity target) {
    }

    @Override
    public Vec3 adjustTravel(Vec3 movementInput) {
        return movementInput;
    }

    @Override
    public void onArrowShot(AbstractArrow projectile) {
    }

    @Override
    public boolean ownsSummon(LivingEntity entity) {
        return entity instanceof IMagicSummon summon && summon.getSummoner() == guard;
    }

    @Override
    public boolean treatsAsAlly(Entity other) {
        return GuardAllies.isSummonOfAlly(guard, other)
                || other instanceof LivingEntity living && GuardAllies.isAlly(guard, living);
    }

    @Override
    public void dismissSummons() {
        summons.dismissAll();
    }

    @Override
    public ItemStack rollSpellSlotLoot(ServerLevel level) {
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(GuardEntityLootTables.GUARD_SPELL_SLOT);
        LootParams.Builder builder = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, guard);
        List<ItemStack> stacks = loot.getRandomItems(builder.create(GuardEntityLootTables.SLOT));
        if (!stacks.isEmpty()) {
            return stacks.getFirst();
        }
        if (guard.getRandom().nextFloat() >= GuardEffectiveConfig.spellSlotScrollChance(guard)) {
            return ItemStack.EMPTY;
        }
        int maxRarity = maxLoadoutRarity();
        return scrollFrom(spellsSuitingWeapon(maxRarity, Set.of()), SpellRarity.COMMON.getValue(), maxRarity);
    }

    @Override
    public void fillSpellBook(ServerLevel level, ItemStack book, int spells, List<ResourceLocation> pools) {
        if (!ISpellContainer.isSpellContainer(book)) {
            return;
        }
        Set<ResourceLocation> schools = schoolsFor(pools);
        if (schools.isEmpty() && !pools.isEmpty()) {
            return;
        }
        int maxRarity = maxLoadoutRarity();
        List<AbstractSpell> candidates = spellsSuitingWeapon(maxRarity, schools);
        Util.shuffle(candidates, guard.getRandom());
        ISpellContainerMutable pages = ISpellContainer.get(book).mutableCopy();
        int room = Math.min(spells, pages.getMaxSpellCount() - pages.getActiveSpellCount());
        for (int i = 0; i < Math.min(room, candidates.size()); i++) {
            AbstractSpell spell = candidates.get(i);
            pages.addSpell(spell, rollLevel(spell, SpellRarity.COMMON.getValue(), maxRarity), false);
        }
        ISpellContainer.set(book, pages.toImmutable());
    }

    private int maxLoadoutRarity() {
        int maxTier = GuardEffectiveConfig.spellSlotScrollMaxTier(guard);
        return maxTier > 0 ? tierToRarity(maxTier) : SpellRarity.LEGENDARY.getValue();
    }

    private List<AbstractSpell> spellsSuitingWeapon(int maxRarity, Set<ResourceLocation> schools) {
        refresh();
        Set<IronsSpellRole> wanted = rolesForWeapon(guard.getMainHandItem());
        List<AbstractSpell> candidates = new ArrayList<>();
        for (AbstractSpell spell : SpellRegistry.getEnabledSpells()) {
            if (spell.allowLooting() && minRarity(spell) <= maxRarity
                    && (schools.isEmpty() || schools.contains(spell.getSchoolType().getId()))
                    && wanted.contains(IronsSpellRoles.INSTANCE.roleOf(spell)) && isUsefulToGuard(spell)) {
                candidates.add(spell);
            }
        }
        return candidates;
    }

    @Override
    public ItemStack rollSpellPool(ServerLevel level, List<ResourceLocation> pools, int minTier, int maxTier) {
        refresh();
        Set<ResourceLocation> schools = schoolsFor(pools);
        if (schools.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int minRarity = tierToRarity(minTier);
        int maxRarity = tierToRarity(maxTier);
        List<AbstractSpell> candidates = new ArrayList<>();
        for (AbstractSpell spell : SpellRegistry.getEnabledSpells()) {
            if (schools.contains(spell.getSchoolType().getId())
                    && minRarity(spell) <= maxRarity && spell.getMaxRarity() >= minRarity
                    && IronsSpellRoles.INSTANCE.roleOf(spell) != IronsSpellRole.IGNORE && isUsefulToGuard(spell)) {
                candidates.add(spell);
            }
        }
        return scrollFrom(candidates, minRarity, maxRarity);
    }

    private static Set<ResourceLocation> schoolsFor(List<ResourceLocation> pools) {
        Set<ResourceLocation> schools = new LinkedHashSet<>();
        for (ResourceLocation pool : pools) {
            ResourceLocation school = schoolForPool(pool);
            if (school != null) {
                schools.add(school);
            }
        }
        return schools;
    }

    @Nullable
    private static ResourceLocation schoolForPool(ResourceLocation pool) {
        if (SchoolRegistry.REGISTRY.containsKey(pool)) {
            return pool;
        }
        for (String token : pool.getPath().split(POOL_TOKEN_SEPARATOR)) {
            ResourceLocation school = POOL_SCHOOLS.get(token);
            if (school != null) {
                return school;
            }
        }
        return null;
    }

    private static int minRarity(AbstractSpell spell) {
        return spell.getRarity(spell.getMinLevel()).getValue();
    }

    private static int tierToRarity(int tier) {
        return Mth.clamp(tier - 1, SpellRarity.COMMON.getValue(), SpellRarity.LEGENDARY.getValue());
    }

    private static Set<IronsSpellRole> rolesForWeapon(ItemStack main) {
        if (GuardItemTags.isHealingWeapon(main)) {
            return EnumSet.of(IronsSpellRole.HEAL, IronsSpellRole.ALLY_HEAL, IronsSpellRole.ALLY_SUPPORT);
        }
        return switch (GuardWeaponArchetype.resolve(main)) {
            case MAGE -> EnumSet.of(IronsSpellRole.ATTACK, IronsSpellRole.SUMMON, IronsSpellRole.SACRIFICE,
                    IronsSpellRole.COUNTER, IronsSpellRole.LAST_RESORT, IronsSpellRole.HEAL, IronsSpellRole.ALLY_HEAL,
                    IronsSpellRole.ALLY_SUPPORT);
            case MELEE -> EnumSet.of(IronsSpellRole.CLOSE_ATTACK, IronsSpellRole.DASH_ATTACK, IronsSpellRole.SELF_BUFF,
                    IronsSpellRole.MOVEMENT, IronsSpellRole.LAST_RESORT, IronsSpellRole.HEAL);
            case RANGED -> EnumSet.of(IronsSpellRole.ATTACK, IronsSpellRole.SELF_BUFF);
            case SPELLBLADE, UNSPECIFIED -> EnumSet.of(IronsSpellRole.ATTACK, IronsSpellRole.CLOSE_ATTACK,
                    IronsSpellRole.DASH_ATTACK, IronsSpellRole.SELF_BUFF, IronsSpellRole.MOVEMENT, IronsSpellRole.SUMMON,
                    IronsSpellRole.SACRIFICE, IronsSpellRole.COUNTER, IronsSpellRole.LAST_RESORT, IronsSpellRole.HEAL);
        };
    }

    private boolean isUsefulToGuard(AbstractSpell spell) {
        if (IgnoredSpells.contains(spell.getSpellResource())
                || IronsSpellRoles.INSTANCE.roleOf(spell) == IronsSpellRole.SACRIFICE && !hasRole(IronsSpellRole.SUMMON)) {
            return false;
        }
        for (KnownSpell known : knownSpells) {
            if (known.spell() == spell) {
                return false;
            }
        }
        return true;
    }

    private int rollLevel(AbstractSpell spell, int minRarity, int maxRarity) {
        int low = Math.max(minRarity, minRarity(spell));
        int high = Math.max(low, Math.min(maxRarity, spell.getMaxRarity()));
        SpellRarity rarity = SpellRarity.values()[low + guard.getRandom().nextInt(high - low + 1)];
        return Math.max(MIN_SPELL_LEVEL, spell.getMinLevelForRarity(rarity));
    }

    private ItemStack scrollFrom(List<AbstractSpell> candidates, int minRarity, int maxRarity) {
        if (candidates.isEmpty()) {
            return ItemStack.EMPTY;
        }
        AbstractSpell spell = candidates.get(guard.getRandom().nextInt(candidates.size()));
        int level = rollLevel(spell, minRarity, maxRarity);
        return BuiltInRegistries.ITEM.getOptional(IronsIds.SCROLL).map(item -> {
            ItemStack stack = new ItemStack(item);
            ISpellContainer.createScrollContainer(spell, level, stack);
            return stack;
        }).orElse(ItemStack.EMPTY);
    }

    @Override
    public GuardRangedSpellWeaving rangedWeaving(RangedWeaponKind kind, RangedWeaponHandle handle) {
        return GuardRangedSpellWeaving.NONE;
    }

    @Override
    public Map<ResourceLocation, Integer> cooldowns() {
        Map<ResourceLocation, Integer> copy = new LinkedHashMap<>();
        magicData.getPlayerCooldowns().getSpellCooldowns().forEach((spellId, cooldown) -> {
            ResourceLocation id = ResourceLocation.tryParse(spellId);
            if (id != null && cooldown.getCooldownRemaining() > 0) {
                copy.put(id, cooldown.getCooldownRemaining());
            }
        });
        return copy;
    }

    @Override
    public void clearCooldowns() {
        magicData.getPlayerCooldowns().clearCooldowns();
    }

    @Override
    public void clearCooldown(ResourceLocation spellId) {
        magicData.getPlayerCooldowns().removeCooldown(spellId.toString());
    }

    @Override
    public void setCooldown(ResourceLocation spellId, int ticks) {
        if (ticks <= 0) {
            clearCooldown(spellId);
            return;
        }
        magicData.getPlayerCooldowns().addCooldown(spellId.toString(), ticks);
    }

    @Override
    public List<SpellListing> listSpells() {
        List<SpellListing> listings = new ArrayList<>();
        for (KnownSpell known : knownSpells) {
            String category = known.role().serializedName() + LISTING_SEPARATOR + known.spell().getSchoolType().getId().getPath()
                    + LISTING_SEPARATOR + REACH_LABEL.formatted(reachOf(known));
            if (summons.holds(known.spell())) {
                category += LISTING_SEPARATOR + SUMMONS_LABEL.formatted(summons.countOf(known.spell()));
            }
            listings.add(new SpellListing(known.spell().getSpellResource(), category, known.source().name(),
                    known.source() == Source.GRANTED));
        }
        return listings;
    }

    @Override
    public void readNbt(CompoundTag nbt) {
        magicData.getPlayerCooldowns().clearCooldowns();
        if (nbt.contains(NBT_COOLDOWNS, Tag.TAG_LIST)) {
            magicData.getPlayerCooldowns().loadNBTData(nbt.getList(NBT_COOLDOWNS, Tag.TAG_COMPOUND));
        }
        recasts.loadNBTData(nbt.getList(NBT_RECASTS, Tag.TAG_COMPOUND), guard.registryAccess());
        summons.read(nbt);
    }

    @Override
    public void writeNbt(CompoundTag nbt) {
        ListTag cooldowns = magicData.getPlayerCooldowns().saveNBTData();
        if (!cooldowns.isEmpty()) {
            nbt.put(NBT_COOLDOWNS, cooldowns);
        }
        ListTag activeRecasts = recasts.saveNBTData(guard.registryAccess());
        if (!activeRecasts.isEmpty()) {
            nbt.put(NBT_RECASTS, activeRecasts);
        }
        summons.write(nbt);
    }
}
