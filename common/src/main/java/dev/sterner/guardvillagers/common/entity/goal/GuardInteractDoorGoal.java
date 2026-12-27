package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

public class GuardInteractDoorGoal extends OpenDoorGoal {
    private final GuardEntity guard;

    public GuardInteractDoorGoal(GuardEntity pMob, boolean pCloseDoor) {
        super(pMob, pCloseDoor);
        this.guard = pMob;
    }

    @Override
    public boolean canUse() {
        return super.canUse();
    }

    @Override
    public void start() {
        super.start();
        guard.swing(InteractionHand.MAIN_HAND);
    }

    private boolean areOtherMobsComingThroughDoor(GuardEntity pEntity) {
        List<? extends PathfinderMob> nearbyEntityList = pEntity.level().getEntitiesOfClass(PathfinderMob.class, pEntity.getBoundingBox().inflate(4.0D));
        for (PathfinderMob mob : nearbyEntityList) {
            if (mob != pEntity && mob.blockPosition().closerToCenterThan(pEntity.position(), 2.0D) && isMobComingThroughDoor(mob)) {
                return true;
            }
        }
        return false;
    }

    private boolean isMobComingThroughDoor(PathfinderMob pEntity) {
        if (pEntity.getNavigation() == null) {
            return false;
        } else {
            Path path = pEntity.getNavigation().getPath();
            if (path == null || path.isDone()) {
                return false;
            } else {
                Node node = path.getPreviousNode();
                if (node == null) {
                    return false;
                } else {
                    Node node1 = path.getNextNode();
                    return pEntity.blockPosition().equals(node.asBlockPos()) || pEntity.blockPosition().equals(node1.asBlockPos());
                }
            }
        }
    }
}
