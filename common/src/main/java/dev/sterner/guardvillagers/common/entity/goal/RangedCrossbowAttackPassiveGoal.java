package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.ai.CombatMovementHelper;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import dev.sterner.guardvillagers.common.magic.GuardRangedSpellWeaving;
import dev.sterner.guardvillagers.common.magic.GuardSpellGoalInfo;
import dev.sterner.guardvillagers.common.magic.RangedWeaponHandle;
import dev.sterner.guardvillagers.common.magic.RangedWeaponKind;
import dev.sterner.guardvillagers.mixin.accessor.CrossbowItemAccessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

public class RangedCrossbowAttackPassiveGoal<T extends PathfinderMob & RangedAttackMob & CrossbowAttackMob>
        extends Goal implements GuardSpellGoalInfo {

    private static final int FULL_CHARGE_TICKS = 25;
    private static final int MAX_CHARGING_TICKS = 60;
    private static final int SPELL_CHARGE_TICKS = 5;
    private static final int BASE_ATTACK_DELAY = 10;
    private static final int ATTACK_DELAY_JITTER = 5;

    private final T mob;
    private final GuardEntity guard;
    private final double speedModifier;
    private final float attackRadius;
    @Nullable
    private GuardRangedSpellWeaving weaving;
    private int chargingTime = 0;
    private int seeTime;
    private int updatePathDelay;
    private int attackDelay;

    private double wantedX;
    private double wantedY;
    private double wantedZ;

    private CrossbowState crossbowState = CrossbowState.UNCHARGED;
    private int spellAttackCooldown = 0;

    private enum CrossbowState {
        UNCHARGED,
        CHARGING,
        CHARGED,
        READY_TO_ATTACK,
        FIND_NEW_POSITION
    }

    public RangedCrossbowAttackPassiveGoal(T mob, double speedModifier, float attackRadius) {
        this.mob = mob;
        this.guard = (GuardEntity) mob;
        this.speedModifier = speedModifier;
        this.attackRadius = attackRadius;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private GuardRangedSpellWeaving weaving() {
        if (weaving == null) {
            weaving = guard.magic().rangedWeaving(RangedWeaponKind.CROSSBOW, new RangedWeaponHandle() {
                @Override
                public void draw() {
                    mob.startUsingItem(getCrossbowHand());
                }

                @Override
                public void release() {
                    mob.releaseUsingItem();
                    mob.setChargingCrossbow(false);
                }

                @Override
                public void clearCharge() {
                    clearCrossbowCharge();
                }
            });
        }
        return weaving;
    }

    @Override
    public boolean canUse() {
        if (guard.isCastingMeleeSpell()) {
            return false;
        }
        return isValidTarget() && isHoldingCrossbow();
    }

    @Override
    public boolean canContinueToUse() {
        if (guard.isCastingMeleeSpell()) {
            return false;
        }
        return isValidTarget() && isHoldingCrossbow() && (canUse() || !mob.getNavigation().isDone());
    }

    @Override
    public void start() {
        guard.setAggressive(true);
        seeTime = 0;
        updatePathDelay = 0;
        attackDelay = 0;
        crossbowState = CrossbowState.UNCHARGED;
        chargingTime = 0;
    }

    @Override
    public void stop() {
        guard.releaseUsingItem();
        weaving().cancel(spellAttackCooldown <= 0);
        guard.setAggressive(false);
        seeTime = 0;
        updatePathDelay = 0;

        if (mob.isUsingItem()) {
            mob.releaseUsingItem();
            mob.setChargingCrossbow(false);
        }
        mob.setPose(Pose.STANDING);

        crossbowState = CrossbowState.UNCHARGED;
        chargingTime = 0;
        spellAttackCooldown = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive()) return;

        if (spellAttackCooldown > 0) {
            spellAttackCooldown--;
        }

        GuardRangedSpellWeaving spells = weaving();
        boolean canSee = mob.getSensing().hasLineOfSight(target);
        boolean inAimPhase = mob.isUsingItem() || spells.isCasting();
        boolean canRun = crossbowState == CrossbowState.UNCHARGED && !spells.isCasting();

        updateCombatMovement(target, canSee, inAimPhase, canRun);

        if (spells.isCasting()) {
            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            maintainCrossbowChargeDuringSpell();
            if (spells.tickCast(target)) {
                onSpellCastComplete();
            }
            return;
        }

        if (canSee && spellAttackCooldown <= 0 && !guard.isCastingSpell() && spells.tryStart(target)) {
            if (!spells.isCasting()) {
                onSpellCastComplete();
            }
            return;
        }

        if (friendlyInLineOfSight() && GuardVillagersConfig.friendlyFire) {
            crossbowState = CrossbowState.FIND_NEW_POSITION;
        }

        handleCrossbowState(target, canSee);
    }

    @Nullable
    @Override
    public String getActiveSpellLabel() {
        return weaving == null ? null : weaving.getActiveSpellLabel();
    }

    private void onSpellCastComplete() {
        spellAttackCooldown = weaving().postCastDelay();
        crossbowState = CrossbowState.UNCHARGED;
        attackDelay = nextAttackDelay();
    }

    private int nextAttackDelay() {
        return BASE_ATTACK_DELAY + mob.getRandom().nextInt(ATTACK_DELAY_JITTER);
    }

    private void updateCombatMovement(LivingEntity target, boolean canSee, boolean inAimPhase, boolean canRun) {
        var mv = CombatMovementHelper.applyRangedCombatMovement(
                guard,
                target,
                canSee,
                this.seeTime,
                this.updatePathDelay,
                this.attackDelay,
                inAimPhase,
                canRun,
                this.speedModifier,
                this.attackRadius
        );

        this.seeTime = mv.seeTime();
        this.updatePathDelay = mv.updatePathDelay();
    }

    private boolean isValidTarget() {
        LivingEntity target = guard.getTarget();
        return target != null && target.isAlive();
    }

    private void handleCrossbowState(LivingEntity target, boolean canSee) {
        switch (crossbowState) {
            case FIND_NEW_POSITION -> handleFindNewPosition();
            case UNCHARGED -> handleUncharged();
            case CHARGING -> handleCharging();
            case CHARGED -> handleCharged();
            case READY_TO_ATTACK -> handleReadyToAttack(target, canSee);
        }
    }

    private void handleFindNewPosition() {
        mob.releaseUsingItem();
        mob.setChargingCrossbow(false);

        if (findNewPosition()) {
            mob.getNavigation().moveTo(wantedX, wantedY, wantedZ, mob.isShiftKeyDown() ? 0.5D : 1.2D);
        }

        crossbowState = CrossbowState.UNCHARGED;
    }

    private void handleUncharged() {
        if (seeTime > 0) {
            mob.startUsingItem(getCrossbowHand());
            mob.setChargingCrossbow(true);
            crossbowState = CrossbowState.CHARGING;
        }
    }

    private void handleCharging() {
        chargingTime++;
        int useTime = mob.getTicksUsingItem();
        ItemStack itemStack = mob.getUseItem();

        if (useTime >= FULL_CHARGE_TICKS || CrossbowItem.isCharged(itemStack) || chargingTime > MAX_CHARGING_TICKS) {
            mob.releaseUsingItem();
            mob.setChargingCrossbow(false);
            attackDelay = nextAttackDelay();
            crossbowState = CrossbowState.CHARGED;
            chargingTime = 0;
        }
    }

    private void handleCharged() {
        if (--attackDelay <= 0) {
            crossbowState = CrossbowState.READY_TO_ATTACK;
        }
    }

    private void handleReadyToAttack(LivingEntity target, boolean canSee) {
        if (!canSee) return;
        performCrossbowShot(target);
    }

    private void maintainCrossbowChargeDuringSpell() {
        InteractionHand hand = getCrossbowHand();
        if (!mob.isUsingItem()) {
            mob.startUsingItem(hand);
            mob.setChargingCrossbow(true);
        }

        ItemStack crossbow = mob.getItemInHand(hand);
        if (mob.getTicksUsingItem() >= SPELL_CHARGE_TICKS && !CrossbowItem.isCharged(crossbow)) {
            loadAmmo(crossbow);
        }
    }

    private void loadAmmo(ItemStack crossbow) {
        ItemStack ammo = mob.getProjectile(crossbow);
        if (ammo.isEmpty()) {
            ammo = new ItemStack(Items.ARROW);
        }
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(List.of(ammo.copyWithCount(1))));
    }

    private void performCrossbowShot(LivingEntity target) {
        InteractionHand hand = getCrossbowHand();
        ItemStack crossbow = mob.getItemInHand(hand);
        CrossbowItem crossbowItem = (CrossbowItem) crossbow.getItem();

        if (!CrossbowItem.isCharged(crossbow)) {
            loadAmmo(crossbow);
        }

        ((CrossbowItemAccessor) crossbowItem).callShootAll(
                mob.level(), mob, hand, crossbow, 2.0F, 1.0F, target
        );

        mob.setChargingCrossbow(false);
        crossbowState = CrossbowState.UNCHARGED;
    }

    private void clearCrossbowCharge() {
        ItemStack crossbow = mob.getItemInHand(getCrossbowHand());
        if (!crossbow.isEmpty()) {
            crossbow.remove(DataComponents.CHARGED_PROJECTILES);
        }
    }

    private boolean isHoldingCrossbow() {
        return mob.isHolding(GuardItemTags::isCrossbowLikeWeapon);
    }

    private InteractionHand getCrossbowHand() {
        return GuardVillagers.getHandWith(mob, item -> GuardItemTags.isCrossbowLikeWeapon(new ItemStack(item)));
    }

    private boolean friendlyInLineOfSight() {
        List<Entity> nearby = mob.level().getEntities(mob, mob.getBoundingBox().inflate(5.0D));

        for (Entity entity : nearby) {
            if (entity == mob.getTarget()) continue;

            boolean isFriendly = entity == guard.getOwner()
                    || entity.getType() == EntityType.VILLAGER
                    || entity.getType() == GuardVillagers.GUARD_VILLAGER.get()
                    || entity.getType() == EntityType.IRON_GOLEM;

            if (isFriendly && mob.hasLineOfSight(entity) && mob.distanceTo(entity) <= 4.0D) {
                Vec3 facing = mob.getLookAngle();
                Vec3 toEntity = entity.position().subtract(mob.position()).normalize();
                if (facing.dot(toEntity) > 0.9D) return true;
            }
        }

        return false;
    }

    private boolean findNewPosition() {
        Vec3 pos = isValidTarget()
                ? DefaultRandomPos.getPosAway(mob, 16, 7, mob.getTarget().position())
                : DefaultRandomPos.getPos(mob, 16, 7);

        if (pos != null) {
            wantedX = pos.x;
            wantedY = pos.y;
            wantedZ = pos.z;
            return true;
        }

        return false;
    }
}
