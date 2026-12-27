package dev.sterner.guardvillagers.common.loot;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootContext;

final class LootItemChecks {

    private LootItemChecks() {}

    static boolean isRegistered(LootContext context, ResourceLocation itemId) {
        var registry = context.getLevel().registryAccess().lookupOrThrow(Registries.ITEM);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, itemId);
        return registry.get(key).isPresent();
    }

    static boolean anyRegistered(LootContext context, List<ResourceLocation> itemIds) {
        for (ResourceLocation itemId : itemIds) {
            if (isRegistered(context, itemId)) {
                return true;
            }
        }
        return false;
    }
}
