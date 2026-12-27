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

public final class NoMagicEngine implements GuardMagicEngine {

    public static final String ID = "none";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void init() {
    }

    @Override
    public void initClient() {
    }

    @Override
    public GuardMagicBrain createBrain(GuardEntity guard) {
        return NoMagicBrain.INSTANCE;
    }

    @Override
    public void registerGoals(GuardEntity guard, GoalSelector goals) {
    }

    @Override
    public void addAttributes(AttributeSupplier.Builder builder) {
    }

    @Override
    public boolean canHoldInSpellSlot(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isKnownSpell(ServerLevel level, ResourceLocation spellId) {
        return false;
    }

    @Override
    public List<ResourceLocation> spellIds(ServerLevel level) {
        return List.of();
    }

    @Override
    public Optional<Item> spellScrollItem() {
        return Optional.empty();
    }
}
