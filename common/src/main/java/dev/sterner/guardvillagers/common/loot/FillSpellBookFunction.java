package dev.sterner.guardvillagers.common.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.NumberProviders;

import java.util.List;

public class FillSpellBookFunction extends LootItemConditionalFunction {

    public static final MapCodec<FillSpellBookFunction> CODEC = RecordCodecBuilder.mapCodec(instance ->
            commonFields(instance)
                    .and(NumberProviders.CODEC.fieldOf("spells").forGetter(function -> function.spells))
                    .and(ResourceLocation.CODEC.listOf().optionalFieldOf("pools", List.of()).forGetter(function -> function.pools))
                    .apply(instance, FillSpellBookFunction::new));

    private final NumberProvider spells;
    private final List<ResourceLocation> pools;

    private FillSpellBookFunction(List<LootItemCondition> conditions, NumberProvider spells, List<ResourceLocation> pools) {
        super(conditions);
        this.spells = spells;
        this.pools = pools;
    }

    @Override
    public LootItemFunctionType<FillSpellBookFunction> getType() {
        return GuardLootRegistration.FILL_SPELL_BOOK;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        if (context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof GuardEntity guard) {
            guard.magic().fillSpellBook(context.getLevel(), stack, spells.getInt(context), pools);
        }
        return stack;
    }
}
