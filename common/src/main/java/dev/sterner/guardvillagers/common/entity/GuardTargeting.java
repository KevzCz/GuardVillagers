package dev.sterner.guardvillagers.common.entity;

import dev.sterner.guardvillagers.mixin.accessor.EntityAccessor;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class GuardTargeting {

    private GuardTargeting() {}

    public static boolean isBlacklisted(LivingEntity target) {
        return GuardVillagersConfig.mobBlackList.contains(((EntityAccessor) target).guardvillagers$getEncodeId());
    }

    public static boolean isOwnerPet(GuardEntity guard, LivingEntity target) {
        if (!guard.isHired()) return false;
        UUID ownerUuid = guard.getOwnerUUID();
        if (ownerUuid == null) return false;
        return target instanceof TamableAnimal tameable
                && tameable.isTame()
                && ownerUuid.equals(tameable.getOwnerUUID());
    }

    public static boolean isProtectedAlly(GuardEntity guard, LivingEntity target) {
        return target.hasEffect(MobEffects.HERO_OF_THE_VILLAGE)
                || guard.isOwnedBy(target)
                || guard.isSpellSummon(target)
                || isOwnerPet(guard, target)
                || target instanceof Villager
                || target instanceof IronGolem
                || target instanceof GuardEntity
                || isSummonOfProtectedAlly(guard, target);
    }

    private static boolean isSummonOfProtectedAlly(GuardEntity guard, LivingEntity target) {
        LivingEntity summoner = GuardMagic.summonerOf(target);
        return summoner != null && (summoner == guard || isProtectedAlly(guard, summoner));
    }

    public static boolean areOnOneSideThroughSummons(LivingEntity attacker, LivingEntity target) {
        if (GuardMagic.summonerOf(attacker) instanceof GuardEntity guard) {
            return target == guard || isProtectedAlly(guard, target);
        }
        return attacker instanceof IronGolem && GuardMagic.summonerOf(target) instanceof GuardEntity;
    }

    public static boolean isThreateningAlly(GuardEntity guard, LivingEntity attacker) {
        LivingEntity victim = attacker instanceof Mob mob ? mob.getTarget() : null;
        return victim != null && (victim == guard || isProtectedAlly(guard, victim));
    }

    
    public static boolean isHostileMob(LivingEntity target) {
        return target instanceof Enemy;
    }

    

    public static boolean isInAttackMobsList(GuardEntity guard, LivingEntity target) {
        if (guard.getAttackMobs().isEmpty()) return false;
        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        return guard.getAttackMobs().contains(entityId);
    }

    public static boolean isRetaliationTarget(GuardEntity guard, LivingEntity target) {
        return target == guard.getLastHurtByMob() || target == guard.getTarget() && guard.getLastHurtByMob() != null;
    }

    public static boolean passesGuardFilters(GuardEntity guard, LivingEntity target) {
        if (isBlacklisted(target) || isProtectedAlly(guard, target)) {
            return false;
        }
        if (isOwnerCombatTarget(guard, target)) {
            return true;
        }
        if (target instanceof Player) {
            return guard.shouldAttackPlayers() || isRetaliationTarget(guard, target);
        }
        LivingEntity summoner = GuardMagic.summonerOf(target);
        if (summoner != null) {
            return isInAttackMobsList(guard, target) || isRetaliationTarget(guard, target)
                    || isThreateningAlly(guard, target) || passesGuardFilters(guard, summoner);
        }
        if (target instanceof Mob) {
            return isHostileMob(target) || isInAttackMobsList(guard, target) || isRetaliationTarget(guard, target);
        }
        return true;
    }

    public static boolean isOwnerCombatTarget(GuardEntity guard, LivingEntity target) {
        if (!guard.isHired()) return false;
        LivingEntity owner = guard.getOwner();
        if (owner == null) return false;
        return target == owner.getLastHurtByMob() || target == owner.getLastHurtMob();
    }

    
    public static boolean isProactiveHuntTarget(LivingEntity entity) {
        return GuardVillagersConfig.attackAllMobs
                && entity instanceof Mob
                && isHostileMob(entity)
                && !isBlacklisted(entity);
    }

    
    public static boolean isVisibleCurrentTarget(GuardEntity guard, @Nullable LivingEntity target, double rangeSq) {
        if (target == null || !target.isAlive() || target.isSpectator() || !passesGuardFilters(guard, target)) {
            return false;
        }
        return guard.canAttack(target)
                && guard.getSensing().hasLineOfSight(target)
                && guard.distanceToSqr(target) <= rangeSq;
    }

    public static boolean isVisibleHostileTarget(GuardEntity guard, @Nullable LivingEntity target, double rangeSq) {
        if (target == null || !target.isAlive() || target.isSpectator()) {
            return false;
        }
        boolean validTarget = isHostileMob(target)
                || isInAttackMobsList(guard, target)
                || (target instanceof Player && !isProtectedAlly(guard, target)
                        && (guard.shouldAttackPlayers() || isRetaliationTarget(guard, target)));
        if (!validTarget) {
            return false;
        }
        return guard.canAttack(target)
                && guard.getSensing().hasLineOfSight(target)
                && guard.distanceToSqr(target) <= rangeSq;
    }
}
