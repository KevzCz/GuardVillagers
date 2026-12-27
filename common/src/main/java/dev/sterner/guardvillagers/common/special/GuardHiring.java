package dev.sterner.guardvillagers.common.special;

import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class GuardHiring {

    private static final String TAG_PREFIX = "#";
    private static final String TAG_TRANSLATION_PREFIX = "tag.item.";
    private static final String ENTRY_SEPARATOR = " / ";

    private GuardHiring() {}

    public static boolean canBeHired(GuardEntity guard) {
        return GuardEffectiveConfig.allowHiring(guard) && !guard.isHired();
    }

    public static List<String> entriesFor(GuardEntity guard) {
        List<String> override = guard.getHiringItemsOverride();
        return override.isEmpty() ? List.of(GuardVillagersConfig.hiringItem) : override;
    }

    public static int costFor(GuardEntity guard) {
        Integer override = guard.getHiringCostOverride();
        return override != null ? override : GuardEffectiveConfig.hiringItemCount(guard);
    }

    public static int countCarried(Player player, List<String> entries) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (matches(stack, entries)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static boolean canAfford(Player player, GuardEntity guard) {
        return canAffordItems(player, entriesFor(guard), costFor(guard));
    }

    public static boolean payFromInventory(Player player, GuardEntity guard) {
        return payItems(player, entriesFor(guard), costFor(guard));
    }

    public static boolean canAffordItems(Player player, List<String> entries, int cost) {
        return cost <= 0 || player.getAbilities().instabuild || countCarried(player, entries) >= cost;
    }

    public static boolean payItems(Player player, List<String> entries, int cost) {
        if (!canAffordItems(player, entries, cost)) {
            return false;
        }
        if (cost <= 0 || player.getAbilities().instabuild) {
            return true;
        }
        Inventory inventory = player.getInventory();
        int remaining = cost;
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (matches(stack, entries)) {
                int taken = Math.min(remaining, stack.getCount());
                stack.shrink(taken);
                remaining -= taken;
            }
        }
        inventory.setChanged();
        return true;
    }

    public static boolean matches(ItemStack stack, List<String> entries) {
        if (stack.isEmpty()) {
            return false;
        }
        for (String entry : entries) {
            if (entry.startsWith(TAG_PREFIX)) {
                ResourceLocation tagId = ResourceLocation.tryParse(entry.substring(TAG_PREFIX.length()));
                if (tagId != null && stack.is(TagKey.create(Registries.ITEM, tagId))) {
                    return true;
                }
            } else {
                ResourceLocation itemId = ResourceLocation.tryParse(entry);
                if (itemId != null && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(itemId)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static Component describe(List<String> entries) {
        MutableComponent text = Component.empty();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                text.append(ENTRY_SEPARATOR);
            }
            text.append(describeEntry(entries.get(i)));
        }
        return text;
    }

    private static Component describeEntry(String entry) {
        if (entry.startsWith(TAG_PREFIX)) {
            ResourceLocation tagId = ResourceLocation.tryParse(entry.substring(TAG_PREFIX.length()));
            if (tagId == null) {
                return Component.literal(entry);
            }
            String key = TAG_TRANSLATION_PREFIX + tagId.getNamespace() + "." + tagId.getPath().replace('/', '.');
            return Component.translatableWithFallback(key, entry);
        }
        ResourceLocation itemId = ResourceLocation.tryParse(entry);
        if (itemId == null || !BuiltInRegistries.ITEM.containsKey(itemId)) {
            return Component.literal(entry);
        }
        return Component.translatable(BuiltInRegistries.ITEM.get(itemId).getDescriptionId());
    }
}
