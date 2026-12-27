package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

public class GuardRunToEatGoal extends RandomStrollGoal {
    private final GuardEntity guard;
    private int walkTimer;
    private LivingEntity savedTarget;

    public GuardRunToEatGoal(GuardEntity guard) {
        super(guard, 1.0D);
        this.guard = guard;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.TARGET, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return guard.getHealth() < (guard.getMaxHealth() / 2) && GuardEatFoodGoal.isConsumable(guard.getOffhandItem()) && !guard.isEating() && guard.getTarget() != null && this.getPosition() != null;
    }

    @Override
    public void start() {
        super.start();
        this.savedTarget = this.guard.getTarget();
        this.guard.setTarget(null);
        if (this.walkTimer <= 0) {
            this.walkTimer = 20;
        }
    }

    @Override
    public void tick() {
        --walkTimer;
        List<LivingEntity> list = this.guard.level().getEntitiesOfClass(LivingEntity.class, this.guard.getBoundingBox().inflate(5.0D, 3.0D, 5.0D));
        if (!list.isEmpty()) {
            for (LivingEntity mob : list) {
                if (mob != null) {
                    if (mob.getLastHurtMob() instanceof GuardEntity || mob instanceof Mob && ((Mob) mob).getTarget() instanceof GuardEntity) {
                        if (walkTimer < 20)
                            this.walkTimer += 5;
                    }
                }
            }
        }
    }


    @Override
    protected Vec3 getPosition() {
        List<LivingEntity> list = this.guard.level().getEntitiesOfClass(LivingEntity.class, this.guard.getBoundingBox().inflate(5.0D, 3.0D, 5.0D));
        if (!list.isEmpty()) {
            for (LivingEntity mob : list) {
                if (mob != null) {
                    if (mob.getLastHurtMob() instanceof GuardEntity || mob instanceof Mob && ((Mob) mob).getTarget() instanceof GuardEntity) {
                        return DefaultRandomPos.getPosAway(guard, 16, 7, mob.position());
                    }
                }
            }
        }
        return super.getPosition();
    }

    @Override
    public boolean canContinueToUse() {
        return super.canContinueToUse() && this.walkTimer > 0 && !guard.isEating();
    }

    @Override
    public void stop() {
        super.stop();
        this.guard.startUsingItem(InteractionHand.OFF_HAND);
        this.guard.getNavigation().stop();
        if (this.savedTarget != null && this.savedTarget.isAlive() && this.guard.getTarget() == null) {
            this.guard.setTarget(this.savedTarget);
        }
        this.savedTarget = null;
    }
}