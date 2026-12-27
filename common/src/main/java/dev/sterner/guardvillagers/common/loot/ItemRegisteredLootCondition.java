package dev.sterner.guardvillagers.common.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

public record ItemRegisteredLootCondition(ResourceLocation item) implements LootItemCondition {

    public static final MapCodec<ItemRegisteredLootCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(ResourceLocation.CODEC.fieldOf("item").forGetter(ItemRegisteredLootCondition::item))
                    .apply(instance, ItemRegisteredLootCondition::new));

    @Override
    public LootItemConditionType getType() {
        return GuardLootRegistration.ITEM_REGISTERED;
    }

    @Override
    public boolean test(LootContext context) {
        return LootItemChecks.isRegistered(context, item);
    }
}
