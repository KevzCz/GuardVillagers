package dev.sterner.guardvillagers.common.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

public record AnyItemsRegisteredLootCondition(List<ResourceLocation> items) implements LootItemCondition {

    public static final MapCodec<AnyItemsRegisteredLootCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(ResourceLocation.CODEC.listOf().fieldOf("items").forGetter(AnyItemsRegisteredLootCondition::items))
                    .apply(instance, AnyItemsRegisteredLootCondition::new));

    @Override
    public LootItemConditionType getType() {
        return GuardLootRegistration.ANY_ITEMS_REGISTERED;
    }

    @Override
    public boolean test(LootContext context) {
        return LootItemChecks.anyRegistered(context, items);
    }
}
