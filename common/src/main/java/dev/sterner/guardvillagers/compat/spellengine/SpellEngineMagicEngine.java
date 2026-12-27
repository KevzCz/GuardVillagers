package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.goal.GuardCastSpellGoal;
import dev.sterner.guardvillagers.common.entity.goal.GuardSpellbladeGoal;
import dev.sterner.guardvillagers.common.entity.goal.GuardSupportCasterGoal;
import dev.sterner.guardvillagers.common.entity.goal.spell.GuardMeleeSpellCastGoal;
import dev.sterner.guardvillagers.common.magic.GuardMagicBrain;
import dev.sterner.guardvillagers.common.magic.GuardMagicEngine;
import dev.sterner.guardvillagers.compat.spellengine.client.SpellEngineGuardClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.event.CombatEvents;
import net.spell_engine.api.spell.SpellDataComponents;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.api.tags.SpellEngineItemTags;
import net.spell_engine.item.ScrollItem;
import net.spell_power.api.SpellSchools;

import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

public final class SpellEngineMagicEngine implements GuardMagicEngine {

    public static final String ID = "spell_engine";
    private static final int SPELL_GOAL_PRIORITY = 2;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void init() {
        CombatEvents.ENTITY_DAMAGE_INCOMING.register(args -> onAttacked(args.entity(), args.source(),
                (guard, attacker) -> GuardTriggerEvent.damageIncoming(guard, args.source(), attacker, args.amount())));
        CombatEvents.ENTITY_DAMAGE_TAKEN.register(args -> onAttacked(args.entity(), args.source(),
                (guard, attacker) -> GuardTriggerEvent.damageTaken(guard, args.source(), attacker, args.amount())));
        CombatEvents.ENTITY_SHIELD_BLOCK.register(args -> onAttacked(args.entity(), args.source(),
                (guard, attacker) -> GuardTriggerEvent.shieldBlock(guard, args.source(), attacker, args.amount())));
    }

    private static void onAttacked(LivingEntity entity, DamageSource source,
                                   BiFunction<GuardEntity, Entity, GuardTriggerEvent> event) {
        Entity attacker = source.getEntity();
        if (entity instanceof GuardEntity guard && attacker != null) {
            SpellEngineGuards.fire(guard, () -> event.apply(guard, attacker));
        }
    }

    @Override
    public void initClient() {
        SpellEngineGuardClient.init();
    }

    @Override
    public GuardMagicBrain createBrain(GuardEntity guard) {
        return new SpellEngineGuardBrain(guard);
    }

    @Override
    public void registerGoals(GuardEntity guard, GoalSelector goals) {
        goals.addGoal(SPELL_GOAL_PRIORITY, new GuardSpellbladeGoal(guard));
        goals.addGoal(SPELL_GOAL_PRIORITY, new GuardMeleeSpellCastGoal(guard));
        goals.addGoal(SPELL_GOAL_PRIORITY, new GuardSupportCasterGoal(guard));
        goals.addGoal(SPELL_GOAL_PRIORITY, new GuardCastSpellGoal(guard));
    }

    @Override
    public void addAttributes(AttributeSupplier.Builder builder) {
        for (var school : SpellSchools.all()) {
            if (school.attributeEntry != null) {
                builder.add(school.attributeEntry);
            }
        }
    }

    @Override
    public boolean canHoldInSpellSlot(ItemStack stack) {
        if (stack.is(SpellEngineItemTags.SPELL_BOOK)) {
            return true;
        }
        SpellContainer container = stack.get(SpellDataComponents.SPELL_CONTAINER);
        return container != null && !container.spell_ids().isEmpty();
    }

    @Override
    public boolean isKnownSpell(ServerLevel level, ResourceLocation spellId) {
        return SpellRegistry.from(level).getHolder(spellId).isPresent();
    }

    @Override
    public List<ResourceLocation> spellIds(ServerLevel level) {
        return SpellRegistry.from(level).keySet().stream().toList();
    }

    @Override
    public Optional<Item> spellScrollItem() {
        return BuiltInRegistries.ITEM.getOptional(ScrollItem.ID);
    }
}
