package dev.sterner.guardvillagers.common.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

public record MagicEngineLootCondition(String engine) implements LootItemCondition {

    public static final MapCodec<MagicEngineLootCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(Codec.STRING.fieldOf("engine").forGetter(MagicEngineLootCondition::engine))
                    .apply(instance, MagicEngineLootCondition::new));

    @Override
    public LootItemConditionType getType() {
        return GuardLootRegistration.MAGIC_ENGINE;
    }

    @Override
    public boolean test(LootContext context) {
        return GuardMagic.engine().id().equals(engine);
    }
}
