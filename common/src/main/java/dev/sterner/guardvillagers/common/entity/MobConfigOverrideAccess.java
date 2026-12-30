package dev.sterner.guardvillagers.common.entity;

import com.google.gson.JsonElement;

import java.util.Map;

public interface MobConfigOverrideAccess {
    Map<String, JsonElement> guardvillagers$getConfigOverrides();

    void guardvillagers$setConfigOverrides(Map<String, JsonElement> overrides);

    boolean guardvillagers$claimVillageGoals();
}
