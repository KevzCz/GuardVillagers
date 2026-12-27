package dev.sterner.guardvillagers.common.ai;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;

import java.util.UUID;

public final class GuardAllies {

    private GuardAllies() {}

    public static boolean isOwnerPet(GuardEntity self, LivingEntity e) {
        if (!self.isHired()) return false;
        UUID ownerUuid = self.getOwnerUUID();
        if (ownerUuid == null) return false;
        return e instanceof TamableAnimal tameable
                && tameable.isTame()
                && ownerUuid.equals(tameable.getOwnerUUID());
    }

    public static boolean isSummonOfAlly(GuardEntity self, Entity e) {
        LivingEntity summoner = GuardMagic.summonerOf(e);
        return summoner != null && (summoner == self || isAlly(self, summoner));
    }

    public static boolean isAlly(GuardEntity self, LivingEntity e) {
        if (e == null || !e.isAlive() || e == self) return false;

        if (self.isHired() && (self.isOwnedBy(e) || isOwnerPet(self, e))) {
            return true;
        }
        return (e instanceof Villager)
                || (e instanceof GuardEntity)
                || (e instanceof IronGolem);
    }
}
