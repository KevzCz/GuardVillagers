package dev.sterner.guardvillagers.common.entity;

import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import dev.sterner.guardvillagers.common.ai.GuardWeaponArchetype;
import dev.sterner.guardvillagers.common.debug.*;
import dev.sterner.guardvillagers.common.magic.IgnoredSpells;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.spell_engine.api.item.set.*;
import net.spell_engine.api.item.weapon.StaffItem;
import net.spell_engine.api.spell.*;
import net.spell_engine.api.spell.container.*;
import net.spell_engine.api.spell.registry.*;
import net.spell_engine.api.tags.*;
import net.spell_engine.item.*;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.target.SpellIntents;
import net.spell_engine.internals.target.SpellTarget;
import net.spell_engine.utils.PatternMatching;
import net.spell_power.api.*;

import java.util.*;
import java.util.function.Predicate;

public class GuardSpellManager {
    private static final float WEAPON_ABILITY_REACH = 3.5F;
    private static final float DEFAULT_CAST_RANGE = 16.0F;
    private static final float CAST_RANGE_PADDING = 1.5F;

    private final GuardEntity guard;

    private final List<CategorizedSpell> activeSpells = new ArrayList<>();
    private final List<CategorizedSpell> passiveSpells = new ArrayList<>();
    private final EnumMap<SpellCategory, List<CategorizedSpell>> activeByCategory = new EnumMap<>(SpellCategory.class);
    private final EnumMap<SpellCategory, List<CategorizedSpell>> passiveByCategory = new EnumMap<>(SpellCategory.class);
    private final Set<ResourceLocation> knownSpellIds = new HashSet<>();
    private List<CategorizedSpell> cachedMeleeOnHitSpells = List.of();

    private ItemStack lastMainhand = ItemStack.EMPTY;
    private ItemStack lastOffhand = ItemStack.EMPTY;
    private ItemStack lastSpellSlot = ItemStack.EMPTY;
    private ItemStack lastHead = ItemStack.EMPTY;
    private ItemStack lastChest = ItemStack.EMPTY;
    private ItemStack lastLegs = ItemStack.EMPTY;
    private ItemStack lastFeet = ItemStack.EMPTY;
    private String lastLoadoutHash = "";

    private final List<Holder<Spell>> modifierSpells = new ArrayList<>();
    private final Map<ResourceLocation, List<Spell.Modifier>> modifiersBySpell = new HashMap<>();
    private final List<ItemAttributeModifiers> activeSetAttributes = new ArrayList<>();

    public enum SpellCategory {
        MELEE,
        RANGED_BOW,
        PROJECTILE,
        AREA,
        HEALING,
        SUPPORT,
        PASSIVE_DAMAGE,
        PASSIVE_DEFENSE
    }

    public record CategorizedSpell(
            ResourceLocation spellId,
            Holder<Spell> entry,
            SpellCategory category,
            boolean isPassive,
            ItemSource source
    ) {}

    public enum ItemSource {
        MAINHAND,
        OFFHAND,
        SPELL_SLOT,
        ARMOR,
        EQUIPMENT_SET,
        GRANTED
    }

    public GuardSpellManager(GuardEntity guard) {
        this.guard = guard;
    }

    public void refresh() {
        if (!guard.level().isClientSide()) {
            GuardSpellChoiceResolver.resolveForGuard(guard);
        }

        ItemStack mainhand = guard.getMainHandItem();
        ItemStack offhand = guard.getOffhandItem();
        ItemStack spellSlot = guard.getSpellSlotStack();
        ItemStack head = guard.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack chest = guard.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack legs = guard.getItemBySlot(EquipmentSlot.LEGS);
        ItemStack feet = guard.getItemBySlot(EquipmentSlot.FEET);

        String loadoutHash = computeLoadoutHash(mainhand, offhand, spellSlot, head, chest, legs, feet)
                + computeGrantedHash()
                + IgnoredSpells.fingerprint();
        boolean loadoutChanged = !loadoutHash.equals(lastLoadoutHash);

        if (!loadoutChanged) {
            return;
        }

        boolean mainhandChanged = !areItemsEqualIgnoringDurability(lastMainhand, mainhand);
        boolean offhandChanged = !areItemsEqualIgnoringDurability(lastOffhand, offhand);
        boolean spellSlotChanged = !areItemsEqualIgnoringDurability(lastSpellSlot, spellSlot);
        boolean headChanged = !areItemsEqualIgnoringDurability(lastHead, head);
        boolean chestChanged = !areItemsEqualIgnoringDurability(lastChest, chest);
        boolean legsChanged = !areItemsEqualIgnoringDurability(lastLegs, legs);
        boolean feetChanged = !areItemsEqualIgnoringDurability(lastFeet, feet);

        activeSpells.clear();
        passiveSpells.clear();
        activeByCategory.clear();
        passiveByCategory.clear();
        knownSpellIds.clear();
        cachedMeleeOnHitSpells = List.of();
        modifierSpells.clear();
        modifiersBySpell.clear();
        removeSetAttributeModifiers();
        activeSetAttributes.clear();

        if (!mainhand.isEmpty()) {
            categorizeSpellsFromItem(mainhand, ItemSource.MAINHAND);
        }

        if (!offhand.isEmpty() && isSpellItem(offhand)) {
            categorizeSpellsFromItem(offhand, ItemSource.OFFHAND);
        }

        if (!spellSlot.isEmpty() && isSpellItem(spellSlot)) {
            categorizeSpellsFromItem(spellSlot, ItemSource.SPELL_SLOT);
        }

        for (ItemStack armorStack : List.of(head, chest, legs, feet)) {
            if (!armorStack.isEmpty() && isSpellItem(armorStack)) {
                categorizeSpellsFromItem(armorStack, ItemSource.ARMOR);
            }
        }

        collectEquipmentSetSpells(mainhand, offhand, spellSlot, head, chest, legs, feet);
        categorizeGrantedSpells();
        applySetAttributeModifiers();

        lastMainhand = mainhand.copy();
        lastOffhand = offhand.copy();
        lastSpellSlot = spellSlot.copy();
        lastHead = head.copy();
        lastChest = chest.copy();
        lastLegs = legs.copy();
        lastFeet = feet.copy();
        lastLoadoutHash = loadoutHash;

        rebuildCategoryIndex();

        if (!guard.level().isClientSide() && (mainhandChanged || offhandChanged || spellSlotChanged
                || headChanged || chestChanged || legsChanged || feetChanged)) {
            debugPrintSpells();
        }

        interruptCastIfSpellRemoved();
    }

    private void rebuildCategoryIndex() {
        for (CategorizedSpell s : activeSpells) {
            activeByCategory.computeIfAbsent(s.category(), k -> new ArrayList<>()).add(s);
            knownSpellIds.add(s.spellId());
        }
        for (CategorizedSpell s : passiveSpells) {
            passiveByCategory.computeIfAbsent(s.category(), k -> new ArrayList<>()).add(s);
            knownSpellIds.add(s.spellId());
        }
        cachedMeleeOnHitSpells = getSpells(SpellCategory.MELEE).stream()
                .filter(s -> isOnHitMeleeSpell(s.entry().value()))
                .toList();
    }

    private void interruptCastIfSpellRemoved() {
        if (guard.level().isClientSide() || !guard.isSpellCastBusy()) {
            return;
        }
        if (activeSpells.isEmpty()) {
            guard.interruptSpellCast();
            return;
        }
        var process = SpellEngineGuards.of(guard).getSpellCastProcess();
        if (process != null && !knowsSpell(process.id())) {
            guard.interruptSpellCast();
        }
    }

    public boolean knowsSpell(ResourceLocation spellId) {
        return spellId != null && knownSpellIds.contains(spellId);
    }

    private boolean areItemsEqualIgnoringDurability(ItemStack a, ItemStack b) {
        if (a.isEmpty() && b.isEmpty()) {
            return true;
        }
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        if (!a.is(b.getItem())) {
            return false;
        }
        if (a.getCount() != b.getCount()) {
            return false;
        }
        return spellContainerFingerprint(a).equals(spellContainerFingerprint(b));
    }

    private static String computeLoadoutHash(
            ItemStack mainhand,
            ItemStack offhand,
            ItemStack spellSlot,
            ItemStack head,
            ItemStack chest,
            ItemStack legs,
            ItemStack feet
    ) {
        StringBuilder sb = new StringBuilder(128);
        appendStackLoadout(sb, "main", mainhand);
        appendStackLoadout(sb, "off", offhand);
        appendStackLoadout(sb, "slot", spellSlot);
        appendStackLoadout(sb, "head", head);
        appendStackLoadout(sb, "chest", chest);
        appendStackLoadout(sb, "legs", legs);
        appendStackLoadout(sb, "feet", feet);
        return sb.toString();
    }

    private String computeGrantedHash() {
        List<GrantedSpell> granted = guard.getGrantedSpells();
        if (granted.isEmpty()) {
            return "granted=none;";
        }
        StringBuilder sb = new StringBuilder(32).append("granted=");
        for (GrantedSpell entry : granted) {
            sb.append(entry.spellId());
            if (entry.passiveOnly()) {
                sb.append("!p");
            }
            sb.append(',');
        }
        return sb.append(';').toString();
    }

    private void categorizeGrantedSpells() {
        for (GrantedSpell granted : guard.getGrantedSpells()) {
            Optional<Holder.Reference<Spell>> optEntry =
                    SpellRegistry.from(guard.level()).getHolder(granted.spellId());
            if (optEntry.isEmpty()) {
                if (!guard.level().isClientSide()) {
                    GuardDebugManager.broadcast(guard,
                            "❌ Granted spell not found in registry: " + granted.spellId(),
                            ChatFormatting.RED);
                }
                continue;
            }
            Holder<Spell> entry = optEntry.get();
            categorizeSpell(granted.spellId(), entry, entry.value(), ItemSource.GRANTED, granted.passiveOnly());
        }
    }

    private static void appendStackLoadout(StringBuilder sb, String label, ItemStack stack) {
        sb.append(label).append('=');
        if (stack.isEmpty()) {
            sb.append("empty;");
            return;
        }
        sb.append(BuiltInRegistries.ITEM.getKey(stack.getItem())).append(':');
        sb.append(spellContainerFingerprint(stack)).append(';');
    }

    private static String spellContainerFingerprint(ItemStack stack) {
        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        if (container == null || container.spell_ids().isEmpty()) {
            return "none";
        }
        return String.join(",", container.spell_ids());
    }

    private boolean isSpellItem(ItemStack stack) {
        if (stack.is(SpellEngineItemTags.SPELL_BOOK) || stack.getItem() instanceof ScrollItem) {
            return true;
        }
        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        return container != null && !container.spell_ids().isEmpty();
    }

    private void categorizeSpellsFromItem(ItemStack stack, ItemSource source) {
        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        categorizeSpellsFromContainer(container, source, stack.getItem().getDescription().getString());
    }

    private void categorizeSpellsFromContainer(SpellContainer container, ItemSource source, String displayName) {
        if (container == null || container.spell_ids().isEmpty()) {
            if (!guard.level().isClientSide()) {
                GuardDebugManager.broadcast(guard,
                        "⚠ No spells found in: " + displayName,
                        ChatFormatting.RED);
            }
            return;
        }

        if (!guard.level().isClientSide()) {
            GuardDebugManager.broadcast(guard,
                    "📖 Found " + container.spell_ids().size() + " spells in " + displayName,
                    ChatFormatting.GREEN);
        }

        for (String spellIdString : container.spell_ids()) {
            ResourceLocation spellId = ResourceLocation.tryParse(spellIdString);
            if (spellId == null) {
                if (!guard.level().isClientSide()) {
                    GuardDebugManager.broadcast(guard,
                            "❌ Invalid spell ID: " + spellIdString,
                            ChatFormatting.RED);
                }
                continue;
            }

            Optional<Holder.Reference<Spell>> optEntry =
                    SpellRegistry.from(guard.level()).getHolder(spellId);

            if (optEntry.isEmpty()) {
                if (!guard.level().isClientSide()) {
                    GuardDebugManager.broadcast(guard,
                            "❌ Spell not found in registry: " + spellId,
                            ChatFormatting.RED);
                }
                continue;
            }

            Holder<Spell> entry = optEntry.get();
            Spell spell = entry.value();

            if (!guard.level().isClientSide()) {
                String deliverType = spell.deliver != null ? spell.deliver.type.name() : "NONE";
                String targetType = spell.target != null ? spell.target.type.name() : "NONE";
                GuardDebugManager.broadcast(guard,
                        "🔍 Processing: " + spellId.getPath() + " | Deliver: " + deliverType + " | Target: " + targetType,
                        ChatFormatting.GRAY);
            }

            categorizeSpell(spellId, entry, spell, source);
        }
    }

    private void collectEquipmentSetSpells(ItemStack mainhand, ItemStack offhand, ItemStack spellSlot,
                                           ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        List<EquipmentSet.SourcedItemStack> sourcedStacks = new ArrayList<>();
        if (!head.isEmpty())      sourcedStacks.add(new EquipmentSet.SourcedItemStack(head,     "head"));
        if (!chest.isEmpty())     sourcedStacks.add(new EquipmentSet.SourcedItemStack(chest,    "chest"));
        if (!legs.isEmpty())      sourcedStacks.add(new EquipmentSet.SourcedItemStack(legs,     "legs"));
        if (!feet.isEmpty())      sourcedStacks.add(new EquipmentSet.SourcedItemStack(feet,     "feet"));
        if (!mainhand.isEmpty())  sourcedStacks.add(new EquipmentSet.SourcedItemStack(mainhand, "mainhand"));
        if (!offhand.isEmpty())   sourcedStacks.add(new EquipmentSet.SourcedItemStack(offhand,  "offhand"));
        if (!spellSlot.isEmpty()) sourcedStacks.add(new EquipmentSet.SourcedItemStack(spellSlot,"spell_slot"));

        if (sourcedStacks.isEmpty()) return;

        List<EquipmentSet.Result> results = EquipmentSet.collectFrom(sourcedStacks, guard.level());

        for (EquipmentSet.Result result : results) {
            EquipmentSet.Definition definition = result.set().value();
            int pieceCount = result.items().size();

            for (EquipmentSet.Bonus bonus : definition.bonuses()) {
                if (pieceCount >= bonus.requiredPieceCount()) {
                    bonus.getSpells().ifPresent(container -> {
                        if (container.spell_ids() != null && !container.spell_ids().isEmpty()) {
                            String setLabel = "Set: " + definition.name()
                                    + " (" + pieceCount + "/" + bonus.requiredPieceCount() + ")";
                            categorizeSpellsFromContainer(container, ItemSource.EQUIPMENT_SET, setLabel);
                        }
                    });
                    bonus.getAttributes().ifPresent(attrComponent -> {
                        activeSetAttributes.add(attrComponent);
                    });
                }
            }
        }
    }

    private void removeSetAttributeModifiers() {
        if (guard.level().isClientSide()) return;
        for (ItemAttributeModifiers component : activeSetAttributes) {
            for (var entry : component.modifiers()) {
                var instance = guard.getAttribute(entry.attribute());
                if (instance != null) {
                    instance.removeModifier(entry.modifier().id());
                }
            }
        }
    }

    private void applySetAttributeModifiers() {
        if (guard.level().isClientSide()) return;
        for (ItemAttributeModifiers component : activeSetAttributes) {
            for (var entry : component.modifiers()) {
                var instance = guard.getAttribute(entry.attribute());
                if (instance != null) {
                    instance.removeModifier(entry.modifier().id());
                    instance.addTransientModifier(entry.modifier());
                }
            }
        }
    }

    public boolean mainhandHasSpells() {
        ItemStack mainhand = guard.getMainHandItem();
        if (mainhand.isEmpty()) return false;

        SpellContainer container = SpellContainerHelper.containerFromItemStack(mainhand);
        return container != null && !container.spell_ids().isEmpty();
    }

    public static boolean isValidSpellSource(ItemStack stack) {
        if (stack.isEmpty()) return false;

        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        return container != null && !container.spell_ids().isEmpty();
    }

    public boolean canUseFromSpellSlot(Spell spell) {
        if (spell.type == Spell.Type.MODIFIER) {
            return false;
        }
        Set<SpellCategory> categories = filterCategoriesBySource(spell, determineCategories(spell), ItemSource.SPELL_SLOT);
        boolean keepsAllCategories = spell.type == Spell.Type.PASSIVE
                || (spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.STASH_EFFECT && isMeleeArchetype(spell));
        if (!keepsAllCategories) {
            categories = GuardWeaponArchetype.filterActiveCategories(GuardWeaponArchetype.resolve(guard.getMainHandItem()), categories);
        }
        return !categories.isEmpty();
    }

    private void categorizeSpell(ResourceLocation id, Holder<Spell> entry, Spell spell, ItemSource source) {
        categorizeSpell(id, entry, spell, source, false);
    }

    private void categorizeSpell(ResourceLocation id, Holder<Spell> entry, Spell spell, ItemSource source,
                                 boolean forcePassive) {
        if (IgnoredSpells.contains(id)) {
            if (!guard.level().isClientSide()) {
                GuardDebugManager.broadcast(guard,
                        "  → Ignored by config: " + id,
                        ChatFormatting.GRAY);
            }
            return;
        }
        if (spell.type == Spell.Type.MODIFIER) {
            if (!modifierSpells.contains(entry)) {
                modifierSpells.add(entry);
            }
            if (!guard.level().isClientSide()) {
                GuardDebugManager.broadcast(guard,
                        "  → Modifier spell registered: " + id.getPath(),
                        ChatFormatting.GRAY);
            }
            return;
        }

        Set<SpellCategory> categories = determineCategories(spell);

        if (!guard.level().isClientSide()) {
            GuardDebugManager.broadcast(guard,
                    "  → Initial categories for " + id.getPath() + ": " + categories,
                    ChatFormatting.GRAY);
        }

        boolean isPassive = forcePassive || spell.type == Spell.Type.PASSIVE;

        if (!isPassive) {
            categories = filterCategoriesBySource(spell, categories, source);
            boolean skipArchetypeFilter = spell.deliver != null
                    && spell.deliver.type == Spell.Delivery.Type.STASH_EFFECT
                    && isMeleeArchetype(spell);
            if (!skipArchetypeFilter) {
                categories = GuardWeaponArchetype.filterActiveCategories(
                        GuardWeaponArchetype.resolve(guard.getMainHandItem()),
                        categories);
            }
        }

        if (!guard.level().isClientSide()) {
            GuardDebugManager.broadcast(guard,
                    "  → Filtered categories for " + id.getPath() + ": " + categories,
                    ChatFormatting.GRAY);
        }

        if (categories.isEmpty()) {
            if (!guard.level().isClientSide()) {
                GuardDebugManager.broadcast(guard,
                        "  ⚠ No categories assigned to " + id.getPath() + "!",
                        ChatFormatting.YELLOW);
            }
            return;
        }

        for (SpellCategory cat : categories) {
            List<CategorizedSpell> target = isPassive ? passiveSpells : activeSpells;
            if (containsSpellInCategory(target, id, cat)) {
                continue;
            }
            target.add(new CategorizedSpell(id, entry, cat, isPassive, source));
        }
    }

    private static boolean containsSpellInCategory(List<CategorizedSpell> spells, ResourceLocation id, SpellCategory category) {
        for (CategorizedSpell existing : spells) {
            if (existing.category() == category && existing.spellId().equals(id)) {
                return true;
            }
        }
        return false;
    }

    private Set<SpellCategory> determineCategories(Spell spell) {
        Set<SpellCategory> categories = EnumSet.noneOf(SpellCategory.class);

        if (spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.STASH_EFFECT) {
            categories.add(SpellCategory.SUPPORT);
            if (spell.school != null && spell.school.archetype == SpellSchool.Archetype.ARCHERY) {
                categories.add(SpellCategory.RANGED_BOW);
            }
            if (hasHealingImpact(spell)) {
                categories.add(SpellCategory.HEALING);
            }
            return categories;
        }

        if (spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.AFFECT_ARROW) {

            categories.add(SpellCategory.RANGED_BOW);
            categories.add(SpellCategory.SUPPORT);
            return categories;
        }

        if (spell.target != null) {
            switch (spell.target.type) {
                case AREA -> {
                    categories.add(SpellCategory.AREA);
                    if (hasHealingImpact(spell)) {
                        categories.add(SpellCategory.HEALING);
                    }
                    if (isMeleeArchetype(spell)) {
                        categories.add(SpellCategory.MELEE);
                    }
                    if (hasStatusEffectImpact(spell) || hasSupportImpact(spell)) {
                        categories.add(SpellCategory.SUPPORT);
                    }
                }
                case AIM -> categories.add(SpellCategory.PROJECTILE);
                case BEAM -> categories.add(SpellCategory.PROJECTILE);
                default -> {}
            }
        }

        if (spell.deliver == null && hasDamageImpact(spell)) {
            if (spell.target != null && spell.target.type == Spell.Target.Type.AREA) {
                categories.add(SpellCategory.AREA);
            } else if (spell.target != null && spell.target.type == Spell.Target.Type.AIM) {
                categories.add(SpellCategory.PROJECTILE);
            }
        }

        SpellSchool school = spell.school;

        if (school != null) {
            switch (school.archetype) {
                case ARCHERY -> {
                    categories.add(SpellCategory.RANGED_BOW);

                    if (spell.deliver != null) {
                        switch (spell.deliver.type) {
                            case METEOR -> categories.add(SpellCategory.AREA);
                            case PROJECTILE, SHOOT_ARROW -> categories.add(SpellCategory.PROJECTILE);
                            case CLOUD -> categories.add(SpellCategory.AREA);
                            case CUSTOM -> categories.add(SpellCategory.PROJECTILE);
                            case AFFECT_ARROW -> categories.add(SpellCategory.SUPPORT);
                            default -> {}
                        }
                    }
                }
                case MAGIC -> {
                    if (spell.deliver != null) {
                        switch (spell.deliver.type) {
                            case PROJECTILE -> categories.add(SpellCategory.PROJECTILE);
                            case SHOOT_ARROW -> {
                                categories.add(SpellCategory.PROJECTILE);
                                categories.add(SpellCategory.RANGED_BOW);
                            }
                            case AFFECT_ARROW -> {
                                categories.add(SpellCategory.RANGED_BOW);
                                categories.add(SpellCategory.SUPPORT);
                            }
                            case METEOR, CLOUD -> categories.add(SpellCategory.AREA);
                            case CUSTOM -> {
                                if (spell.type != Spell.Type.PASSIVE) {
                                    categories.add(SpellCategory.PROJECTILE);
                                }
                            }
                            case DIRECT -> {
                                if (spell.target != null && spell.target.type == Spell.Target.Type.AIM) {
                                    categories.add(SpellCategory.PROJECTILE);
                                } else if (spell.target != null && spell.target.type == Spell.Target.Type.FROM_TRIGGER) {
                                    categories.add(SpellCategory.SUPPORT);
                                } else if (spell.target != null && spell.target.type == Spell.Target.Type.CASTER) {
                                    categories.add(SpellCategory.SUPPORT);
                                }
                            }
                            default -> {}
                        }
                    } else {
                        if (hasSupportImpact(spell) || appliesStatusEffectToCaster(spell) || hasSummonImpact(spell)) {
                            categories.add(SpellCategory.SUPPORT);
                        }
                    }
                }
                case MELEE -> {
                    categories.add(SpellCategory.MELEE);

                    if (spell.deliver != null) {
                        switch (spell.deliver.type) {
                            case CLOUD, METEOR -> categories.add(SpellCategory.AREA);
                            case PROJECTILE -> categories.add(SpellCategory.PROJECTILE);
                            case SHOOT_ARROW -> {
                                categories.add(SpellCategory.PROJECTILE);
                                categories.add(SpellCategory.RANGED_BOW);
                            }
                            case AFFECT_ARROW -> {
                                categories.add(SpellCategory.RANGED_BOW);
                                categories.add(SpellCategory.SUPPORT);
                            }
                            case MELEE -> categories.add(SpellCategory.MELEE);
                            case CUSTOM -> {
                                if (spell.type != Spell.Type.PASSIVE) {
                                    categories.add(SpellCategory.PROJECTILE);
                                }
                            }
                            case DIRECT -> {
                                if (spell.target != null && spell.target.type == Spell.Target.Type.FROM_TRIGGER) {
                                    categories.add(SpellCategory.SUPPORT);
                                }
                            }
                            default -> {}
                        }
                    }

                    if (spell.target != null && spell.target.type == Spell.Target.Type.BEAM) {
                        categories.add(SpellCategory.PROJECTILE);
                    }
                }
                default -> {}
            }
        }

        if (hasHealingImpact(spell)) {
            categories.add(SpellCategory.HEALING);
        }

        if (hasSupportImpact(spell)) {
            categories.add(SpellCategory.SUPPORT);
        }

        if (hasHelpfulStatusEffectImpact(spell) && !hasDamageImpact(spell)) {
            categories.add(SpellCategory.SUPPORT);
        }

        if (hasSummonImpact(spell)) {
            categories.add(SpellCategory.SUPPORT);
        }

        if (appliesStatusEffectToCaster(spell)) {
            categories.add(SpellCategory.SUPPORT);
        }

        if (spell.type == Spell.Type.PASSIVE && spell.passive != null) {
            for (Spell.Trigger trigger : spell.passive.triggers) {
                switch (trigger.type) {
                    case MELEE_IMPACT -> {
                        categories.add(SpellCategory.PASSIVE_DAMAGE);
                        categories.add(SpellCategory.MELEE);
                    }
                    case DAMAGE_TAKEN, SHIELD_BLOCK -> categories.add(SpellCategory.PASSIVE_DEFENSE);
                    case ARROW_SHOT, ARROW_IMPACT -> categories.add(SpellCategory.RANGED_BOW);
                    case SPELL_CAST -> categories.add(SpellCategory.PROJECTILE);
                    case SPELL_IMPACT_ANY, SPELL_IMPACT_SPECIFIC -> {
                        categories.add(SpellCategory.PASSIVE_DAMAGE);
                        if (spell.target != null && spell.target.type == Spell.Target.Type.AREA) {
                            categories.add(SpellCategory.AREA);
                        }
                    }
                    case SPELL_AREA_IMPACT -> categories.add(SpellCategory.PASSIVE_DAMAGE);
                    case EVASION, ROLL, EFFECT_TICK -> categories.add(SpellCategory.PASSIVE_DEFENSE);
                }
            }
        }

        if (spell.secondary_archetype != null) {
            switch (spell.secondary_archetype) {
                case ARCHERY -> {
                    categories.add(SpellCategory.RANGED_BOW);
                    if (spell.deliver != null && (spell.deliver.type == Spell.Delivery.Type.AFFECT_ARROW
                            || spell.deliver.type == Spell.Delivery.Type.STASH_EFFECT)) {
                        categories.add(SpellCategory.SUPPORT);
                    }
                }
                case MELEE -> categories.add(SpellCategory.MELEE);
                case MAGIC -> {
                    if (spell.deliver != null) {
                        switch (spell.deliver.type) {
                            case PROJECTILE, SHOOT_ARROW -> categories.add(SpellCategory.PROJECTILE);
                            case METEOR, CLOUD -> categories.add(SpellCategory.AREA);
                            default -> {}
                        }
                    }
                }
                case ANY -> {

                    if (categories.isEmpty()) {
                        categories.add(SpellCategory.SUPPORT);
                    }
                }
            }
        }

        if (isMeleeArchetype(spell)) {
            categories.add(SpellCategory.MELEE);
        }
        if (isArcheryArchetype(spell)) {
            categories.add(SpellCategory.RANGED_BOW);
        }
        if (isMagicArchetype(spell) && spell.deliver != null && spell.deliver.type != null) {
            switch (spell.deliver.type) {
                case PROJECTILE, SHOOT_ARROW -> categories.add(SpellCategory.PROJECTILE);
                case METEOR, CLOUD -> categories.add(SpellCategory.AREA);
                case MELEE -> categories.add(SpellCategory.MELEE);
                case DIRECT, CUSTOM, STASH_EFFECT -> categories.add(SpellCategory.SUPPORT);
                default -> {}
            }
        }

        if (categories.isEmpty() && spell.type == Spell.Type.ACTIVE && isMagicArchetype(spell)) {
            categories.add(SpellCategory.SUPPORT);
        }

        return categories;
    }

    private static boolean appliesStatusEffectToCaster(Spell spell) {
        if (spell.impacts == null) return false;

        for (Spell.Impact impact : spell.impacts) {
            if (impact.action == null) continue;

            if (impact.action.type == Spell.Impact.Action.Type.STATUS_EFFECT) {
                if (impact.action.apply_to_caster) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasHelpfulStatusEffectImpact(Spell spell) {
        if (spell.impacts == null) {
            return false;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action != null
                    && impact.action.type == Spell.Impact.Action.Type.STATUS_EFFECT
                    && SpellIntents.impactIntent(impact.action) == SpellTarget.Intent.HELPFUL) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasHealingImpact(Spell spell) {
        if (spell.impacts == null) return false;

        for (Spell.Impact impact : spell.impacts) {
            if (impact.action != null && impact.action.type == Spell.Impact.Action.Type.HEAL) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasSupportImpact(Spell spell) {
        if (spell.impacts == null) return false;

        for (Spell.Impact impact : spell.impacts) {
            if (impact.action == null) continue;

            if (impact.action.type == Spell.Impact.Action.Type.STATUS_EFFECT) {
                if (impact.action.status_effect != null) {
                    String effectId = impact.action.status_effect.effect_id;
                    if (effectId != null && (effectId.contains("barrier") || effectId.contains("shield") || effectId.contains("pact"))) {
                        return true;
                    }
                }
            }

            if (impact.action.type == Spell.Impact.Action.Type.SPAWN) {
                if (impact.action.spawns != null) {
                    for (Spell.Impact.Action.Spawn spawn : impact.action.spawns) {
                        if (spawn.entity_type_id != null && spawn.entity_type_id.contains("barrier")) {
                            return true;
                        }
                    }
                }
            }

            if (impact.action.type == Spell.Impact.Action.Type.SUMMON) {
                if (impact.action.summon != null && impact.action.summon.entity_type_id != null
                        && impact.action.summon.entity_type_id.contains("barrier")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasSummonImpact(Spell spell) {
        if (spell.impacts == null) {
            return false;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action != null
                    && (impact.action.type == Spell.Impact.Action.Type.SPAWN
                    || impact.action.type == Spell.Impact.Action.Type.SUMMON)) {
                return true;
            }
        }
        return false;
    }

    public void debugPrintSpells() {
        GuardDebugManager.broadcast(guard, "=== Spell Manager Debug ===", ChatFormatting.AQUA);

        ItemStack mainhand = guard.getMainHandItem();
        ItemStack spellSlot = guard.getSpellSlotStack();

        GuardDebugManager.broadcast(guard, "Mainhand: " + (mainhand.isEmpty() ? "Empty" : mainhand.getItem().getDescription().getString()), ChatFormatting.WHITE);
        GuardDebugManager.broadcast(guard, "Spell Slot: " + (spellSlot.isEmpty() ? "Empty" : spellSlot.getItem().getDescription().getString()), ChatFormatting.WHITE);

        GuardDebugManager.broadcast(guard, "--- Active Spells (" + activeSpells.size() + ") ---", ChatFormatting.YELLOW);
        for (CategorizedSpell spell : activeSpells) {
            String archetype = spell.entry().value().school != null
                    ? spell.entry().value().school.archetype.name()
                    : "UNKNOWN";
            GuardDebugManager.broadcast(guard,
                    spell.spellId() + " | Category: " + spell.category() + " | Archetype: " + archetype + " | Source: " + spell.source() + " | Tier: " + spell.entry().value().tier,
                    ChatFormatting.WHITE
            );
        }

        GuardDebugManager.broadcast(guard, "--- Passive Spells (" + passiveSpells.size() + ") ---", ChatFormatting.LIGHT_PURPLE);
        for (CategorizedSpell spell : passiveSpells) {
            String archetype = spell.entry().value().school != null
                    ? spell.entry().value().school.archetype.name()
                    : "UNKNOWN";
            GuardDebugManager.broadcast(guard,
                    spell.spellId() + " | Category: " + spell.category() + " | Archetype: " + archetype + " | Source: " + spell.source() + " | Tier: " + spell.entry().value().tier,
                    ChatFormatting.WHITE
            );
        }

        GuardDebugManager.broadcast(guard, "--- Modifier Spells (" + modifierSpells.size() + ") ---", ChatFormatting.GOLD);
        for (Holder<Spell> modEntry : modifierSpells) {
            GuardDebugManager.broadcast(guard,
                    modEntry.unwrapKey().get().location() + " | Modifiers: " + modEntry.value().modifiers.size(),
                    ChatFormatting.WHITE
            );
        }

        GuardDebugManager.broadcast(guard, "=====================================", ChatFormatting.AQUA);
    }

    public boolean hasProjectileSpells() {
        return hasSpells(SpellCategory.PROJECTILE) || hasSpells(SpellCategory.AREA);
    }

    public boolean hasArcherySpells() {
        return hasSpells(SpellCategory.RANGED_BOW);
    }

    public boolean hasMeleeSpells() {
        return hasSpells(SpellCategory.MELEE) || hasPassiveSpells(SpellCategory.PASSIVE_DAMAGE);
    }

    public boolean hasHealingSpells() {
        return hasSpells(SpellCategory.HEALING);
    }

    public boolean hasSupportSpells() {
        return hasSpells(SpellCategory.SUPPORT);
    }

    public boolean hasSupportBuffSpells() {
        return getBestCastableAllyBuffSong().isPresent()
                || activeSpells.stream().anyMatch(s ->
                s.category() == SpellCategory.SUPPORT && isSupportBuffSpell(s.entry().value()));
    }

    public Optional<CategorizedSpell> getBestCastableSupportBuffSpell() {
        Optional<CategorizedSpell> buff = getBestCastableAllyBuffSong();
        if (buff.isPresent()) {
            return buff;
        }
        return getBestSpell(SpellCategory.SUPPORT, s ->
                isSupportBuffSpell(s.entry().value()) && !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId()));
    }

    private boolean isSupportBuffSpell(Spell spell) {
        if (!isAllySupportOnlySpell(spell)) {
            return false;
        }
        if (hasHealingImpact(spell) && !hasSupportImpact(spell) && !hasStatusEffectImpact(spell)
                && !appliesStatusEffectToCaster(spell)) {
            return false;
        }
        return hasSupportImpact(spell)
                || hasStatusEffectImpact(spell)
                || appliesStatusEffectToCaster(spell)
                || hasSummonImpact(spell)
                || (spell.target != null && spell.target.type == Spell.Target.Type.CASTER)
                || (spell.target != null && spell.target.type == Spell.Target.Type.AREA && !hasHealingImpact(spell));
    }

    public static boolean isAllySupportOnlySpell(Spell spell) {
        if (hasDamageImpact(spell) || isPureDamageSpell(spell)) {
            return false;
        }
        return hasHealingImpact(spell)
                || hasSupportImpact(spell)
                || hasStatusEffectImpact(spell)
                || appliesStatusEffectToCaster(spell)
                || hasSummonImpact(spell);
    }

    public boolean isHoldingStaff() {
        ItemStack mainhand = guard.getMainHandItem();
        if (mainhand.isEmpty()) return false;
        return mainhand.getItem() instanceof net.spell_engine.api.item.weapon.StaffItem;
    }

    public boolean shouldUseProjectileCasting() {
        if (!hasMagicCastingSpells()) {
            return false;
        }
        return mainHandSupportsMagicCasting();
    }

    public boolean mainHandSupportsMagicCasting() {
        return GuardWeaponArchetype.usesMagicCasting(guard.getMainHandItem());
    }

    public boolean isMagicCastingWeapon() {
        ItemStack main = guard.getMainHandItem();
        if (main.isEmpty()) {
            return false;
        }
        SpellContainer container = SpellContainerHelper.containerFromItemStack(main);
        if (container != null && container.access() == SpellContainer.ContentType.MAGIC) {
            return true;
        }
        return GuardItemTags.isMagicCastingWeapon(main);
    }

    public boolean shouldUseMeleeWeaponCasting() {
        if (!GuardWeaponArchetype.usesMeleeCasting(guard.getMainHandItem())) {
            return false;
        }
        return hasActiveMeleeCastSpells();
    }

    public boolean hasCastablePhysicalMeleeSpell() {
        if (!shouldUseMeleeWeaponCasting()) {
            return false;
        }
        return getBestSpell(SpellCategory.MELEE, s ->
                !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                        && isCastableMeleeSpell(s.entry().value())
                        && !isOnHitMeleeSpell(s.entry().value())).isPresent();
    }

    public static boolean isCastableMeleeSpell(Spell spell) {
        return isMeleeArchetype(spell) || isMeleeDeliverSpell(spell) || isSelfContainedAbility(spell);
    }

    public static boolean isSelfContainedAbility(Spell spell) {
        return spell.type == Spell.Type.ACTIVE
                && spell.deliver.type == Spell.Delivery.Type.CUSTOM
                && spell.impacts.isEmpty();
    }

    private static boolean isWeaponAbility(Spell spell) {
        return isSelfContainedAbility(spell)
                && (spell.target.type == Spell.Target.Type.CASTER || spell.target.type == Spell.Target.Type.NONE);
    }

    private boolean hasActiveMeleeCastSpells() {
        return getBestCastableMeleeSelfBuff().isPresent()
                || activeSpells.stream().anyMatch(s ->
                        s.category() == SpellCategory.MELEE
                                && isCastableMeleeSpell(s.entry().value())
                                && !isOnHitMeleeSpell(s.entry().value()));
    }

    public boolean hasMagicCastingSpells() {
        return activeSpells.stream().anyMatch(s ->
                isMagicCastingCategory(s.category()) && isMagicCastingSpell(s.entry().value()));
    }

    public static boolean isMagicArchetype(Spell spell) {
        if (spell.school == null || spell.school.archetype == null) {
            return true;
        }
        return spell.school.archetype == SpellSchool.Archetype.MAGIC;
    }

    public static boolean isMagicCastingSpell(Spell spell) {
        if (isMeleeArchetype(spell)) {
            return false;
        }
        if (isArcheryArchetype(spell)) {
            return false;
        }
        if (spell.secondary_archetype != null && spell.secondary_archetype == Spell.ExtendedArchetype.ANY) {
            return true;
        }
        if (spell.school != null && spell.school.id != null) {
            String path = spell.school.id.getPath();
            if (path.contains("arcane") || path.contains("healing") || path.contains("soul")
                    || path.contains("fire") || path.contains("frost") || path.contains("lightning")
                    || path.contains("holy") || path.contains("nature") || path.contains("shadow")) {
                return true;
            }
        }
        return isMagicArchetype(spell);
    }

    public static boolean hasDamageImpact(Spell spell) {
        if (spell.impacts == null) {
            return false;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action != null && impact.action.type == Spell.Impact.Action.Type.DAMAGE) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasHostileSpellEffect(Spell spell) {
        if (hasDamageImpact(spell) || isSelfContainedAbility(spell)) {
            return true;
        }
        if (spell.impacts == null) {
            return false;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action == null) {
                continue;
            }
            if (impact.action.type == Spell.Impact.Action.Type.STATUS_EFFECT && !impact.action.apply_to_caster
                    && SpellIntents.impactIntent(impact.action) == SpellTarget.Intent.HARMFUL) {
                return true;
            }
            if (impact.action.type == Spell.Impact.Action.Type.CUSTOM
                    && impact.action.custom != null
                    && impact.action.custom.intent == SpellTarget.Intent.HARMFUL) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMeleeDeliverSpell(Spell spell) {
        return spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.MELEE;
    }

    private static boolean hasStatusEffectImpact(Spell spell) {
        if (spell.impacts == null) {
            return false;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action != null && impact.action.type == Spell.Impact.Action.Type.STATUS_EFFECT) {
                return true;
            }
        }
        return false;
    }

    public float meleeCastRange(Holder<Spell> entry, float fallbackRange) {
        Spell spell = entry.value();
        float range = SpellParameters.getMaxRange(guard, entry);
        if (spell.range_mechanic == Spell.RangeMechanic.MELEE) {
            return Math.max(range, fallbackRange);
        }
        if (range > 0) {
            return range;
        }
        return isWeaponAbility(spell) ? WEAPON_ABILITY_REACH : fallbackRange;
    }

    public float effectiveCastRange(Holder<Spell> entry) {
        float range = SpellParameters.getMaxRange(guard, entry);
        if (range > 0) {
            return range;
        }
        Spell spell = entry.value();
        if (spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.MELEE
                && spell.deliver.melee != null && spell.deliver.melee.attacks != null
                && !spell.deliver.melee.attacks.isEmpty()) {
            float hitbox = spell.deliver.melee.attacks.getFirst().hitbox != null
                    ? spell.deliver.melee.attacks.getFirst().hitbox.length
                    : 0;
            if (hitbox > 0) {
                return hitbox;
            }
        }
        if (spell.target != null && spell.target.type == Spell.Target.Type.CASTER) {
            return 0.0F;
        }
        return DEFAULT_CAST_RANGE;
    }

    public boolean inCastRange(LivingEntity target, Holder<Spell> entry) {
        if (target == null) {
            return true;
        }
        Spell spell = entry.value();
        float range = effectiveCastRange(entry);
        if (range <= 0 && (spell.target == null || spell.target.type != Spell.Target.Type.AIM)) {
            return true;
        }
        return guard.distanceTo(target) <= range + CAST_RANGE_PADDING;
    }

    public boolean hasAnyCastableCombatMagic(LivingEntity enemy) {
        return getBestCastableCombatSong(enemy).isPresent();
    }

    public Optional<CategorizedSpell> getBestCastableOffensiveSpell(SpellCategory category, LivingEntity enemy) {
        return getBestSpell(category, s -> {
            Spell spell = s.entry().value();
            return !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                    && isMagicCastingSpell(spell)
                    && hasHostileSpellEffect(spell)
                    && inCastRange(enemy, s.entry());
        });
    }

    public Optional<CategorizedSpell> getBestCastableCombatSong(LivingEntity enemy) {
        return getBestCastableOffensiveSpell(SpellCategory.PROJECTILE, enemy)
                .or(() -> getBestCastableOffensiveSpell(SpellCategory.AREA, enemy))
                .or(() -> getBestSpell(SpellCategory.SUPPORT, s -> {
                    Spell spell = s.entry().value();
                    return !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                            && isMagicCastingSpell(spell)
                            && hasHostileSpellEffect(spell)
                            && inCastRange(enemy, s.entry());
                }));
    }

    public Optional<CategorizedSpell> getBestCastableSelfSupportSpell() {
        return getBestSpell(SpellCategory.SUPPORT, s -> {
            Spell spell = s.entry().value();
            return !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                    && isMagicCastingSpell(spell)
                    && isSupportBuffSpell(spell);
        });
    }

    public Optional<CategorizedSpell> getBestCastableSpellbladeMagicSpell(LivingEntity enemy) {
        if (enemy == null || !enemy.isAlive()) {
            return Optional.empty();
        }
        return getBestCastableOffensiveSpell(SpellCategory.PROJECTILE, enemy)
                .or(() -> getBestCastableOffensiveSpell(SpellCategory.AREA, enemy))
                .or(() -> getBestSpell(SpellCategory.SUPPORT, s -> {
                    Spell spell = s.entry().value();
                    return !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                            && isMagicCastingSpell(spell)
                            && hasHostileSpellEffect(spell)
                            && inCastRange(enemy, s.entry());
                }));
    }

    public Optional<CategorizedSpell> getBestCastableSpellbladeMeleeSpell() {
        Predicate<CategorizedSpell> meleeReady = s ->
                !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                        && isCastableMeleeSpell(s.entry().value())
                        && !isOnHitMeleeSpell(s.entry().value());
        return getBestSpell(SpellCategory.MELEE, meleeReady)
                .or(() -> getBestSpell(SpellCategory.PROJECTILE, s ->
                        meleeReady.test(s) && isMeleeDeliverSpell(s.entry().value())))
                .or(() -> getBestSpell(SpellCategory.AREA, s ->
                        meleeReady.test(s) && isMeleeDeliverSpell(s.entry().value())));
    }

    public Optional<CategorizedSpell> getBestCastableMeleeSelfBuff() {
        return getBestSpell(SpellCategory.SUPPORT, s -> {
            if (SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())) return false;
            Spell spell = s.entry().value();
            boolean isMeleeSelfBuff = isMeleeArchetype(spell)
                    || (spell.deliver != null && spell.deliver.type == Spell.Delivery.Type.STASH_EFFECT);
            if (!isMeleeSelfBuff) return false;
            if (hasHostileSpellEffect(spell) && !appliesStatusEffectToCaster(spell)) return false;
            return true;
        });
    }

    public Optional<CategorizedSpell> getBestCastableHybridAreaSong() {
        return getBestSpell(SpellCategory.AREA, s -> {
            Spell spell = s.entry().value();
            return !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                    && isMagicCastingSpell(spell)
                    && hasHealingImpact(spell)
                    && hasDamageImpact(spell);
        });
    }

    public Optional<CategorizedSpell> getBestCastableAllyBuffSong() {
        return getBestSpell(SpellCategory.SUPPORT, s -> {
            Spell spell = s.entry().value();
            return !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                    && isMagicCastingSpell(spell)
                    && !isChanneledSpell(spell)
                    && isAllySupportOnlySpell(spell)
                    && (hasStatusEffectImpact(spell) || appliesStatusEffectToCaster(spell) || hasSummonImpact(spell))
                    && !isPureDamageSpell(spell);
        }).or(() -> getBestSpell(SpellCategory.AREA, s -> {
            Spell spell = s.entry().value();
            return !SpellEngineGuards.of(guard).isSpellOnCooldown(s.spellId())
                    && isMagicCastingSpell(spell)
                    && !isChanneledSpell(spell)
                    && hasStatusEffectImpact(spell)
                    && !hasDamageImpact(spell);
        }));
    }

    private static boolean isChanneledSpell(Spell spell) {
        return spell.active != null && spell.active.cast != null && spell.active.cast.channelTicks() > 0;
    }

    private static boolean isPureDamageSpell(Spell spell) {
        if (!hasDamageImpact(spell) || hasStatusEffectImpact(spell)) {
            return false;
        }
        if (spell.impacts == null) {
            return true;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action != null && impact.action.type == Spell.Impact.Action.Type.HEAL) {
                return false;
            }
        }
        return true;
    }

    public static boolean isMeleeArchetype(Spell spell) {
        if (spell.school == null) {
            return false;
        }
        if (spell.school.archetype == SpellSchool.Archetype.MELEE) {
            return true;
        }
        return spell.school.id != null && "physical_melee".equals(spell.school.id.getPath());
    }

    public static boolean isArcheryArchetype(Spell spell) {
        if (spell.school == null) {
            return false;
        }
        if (spell.school.archetype == SpellSchool.Archetype.ARCHERY) {
            return true;
        }
        if (spell.school.id != null) {
            String path = spell.school.id.getPath();
            if ("physical_ranged".equals(path) || "fire_ranged".equals(path)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMagicCastingCategory(SpellCategory category) {
        return category == SpellCategory.PROJECTILE
                || category == SpellCategory.AREA
                || category == SpellCategory.SUPPORT
                || category == SpellCategory.HEALING;
    }

    public List<CategorizedSpell> getMeleeOnHitSpells() {
        return cachedMeleeOnHitSpells;
    }

    public static boolean isOnHitMeleeSpell(Spell spell) {
        if (isSelfContainedAbility(spell)) {
            return false;
        }
        if (spell.active != null && spell.active.cast != null && spell.active.cast.duration > 0) {
            return false;
        }
        
        if (spell.active != null && spell.active.cast != null && spell.active.cast.channelTicks() > 0) {
            return false;
        }
        
        if (spell.target != null && spell.target.type == Spell.Target.Type.AREA) {
            return false;
        }
        
        if (spell.deliver != null) {
            switch (spell.deliver.type) {
                case PROJECTILE, SHOOT_ARROW, AFFECT_ARROW, METEOR, CLOUD:
                    return false;
                case STASH_EFFECT:
                    return false;
                case MELEE:
                    if (spell.deliver.melee != null && spell.deliver.melee.attacks != null
                            && !spell.deliver.melee.attacks.isEmpty()) {
                        return false;
                    }
                    break;
                default:
                    break;
            }
        }

        return true;
    }
    
    private Set<SpellCategory> filterCategoriesBySource(Spell spell, Set<SpellCategory> categories, ItemSource source) {
        if (source == ItemSource.MAINHAND) {
            if (isWeaponAbility(spell) && GuardWeaponArchetype.usesMeleeCasting(guard.getMainHandItem())) {
                return EnumSet.of(SpellCategory.MELEE);
            }
            categories = filterMainhandCategories(spell, categories);
        }

        if (spell.school == null) {
            return categories;
        }

        if (spell.school.archetype == SpellSchool.Archetype.ARCHERY) {
            if (source == ItemSource.MAINHAND && guard.getMainHandItem().getItem() instanceof StaffItem) {
                Set<SpellCategory> filtered = EnumSet.copyOf(categories);
                filtered.remove(SpellCategory.PROJECTILE);
                filtered.remove(SpellCategory.AREA);
                return filtered;
            }

            if (source == ItemSource.SPELL_SLOT) {
                Set<SpellCategory> filtered = EnumSet.copyOf(categories);
                filtered.remove(SpellCategory.PROJECTILE);
                filtered.remove(SpellCategory.AREA);
                return filtered;
            }
        }

        return categories;
    }

    private Set<SpellCategory> filterMainhandCategories(Spell spell, Set<SpellCategory> categories) {
        if (guard.getSpellSlotStack().isEmpty()) {
            return categories;
        }

        GuardWeaponArchetype.Role role = GuardWeaponArchetype.resolve(guard.getMainHandItem());
        if (role == GuardWeaponArchetype.Role.MAGE) {
            return categories;
        }

        Set<SpellCategory> filtered = EnumSet.copyOf(categories);
        filtered.removeIf(cat -> cat != SpellCategory.MELEE
                && cat != SpellCategory.PASSIVE_DAMAGE
                && cat != SpellCategory.PASSIVE_DEFENSE);
        return filtered;
    }

    public boolean hasMeleeSpellEffects() {
        return !getMeleeOnHitSpells().isEmpty();
    }

    public List<CategorizedSpell> getSpells(SpellCategory category) {
        return activeByCategory.getOrDefault(category, List.of());
    }

    public List<CategorizedSpell> getPassiveSpells(SpellCategory category) {
        return passiveByCategory.getOrDefault(category, List.of());
    }

    public Optional<CategorizedSpell> getBestSpell(
            SpellCategory category,
            Predicate<CategorizedSpell> filter
    ) {
        List<CategorizedSpell> matches = getSpells(category).stream()
                .filter(filter)
                .toList();
        if (matches.isEmpty()) {
            return Optional.empty();
        }

        Map<ItemSource, List<CategorizedSpell>> bySource = new LinkedHashMap<>();
        for (CategorizedSpell s : matches) {
            bySource.computeIfAbsent(s.source(), k -> new ArrayList<>()).add(s);
        }

        List<CategorizedSpell> candidates = new ArrayList<>();
        for (List<CategorizedSpell> group : bySource.values()) {
            int maxTier = group.stream().mapToInt(s -> s.entry().value().tier).max().orElse(0);
            group.stream()
                    .filter(s -> s.entry().value().tier == maxTier)
                    .findFirst()
                    .ifPresent(candidates::add);
        }

        return Optional.of(candidates.get(guard.getRandom().nextInt(candidates.size())));
    }

    public boolean hasSpells(SpellCategory category) {
        List<CategorizedSpell> list = activeByCategory.get(category);
        return list != null && !list.isEmpty();
    }

    public boolean hasPassiveSpells(SpellCategory category) {
        List<CategorizedSpell> list = passiveByCategory.get(category);
        return list != null && !list.isEmpty();
    }

    public List<CategorizedSpell> getAllActiveSpells() {
        return new ArrayList<>(activeSpells);
    }

    public CategorizedSpell findActiveSpellByPath(String pathPart) {
        for (CategorizedSpell s : activeSpells) {
            if (s.spellId().getPath().contains(pathPart)) {
                return s;
            }
        }
        return null;
    }

    public List<CategorizedSpell> getAllPassiveSpells() {
        return new ArrayList<>(passiveSpells);
    }

    public List<Holder<Spell>> activeSpellEntries() {
        return activeSpells.stream().map(CategorizedSpell::entry).distinct().toList();
    }

    public List<Holder<Spell>> passiveSpellEntries() {
        return passiveSpells.stream().map(CategorizedSpell::entry).distinct().toList();
    }

    public void applySharedSpellCooldown(ResourceLocation spellId, int ticks) {
        SpellRegistry.from(guard.level())
                .getHolder(spellId)
                .ifPresent(entry -> SpellEngineGuards.of(guard).getCooldownManager().set(entry, ticks, true));
    }

    public List<Spell.Modifier> getModifiersFor(Holder<Spell> spellEntry) {
        if (modifierSpells.isEmpty()) {
            return List.of();
        }
        return modifiersBySpell.computeIfAbsent(SpellEngineGuards.idOf(spellEntry), id -> matchingModifiers(spellEntry));
    }

    private List<Spell.Modifier> matchingModifiers(Holder<Spell> spellEntry) {
        return modifierSpells.stream()
                .flatMap(modifierSpell -> modifierSpell.value().modifiers.stream())
                .filter(modifier -> PatternMatching.matches(spellEntry, SpellRegistry.KEY, modifier.spell_pattern))
                .toList();
    }
}
