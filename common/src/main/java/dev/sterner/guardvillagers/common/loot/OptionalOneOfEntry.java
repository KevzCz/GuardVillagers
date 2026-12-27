package dev.sterner.guardvillagers.common.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public class OptionalOneOfEntry extends LootPoolSingletonContainer {

    public static final MapCodec<OptionalOneOfEntry> CODEC = RecordCodecBuilder.mapCodec(instance ->
            singletonFields(instance)
                    .and(ResourceLocation.CODEC.listOf().fieldOf("items").forGetter(entry -> entry.itemIds))
                    .apply(instance, OptionalOneOfEntry::new)
    );

    public static final LootPoolEntryType TYPE = new LootPoolEntryType(CODEC);

    private final List<ResourceLocation> itemIds;

    private OptionalOneOfEntry(
            int weight,
            int quality,
            List<LootItemCondition> conditions,
            List<LootItemFunction> functions,
            List<ResourceLocation> itemIds
    ) {
        super(weight, quality, withAvailabilityCondition(conditions, itemIds), functions);
        this.itemIds = List.copyOf(itemIds);
    }

    @Override
    public LootPoolEntryType getType() {
        return TYPE;
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> lootConsumer, LootContext context) {
        var registry = context.getLevel().registryAccess().lookupOrThrow(Registries.ITEM);
        List<ResourceKey<Item>> available = new ArrayList<>();
        for (ResourceLocation itemId : itemIds) {
            ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
            if (registry.get(key).isPresent()) {
                available.add(key);
            }
        }
        if (available.isEmpty()) {
            return;
        }

        ResourceKey<Item> picked = available.get(context.getRandom().nextInt(available.size()));
        lootConsumer.accept(new ItemStack(registry.getOrThrow(picked).value()));
    }

    private static List<LootItemCondition> withAvailabilityCondition(
            List<LootItemCondition> conditions,
            List<ResourceLocation> itemIds
    ) {
        List<LootItemCondition> merged = new ArrayList<>(conditions.size() + 1);
        merged.addAll(conditions);
        merged.add(new AnyItemsRegisteredLootCondition(itemIds));
        return merged;
    }
}
