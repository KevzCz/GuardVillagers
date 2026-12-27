package dev.sterner.guardvillagers.common.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.sterner.guardvillagers.common.special.GuardHiring;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

import java.util.List;

public record MainHandLootCondition(List<String> items) implements LootItemCondition {

    public static final MapCodec<MainHandLootCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(Codec.STRING.listOf().fieldOf("items").forGetter(MainHandLootCondition::items))
                    .apply(instance, MainHandLootCondition::new));

    @Override
    public LootItemConditionType getType() {
        return GuardLootRegistration.MAIN_HAND;
    }

    @Override
    public boolean test(LootContext context) {
        return context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity holder
                && GuardHiring.matches(holder.getMainHandItem(), items);
    }
}
