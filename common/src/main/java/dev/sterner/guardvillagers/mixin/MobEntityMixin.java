package dev.sterner.guardvillagers.mixin;

import com.google.gson.JsonElement;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.MobConfigOverrideAccess;
import dev.sterner.guardvillagers.common.special.GuardEffectiveConfig;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Targeting;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.Level;

@Mixin(Mob.class)
public abstract class MobEntityMixin extends LivingEntity implements Targeting, MobConfigOverrideAccess {
    @Unique
    private Map<String, JsonElement> guardvillagers$configOverrides = Map.of();

    @Unique
    private boolean guardvillagers$villageGoals;

    protected MobEntityMixin(EntityType<? extends LivingEntity> entityType, Level world) {
        super(entityType, world);
    }

    @Override
    public Map<String, JsonElement> guardvillagers$getConfigOverrides() {
        return this.guardvillagers$configOverrides;
    }

    @Override
    public void guardvillagers$setConfigOverrides(Map<String, JsonElement> overrides) {
        this.guardvillagers$configOverrides = overrides != null ? Map.copyOf(overrides) : Map.of();
    }

    @Override
    public boolean guardvillagers$claimVillageGoals() {
        if (this.guardvillagers$villageGoals) {
            return false;
        }
        this.guardvillagers$villageGoals = true;
        return true;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void guardvillagers$writeConfigOverrides(CompoundTag nbt, CallbackInfo ci) {
        GuardEffectiveConfig.writeOverrides(nbt, this.guardvillagers$configOverrides);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void guardvillagers$readConfigOverrides(CompoundTag nbt, CallbackInfo ci) {
        this.guardvillagers$setConfigOverrides(GuardEffectiveConfig.readOverrides(nbt));
    }

    @Inject(method = "setTarget", at = @At("TAIL"))
    private void onSetTarget(@Nullable LivingEntity target, CallbackInfo ci) {
        if (target == null || ((Mob)(Object)this) instanceof GuardEntity) {
            return;
        }
        boolean isVillager = target.getType() == EntityType.VILLAGER || target instanceof GuardEntity;
        if (isVillager) {
            List<Mob> list = ((Mob)(Object)this).level().getEntitiesOfClass(Mob.class, ((Mob)(Object)this).getBoundingBox().inflate(GuardVillagersConfig.guardVillagerHelpRange, 5.0D, GuardVillagersConfig.guardVillagerHelpRange));
            for (Mob mobEntity : list) {
                if ((mobEntity instanceof GuardEntity || ((Mob)(Object)this).getType() == EntityType.IRON_GOLEM) && mobEntity.getTarget() == null) {
                    mobEntity.setTarget(((Mob)(Object)this));
                }
            }
        }

        if (((Mob)(Object)this) instanceof IronGolem golem && target instanceof GuardEntity) {
            golem.setTarget(null);
        }
    }

    @Inject(method = "doHurtTarget", at = @At("RETURN"))
    private void guardvillagers$afterMeleeHit(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && (Object) this instanceof GuardEntity guard) {
            guard.onMeleeHit(target);
        }
    }
}
