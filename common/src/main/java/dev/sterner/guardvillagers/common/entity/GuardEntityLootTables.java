package dev.sterner.guardvillagers.common.entity;

import dev.sterner.guardvillagers.mixin.accessor.LootContextParamSetsAccessor;
import dev.sterner.guardvillagers.GuardVillagers;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public class GuardEntityLootTables {
    public static final String SLOT_PARAM_SET = "slot";
    public static final LootContextParamSet SLOT = LootContextParamSetsAccessor.guardvillagers$register(SLOT_PARAM_SET, (builder) -> {
        builder.optional(LootContextParams.THIS_ENTITY);
    });

    public static final ResourceKey<LootTable> GUARD_MAIN_HAND = registerLootTable("entities/guard_main_hand");
    public static final ResourceKey<LootTable> GUARD_OFF_HAND = registerLootTable("entities/guard_off_hand");
    public static final ResourceKey<LootTable> GUARD_HELMET = registerLootTable("entities/guard_helmet");
    public static final ResourceKey<LootTable> GUARD_CHEST = registerLootTable("entities/guard_chestplate");
    public static final ResourceKey<LootTable> GUARD_LEGGINGS = registerLootTable("entities/guard_legs");
    public static final ResourceKey<LootTable> GUARD_FEET = registerLootTable( "entities/guard_feet");
    public static final ResourceKey<LootTable> GUARD_SPELL_SLOT = registerLootTable("entities/guard_spell_slot");

    public static ResourceKey<LootTable> registerLootTable(String id) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(GuardVillagers.MODID, id));
    }
}
