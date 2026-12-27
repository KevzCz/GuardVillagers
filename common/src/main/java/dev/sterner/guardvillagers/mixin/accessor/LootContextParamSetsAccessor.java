package dev.sterner.guardvillagers.mixin.accessor;

import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.function.Consumer;

@Mixin(LootContextParamSets.class)
public interface LootContextParamSetsAccessor {
    @Invoker("register")
    static LootContextParamSet guardvillagers$register(String name, Consumer<LootContextParamSet.Builder> type) {
        throw new AssertionError();
    }
}
