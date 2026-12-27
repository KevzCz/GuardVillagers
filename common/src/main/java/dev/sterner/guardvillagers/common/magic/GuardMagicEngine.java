package dev.sterner.guardvillagers.common.magic;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public interface GuardMagicEngine {

    String id();

    void init();

    void initClient();

    GuardMagicBrain createBrain(GuardEntity guard);

    void registerGoals(GuardEntity guard, GoalSelector goals);

    void addAttributes(AttributeSupplier.Builder builder);

    boolean canHoldInSpellSlot(ItemStack stack);

    boolean isKnownSpell(ServerLevel level, ResourceLocation spellId);

    List<ResourceLocation> spellIds(ServerLevel level);

    Optional<Item> spellScrollItem();
}
