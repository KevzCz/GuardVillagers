package dev.sterner.guardvillagers.common.loot;

import com.mojang.serialization.Codec;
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
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public class OptionalItemEntry extends LootPoolSingletonContainer {

    public static final MapCodec<OptionalItemEntry> CODEC = RecordCodecBuilder.mapCodec(instance ->
            singletonFields(instance)
                    .and(ResourceLocation.CODEC.fieldOf("name").forGetter(entry -> entry.itemId))
                    .and(Codec.BOOL.optionalFieldOf("required", false).forGetter(entry -> entry.required))
                    .apply(instance, OptionalItemEntry::new)
    );

    public static final LootPoolEntryType TYPE = new LootPoolEntryType(CODEC);

    private final ResourceLocation itemId;
    private final boolean required;

    private OptionalItemEntry(
            int weight,
            int quality,
            List<LootItemCondition> conditions,
            List<LootItemFunction> functions,
            ResourceLocation itemId,
            boolean required
    ) {
        super(weight, quality, withAvailabilityCondition(conditions, itemId), functions);
        this.itemId = itemId;
        this.required = required;
    }

    @Override
    public LootPoolEntryType getType() {
        return TYPE;
    }

    @Override
    public void validate(ValidationContext reporter) {
        super.validate(reporter);
        if (!required) {
            return;
        }
        var items = reporter.resolver().lookupOrThrow(Registries.ITEM);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
        if (items.get(key).isEmpty()) {
            reporter.reportProblem("Missing required optional_item entry: " + itemId);
        }
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> lootConsumer, LootContext context) {
        var registry = context.getLevel().registryAccess().lookupOrThrow(Registries.ITEM);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
        var entry = registry.get(key);
        if (entry.isEmpty()) {
            return;
        }

        lootConsumer.accept(new ItemStack(entry.get().value()));
    }

    private static List<LootItemCondition> withAvailabilityCondition(
            List<LootItemCondition> conditions,
            ResourceLocation itemId
    ) {
        List<LootItemCondition> merged = new ArrayList<>(conditions.size() + 1);
        merged.addAll(conditions);
        merged.add(new ItemRegisteredLootCondition(itemId));
        return merged;
    }
}
