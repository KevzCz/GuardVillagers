package dev.sterner.guardvillagers.compat.irons;

import dev.architectury.registry.ReloadListenerRegistry;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import dev.sterner.guardvillagers.common.magic.GuardMagicBrain;
import dev.sterner.guardvillagers.common.magic.GuardMagicEngine;
import dev.sterner.guardvillagers.compat.irons.client.IronsGuardVisuals;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public final class IronsMagicEngine implements GuardMagicEngine {

    public static final String ID = "irons_spellbooks";
    private static final int SPELL_GOAL_PRIORITY = 2;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void init() {
        ReloadListenerRegistry.register(PackType.SERVER_DATA, IronsSpellRoles.INSTANCE, IronsSpellRoles.INSTANCE.getId());
    }

    @Override
    public void initClient() {
        IronsGuardVisuals.register();
    }

    @Override
    public GuardMagicBrain createBrain(GuardEntity guard) {
        return new IronsGuardBrain(guard);
    }

    @Override
    public void registerGoals(GuardEntity guard, GoalSelector goals) {
        goals.addGoal(SPELL_GOAL_PRIORITY, new IronsCastSpellGoal(guard));
    }

    @Override
    public void addAttributes(AttributeSupplier.Builder builder) {
        BuiltInRegistries.ATTRIBUTE.holders()
                .filter(holder -> holder.key().location().getNamespace().equals(GuardMagic.IRONS_SPELLBOOKS_MOD))
                .forEach(builder::add);
    }

    @Override
    public boolean canHoldInSpellSlot(ItemStack stack) {
        return ISpellContainer.isSpellContainer(stack);
    }

    @Override
    public boolean isKnownSpell(ServerLevel level, ResourceLocation spellId) {
        return SpellRegistry.REGISTRY.containsKey(spellId);
    }

    @Override
    public List<ResourceLocation> spellIds(ServerLevel level) {
        return SpellRegistry.REGISTRY.keySet().stream().toList();
    }

    @Override
    public Optional<Item> spellScrollItem() {
        return BuiltInRegistries.ITEM.getOptional(IronsIds.SCROLL);
    }
}
