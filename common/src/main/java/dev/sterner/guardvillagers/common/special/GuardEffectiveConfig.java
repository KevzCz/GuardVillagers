package dev.sterner.guardvillagers.common.special;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.MobConfigOverrideAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

public final class GuardEffectiveConfig {

    public static final String HEALTH_MODIFIER_KEY = "healthModifier";
    public static final String SPEED_MODIFIER_KEY = "speedModifier";
    public static final String FOLLOW_RANGE_MODIFIER_KEY = "followRangeModifier";
    public static final String ATTACK_ALL_MOBS_KEY = "attackAllMobs";
    public static final String CLERIC_HEALING_KEY = "clericHealing";
    public static final String BLACKSMITH_HEALING_KEY = "blackSmithHealing";
    public static final String WITCHES_VILLAGER_KEY = "witchesVillager";
    public static final String RAID_ANIMALS_KEY = "raidAnimals";
    public static final String VILLAGERS_RUN_FROM_POLAR_BEARS_KEY = "villagersRunFromPolarBears";
    public static final String ILLAGERS_RUN_FROM_POLAR_BEARS_KEY = "illagersRunFromPolarBears";
    public static final String CONFIG_OVERRIDES_TAG = "ConfigOverrides";

    private GuardEffectiveConfig() {}

    public static float spellSlotScrollChance(@Nullable GuardEntity guard) {
        return readFloat(guard, "spellSlotScrollChance", GuardVillagersConfig.spellSlotScrollChance);
    }

    public static int spellSlotScrollMaxTier(@Nullable GuardEntity guard) {
        return readInt(guard, "spellSlotScrollMaxTier", GuardVillagersConfig.spellSlotScrollMaxTier);
    }

    public static double healthModifier(@Nullable GuardEntity guard) {
        return readDouble(guard, HEALTH_MODIFIER_KEY, GuardVillagersConfig.healthModifier);
    }

    public static double speedModifier(@Nullable GuardEntity guard) {
        return readDouble(guard, SPEED_MODIFIER_KEY, GuardVillagersConfig.speedModifier);
    }

    public static double followRangeModifier(@Nullable GuardEntity guard) {
        return readDouble(guard, FOLLOW_RANGE_MODIFIER_KEY, GuardVillagersConfig.followRangeModifier);
    }

    public static float amountOfHealthRegenerated(@Nullable GuardEntity guard) {
        return readFloat(guard, "amountOfHealthRegenerated", GuardVillagersConfig.amountOfHealthRegenerated);
    }

    public static boolean allowHiring(@Nullable GuardEntity guard) {
        if (guard != null && guard.getHireableOverride() != null) {
            return guard.getHireableOverride();
        }
        return readBoolean(guard, "allowHiring", GuardVillagersConfig.allowHiring);
    }

    public static boolean followHero(@Nullable GuardEntity guard) {
        if (guard != null && guard.getFollowHeroOverride() != null) {
            return guard.getFollowHeroOverride();
        }
        return readBoolean(guard, "followHero", GuardVillagersConfig.followHero);
    }

    public static int reputationRequirement(@Nullable GuardEntity guard) {
        return readInt(guard, "reputationRequirement", GuardVillagersConfig.reputationRequirement);
    }

    public static int reputationRequirementToBeAttacked(@Nullable GuardEntity guard) {
        return readInt(guard, "reputationRequirementToBeAttacked", GuardVillagersConfig.reputationRequirementToBeAttacked);
    }

    public static int reputationLostOnAttack(@Nullable GuardEntity guard) {
        return readInt(guard, "reputationLostOnAttack", GuardVillagersConfig.reputationLostOnAttack);
    }

    public static int hiringItemCount(@Nullable GuardEntity guard) {
        return readInt(guard, "hiringItemCount", GuardVillagersConfig.hiringItemCount);
    }

    public static float chanceToDropEquipment(@Nullable GuardEntity guard) {
        return readFloat(guard, "chanceToDropEquipment", GuardVillagersConfig.chanceToDropEquipment);
    }

    public static boolean giveGuardStuffHotv(@Nullable GuardEntity guard) {
        return readBoolean(guard, "giveGuardStuffHotv", GuardVillagersConfig.giveGuardStuffHotv);
    }

    public static boolean setGuardPatrolHotv(@Nullable GuardEntity guard) {
        return readBoolean(guard, "setGuardPatrolHotv", GuardVillagersConfig.setGuardPatrolHotv);
    }

    public static GuardVillagersConfig.SupportBuffPriority supportBuffPriority(@Nullable GuardEntity guard) {
        if (guard != null) return guard.getBuffPriority();
        return GuardVillagersConfig.supportBuffPriority;
    }

    public static float hiredOwnerHealThreshold(@Nullable GuardEntity guard) {
        return readFloat(guard, "hiredOwnerHealThreshold", GuardVillagersConfig.hiredOwnerHealThreshold);
    }

    public static boolean attackAllMobs(@Nullable Mob mob) {
        return readBoolean(mob, ATTACK_ALL_MOBS_KEY, GuardVillagersConfig.attackAllMobs);
    }

    public static boolean clericHealing(@Nullable Mob mob) {
        return readBoolean(mob, CLERIC_HEALING_KEY, GuardVillagersConfig.clericHealing);
    }

    public static boolean blackSmithHealing(@Nullable Mob mob) {
        return readBoolean(mob, BLACKSMITH_HEALING_KEY, GuardVillagersConfig.blackSmithHealing);
    }

    public static boolean witchesVillager(@Nullable Mob mob) {
        return readBoolean(mob, WITCHES_VILLAGER_KEY, GuardVillagersConfig.witchesVillager);
    }

    public static boolean raidAnimals(@Nullable Mob mob) {
        return readBoolean(mob, RAID_ANIMALS_KEY, GuardVillagersConfig.raidAnimals);
    }

    public static boolean villagersRunFromPolarBears(@Nullable Mob mob) {
        return readBoolean(mob, VILLAGERS_RUN_FROM_POLAR_BEARS_KEY, GuardVillagersConfig.villagersRunFromPolarBears);
    }

    public static boolean illagersRunFromPolarBears(@Nullable Mob mob) {
        return readBoolean(mob, ILLAGERS_RUN_FROM_POLAR_BEARS_KEY, GuardVillagersConfig.illagersRunFromPolarBears);
    }

    public static Map<String, JsonElement> readOverrides(CompoundTag nbt) {
        if (!nbt.contains(CONFIG_OVERRIDES_TAG)) {
            return Map.of();
        }
        JsonObject root = JsonParser.parseString(nbt.getString(CONFIG_OVERRIDES_TAG)).getAsJsonObject();
        Map<String, JsonElement> overrides = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            overrides.put(entry.getKey(), entry.getValue());
        }
        return overrides;
    }

    public static void writeOverrides(CompoundTag nbt, Map<String, JsonElement> overrides) {
        if (overrides.isEmpty()) {
            return;
        }
        JsonObject root = new JsonObject();
        overrides.forEach(root::add);
        nbt.putString(CONFIG_OVERRIDES_TAG, root.toString());
    }

    private static Map<String, JsonElement> overrides(@Nullable Mob mob) {
        return mob != null ? ((MobConfigOverrideAccess) mob).guardvillagers$getConfigOverrides() : Map.of();
    }

    private static float readFloat(@Nullable Mob mob, String key, float fallback) {
        JsonElement value = overrides(mob).get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            return value.getAsFloat();
        }
        return fallback;
    }

    private static int readInt(@Nullable Mob mob, String key, int fallback) {
        JsonElement value = overrides(mob).get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            return value.getAsInt();
        }
        return fallback;
    }

    private static double readDouble(@Nullable Mob mob, String key, double fallback) {
        JsonElement value = overrides(mob).get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            return value.getAsDouble();
        }
        return fallback;
    }

    private static boolean readBoolean(@Nullable Mob mob, String key, boolean fallback) {
        JsonElement value = overrides(mob).get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
            return value.getAsBoolean();
        }
        return fallback;
    }
}
