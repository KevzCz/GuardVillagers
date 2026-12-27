package dev.sterner.guardvillagers.common.entity;

import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.magic.IgnoredSpells;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.SpellDataComponents;
import net.spell_engine.api.spell.container.SpellChoice;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.api.tags.SpellEngineItemTags;
import net.spell_engine.item.ScrollItem;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class GuardSpellChoiceResolver {

    private GuardSpellChoiceResolver() {}

    
    public static boolean resolveForGuard(GuardEntity guard) {
        if (guard.level().isClientSide() || !(guard.level() instanceof ServerLevel)) {
            return false;
        }
        if (guard.guardInventory == null) {
            return false;
        }

        boolean changed = false;
        changed |= resolveInventorySlot(guard, GuardEntity.SPELL_SLOT_INDEX);
        changed |= resolveInventorySlot(guard, 5);
        changed |= resolveInventorySlot(guard, 4);
        return changed;
    }

    private static boolean resolveInventorySlot(GuardEntity guard, int slot) {
        ItemStack stack = guard.guardInventory.getItem(slot);
        if (!shouldResolve(stack)) {
            return false;
        }
        ItemStack before = stack.copy();
        resolveStack(guard, stack);
        if (ItemStack.matches(before, stack)) {
            return false;
        }
        guard.guardInventory.setItem(slot, stack);
        return true;
    }

    private static void resolveStack(GuardEntity guard, ItemStack stack) {
        SpellChoice choice = stack.get(SpellDataComponents.SPELL_CHOICE);
        if (choice != null && !choice.isEmpty()) {
            bindRandomFromChoicePool(guard, stack, choice);
            return;
        }

        trimExcessBoundSpells(guard, stack);
    }

    private static void bindRandomFromChoicePool(GuardEntity guard, ItemStack stack, SpellChoice choice) {
        List<ResourceLocation> poolSpells = collectPoolSpells((ServerLevel) guard.level(), choice.pool());
        if (poolSpells.isEmpty()) {
            return;
        }

        ResourceLocation picked = poolSpells.get(guard.getRandom().nextInt(poolSpells.size()));
        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        if (container == null) {
            container = new SpellContainer(SpellContainer.ContentType.MAGIC, "", "", 0, List.of());
        }

        stack.set(SpellDataComponents.SPELL_CONTAINER, container.withSpellId(picked));
        stack.remove(SpellDataComponents.SPELL_CHOICE);

        if (!guard.level().isClientSide()) {
            GuardDebugManager.broadcast(guard,
                    "🎲 Rolled spell choice → " + picked.getPath(),
                    ChatFormatting.AQUA);
        }
    }

    private static void trimExcessBoundSpells(GuardEntity guard, ItemStack stack) {
        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        if (container == null || container.spell_ids().size() <= 1) {
            return;
        }

        int allowed = container.max_spell_count();
        if (allowed != 1) {
            return;
        }

        List<String> bound = container.spell_ids().stream()
                .filter(id -> !IgnoredSpells.contains(id))
                .toList();
        if (bound.isEmpty()) {
            return;
        }
        String picked = bound.get(guard.getRandom().nextInt(bound.size()));
        stack.set(SpellDataComponents.SPELL_CONTAINER, container.withSpell(picked));

        if (!guard.level().isClientSide()) {
            GuardDebugManager.broadcast(guard,
                    "🎲 Picked weapon spell → " + picked,
                    ChatFormatting.AQUA);
        }
    }

    private static List<ResourceLocation> collectPoolSpells(ServerLevel world, String pool) {
        if (pool == null || pool.isBlank()) {
            return List.of();
        }

        ResourceLocation poolId = ResourceLocation.tryParse(pool);
        if (poolId == null) {
            return List.of();
        }

        Set<ResourceLocation> spells = new LinkedHashSet<>();
        for (ResourceLocation resolved : resolvePoolIds(poolId)) {
            for (Holder<Spell> entry : SpellRegistry.entries(world, resolved)) {
                entry.unwrapKey()
                        .map(ResourceKey::location)
                        .filter(id -> !IgnoredSpells.contains(id))
                        .ifPresent(spells::add);
            }
        }
        return new ArrayList<>(spells);
    }

    private static List<ResourceLocation> resolvePoolIds(ResourceLocation poolId) {
        LinkedHashSet<ResourceLocation> ids = new LinkedHashSet<>();
        ids.add(poolId);
        if (!poolId.getPath().contains("/")) {
            ids.add(ResourceLocation.fromNamespaceAndPath(poolId.getNamespace(), "spell_scroll/" + poolId.getPath()));
        } else if (poolId.getPath().startsWith("spell_scroll/")) {
            ids.add(ResourceLocation.fromNamespaceAndPath(poolId.getNamespace(), poolId.getPath().substring("spell_scroll/".length())));
        }
        return List.copyOf(ids);
    }

    private static boolean shouldResolve(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof ScrollItem) {
            return false;
        }
        return !stack.is(SpellEngineItemTags.SPELL_BOOK);
    }
}
