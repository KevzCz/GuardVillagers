package dev.sterner.guardvillagers.common.contract;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public class ContractLootEntry extends LootPoolSingletonContainer {

    public static final MapCodec<ContractLootEntry> CODEC = RecordCodecBuilder.mapCodec(instance ->
            singletonFields(instance)
                    .and(ResourceLocation.CODEC.fieldOf("table").forGetter(entry -> entry.table))
                    .apply(instance, ContractLootEntry::new)
    );

    public static final LootPoolEntryType TYPE = new LootPoolEntryType(CODEC);

    private final ResourceLocation table;

    private ContractLootEntry(int weight, int quality, List<LootItemCondition> conditions, List<LootItemFunction> functions,
                              ResourceLocation table) {
        super(weight, quality, conditions, functions);
        this.table = table;
    }

    public static LootPoolSingletonContainer.Builder<?> builder(ResourceLocation table) {
        return simpleBuilder((weight, quality, conditions, functions) ->
                new ContractLootEntry(weight, quality, conditions, functions, table));
    }

    @Override
    public LootPoolEntryType getType() {
        return TYPE;
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> lootConsumer, LootContext context) {
        if (!GuardVillagersConfig.contractsEnabled || !GuardVillagersConfig.contractLootEnabled) {
            return;
        }
        for (ContractLootRegistry.Rule rule : ContractLootRegistry.INSTANCE.forTable(table)) {
            if (context.getRandom().nextFloat() >= rule.chance()) {
                continue;
            }
            ContractLootRegistry.pick(rule.contracts(), context.getRandom()).ifPresent(terms -> {
                ItemStack stack = new ItemStack(GuardVillagers.CONTRACT);
                stack.set(GuardContractComponents.CONTRACT_TERMS, terms);
                lootConsumer.accept(stack);
            });
        }
    }
}
