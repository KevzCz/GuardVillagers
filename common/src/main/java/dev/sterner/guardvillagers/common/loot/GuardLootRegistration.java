package dev.sterner.guardvillagers.common.loot;

import dev.architectury.event.events.common.LootEvent;
import dev.architectury.registry.registries.DeferredRegister;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.contract.ContractLootEntry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

public final class GuardLootRegistration {

    private static final DeferredRegister<LootPoolEntryType> ENTRY_TYPES = DeferredRegister.create(GuardVillagers.MODID, Registries.LOOT_POOL_ENTRY_TYPE);
    private static final DeferredRegister<LootItemConditionType> CONDITION_TYPES = DeferredRegister.create(GuardVillagers.MODID, Registries.LOOT_CONDITION_TYPE);
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTION_TYPES = DeferredRegister.create(GuardVillagers.MODID, Registries.LOOT_FUNCTION_TYPE);

    public static final LootItemConditionType ITEM_REGISTERED =
            new LootItemConditionType(ItemRegisteredLootCondition.CODEC);
    public static final LootItemConditionType ANY_ITEMS_REGISTERED =
            new LootItemConditionType(AnyItemsRegisteredLootCondition.CODEC);
    public static final LootItemConditionType MAGIC_ENGINE =
            new LootItemConditionType(MagicEngineLootCondition.CODEC);
    public static final LootItemConditionType MAIN_HAND =
            new LootItemConditionType(MainHandLootCondition.CODEC);
    public static final LootItemFunctionType<FillSpellBookFunction> FILL_SPELL_BOOK =
            new LootItemFunctionType<>(FillSpellBookFunction.CODEC);

    private GuardLootRegistration() {}

    public static void register() {
        ENTRY_TYPES.register("optional_item", () -> OptionalItemEntry.TYPE);
        ENTRY_TYPES.register("optional_one_of", () -> OptionalOneOfEntry.TYPE);
        ENTRY_TYPES.register("contract", () -> ContractLootEntry.TYPE);
        CONDITION_TYPES.register("item_registered", () -> ITEM_REGISTERED);
        CONDITION_TYPES.register("any_items_registered", () -> ANY_ITEMS_REGISTERED);
        CONDITION_TYPES.register("magic_engine", () -> MAGIC_ENGINE);
        CONDITION_TYPES.register("main_hand", () -> MAIN_HAND);
        FUNCTION_TYPES.register("fill_spell_book", () -> FILL_SPELL_BOOK);
        ENTRY_TYPES.register();
        CONDITION_TYPES.register();
        FUNCTION_TYPES.register();
        LootEvent.MODIFY_LOOT_TABLE.register((key, context, builtin) ->
                context.addPool(LootPool.lootPool().add(ContractLootEntry.builder(key.location()))));
    }
}
