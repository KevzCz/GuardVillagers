package dev.sterner.guardvillagers.common.entity;

import dev.sterner.guardvillagers.common.entity.goal.AttackEntityDaytimeGoal;
import dev.sterner.guardvillagers.common.entity.goal.ConfigGatedGoal;
import dev.sterner.guardvillagers.common.entity.goal.HealGolemGoal;
import dev.sterner.guardvillagers.common.entity.goal.HealGuardAndPlayerGoal;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import dev.sterner.guardvillagers.common.special.GuardEffectiveConfig;
import dev.sterner.guardvillagers.mixin.accessor.MobAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;

public final class VillageMobGoals {

    private VillageMobGoals() {}

    public static void add(Entity entity, Level level) {
        if (!(level instanceof ServerLevel) || !(entity instanceof Mob mob) || GuardMagic.isSummon(entity)) {
            return;
        }
        if (!((MobConfigOverrideAccess) mob).guardvillagers$claimVillageGoals()) {
            return;
        }
        GoalSelector goals = ((MobAccessor) mob).guardvillagers$getGoalSelector();
        GoalSelector targets = ((MobAccessor) mob).guardvillagers$getTargetSelector();

        if (mob instanceof Raider raider) {
            targets.addGoal(5, new ConfigGatedGoal(new NearestAttackableTargetGoal<>(raider, Animal.class, false),
                    () -> GuardEffectiveConfig.raidAnimals(raider) && raider.hasActiveRaid()));
        }

        if (mob instanceof Monster && !(mob instanceof Spider)) {
            targets.addGoal(2, new ConfigGatedGoal(new NearestAttackableTargetGoal<>(mob, GuardEntity.class, false),
                    () -> GuardEffectiveConfig.attackAllMobs(mob)));
        }
        if (mob instanceof Spider spider) {
            targets.addGoal(3, new ConfigGatedGoal(new AttackEntityDaytimeGoal<>(spider, GuardEntity.class),
                    () -> GuardEffectiveConfig.attackAllMobs(spider)));
        }

        if (mob instanceof AbstractIllager illager) {
            goals.addGoal(2, new ConfigGatedGoal(new AvoidEntityGoal<>(illager, PolarBear.class, 6.0F, 1.0D, 1.2D),
                    () -> GuardEffectiveConfig.illagersRunFromPolarBears(illager)));
            targets.addGoal(2, new NearestAttackableTargetGoal<>(illager, GuardEntity.class, false));
        }

        if (mob instanceof Villager villager) {
            goals.addGoal(2, new ConfigGatedGoal(new AvoidEntityGoal<>(villager, PolarBear.class, 6.0F, 1.0D, 1.2D, bear -> !GuardMagic.isSummon(bear)),
                    () -> GuardEffectiveConfig.villagersRunFromPolarBears(villager)));
            goals.addGoal(2, new ConfigGatedGoal(new AvoidEntityGoal<>(villager, Witch.class, 6.0F, 1.0D, 1.2D),
                    () -> GuardEffectiveConfig.witchesVillager(villager)));
            goals.addGoal(1, new ConfigGatedGoal(new HealGolemGoal(villager),
                    () -> GuardEffectiveConfig.blackSmithHealing(villager)));
            goals.addGoal(1, new ConfigGatedGoal(new HealGuardAndPlayerGoal(villager, 1.0D, 100, 0, 10.0F),
                    () -> GuardEffectiveConfig.clericHealing(villager)));
        }

        if (mob instanceof IronGolem golem) {
            targets.getAvailableGoals().stream().map(WrappedGoal::getGoal).filter(goal -> goal instanceof HurtByTargetGoal).findFirst().ifPresent(angerGoal -> {
                targets.removeGoal(angerGoal);
                targets.addGoal(2, new HurtByTargetGoal(golem, GuardEntity.class).setAlertOthers());
            });
        }

        if (mob instanceof Zombie zombie) {
            targets.addGoal(3, new NearestAttackableTargetGoal<>(zombie, GuardEntity.class, false));
        }

        if (mob instanceof Ravager ravager) {
            targets.addGoal(2, new NearestAttackableTargetGoal<>(ravager, GuardEntity.class, false));
        }

        if (mob instanceof Witch witch) {
            targets.addGoal(3, new ConfigGatedGoal(new NearestAttackableTargetGoal<>(witch, Villager.class, true),
                    () -> GuardEffectiveConfig.witchesVillager(witch)));
            targets.addGoal(3, new ConfigGatedGoal(new NearestAttackableTargetGoal<>(witch, IronGolem.class, true),
                    () -> GuardEffectiveConfig.witchesVillager(witch)));
            targets.addGoal(3, new ConfigGatedGoal(new NearestAttackableTargetGoal<>(witch, GuardEntity.class, true),
                    () -> GuardEffectiveConfig.witchesVillager(witch)));
        }

        if (mob instanceof Cat cat) {
            goals.addGoal(1, new AvoidEntityGoal<>(cat, AbstractIllager.class, 12.0F, 1.0D, 1.2D));
        }
    }
}
