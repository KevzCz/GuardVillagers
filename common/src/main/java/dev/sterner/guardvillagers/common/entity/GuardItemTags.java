package dev.sterner.guardvillagers.common.entity;

import dev.sterner.guardvillagers.common.magic.GuardMagic;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import org.jetbrains.annotations.Nullable;

public final class GuardItemTags {

    
    public static final TagKey<Item> BARDS_LUTES = tag("bards_rpg", "lutes");
    public static final TagKey<Item> BARDS_LYRES = tag("bards_rpg", "lyres");
    public static final TagKey<Item> BARDS_HARP_CROSSBOWS = tag("bards_rpg", "harp_crossbows");

    
    public static final TagKey<Item> RPG_MAGIC_DAMAGE_WEAPON = tag("rpg_series", "archetype/magic_damage_weapon");
    public static final TagKey<Item> RPG_HEALING_WEAPON = tag("rpg_series", "archetype/healing_weapon");
    public static final TagKey<Item> RPG_MELEE_DAMAGE_WEAPON = tag("rpg_series", "archetype/melee_damage_weapon");
    public static final TagKey<Item> RPG_RANGED_DAMAGE_WEAPON = tag("rpg_series", "archetype/ranged_damage_weapon");
    public static final TagKey<Item> RPG_DEFENSE_WEAPON = tag("rpg_series", "archetype/defense_weapon");

    
    public static final TagKey<Item> RPG_DAMAGE_STAFF = tag("rpg_series", "weapon_type/damage_staff");
    public static final TagKey<Item> RPG_DAMAGE_WAND = tag("rpg_series", "weapon_type/damage_wand");
    public static final TagKey<Item> RPG_HEALING_STAFF = tag("rpg_series", "weapon_type/healing_staff");
    public static final TagKey<Item> RPG_HEALING_WAND = tag("rpg_series", "weapon_type/healing_wand");
    public static final TagKey<Item> RPG_SPELL_BLADE = tag("rpg_series", "weapon_type/spell_blade");
    public static final TagKey<Item> RPG_SWORD = tag("rpg_series", "weapon_type/sword");
    public static final TagKey<Item> RPG_SPELL_SCYTHE = tag("rpg_series", "weapon_type/spell_scythe");
    public static final TagKey<Item> RPG_LONG_BOW = tag("rpg_series", "weapon_type/long_bow");
    public static final TagKey<Item> RPG_SHORT_BOW = tag("rpg_series", "weapon_type/short_bow");
    public static final TagKey<Item> RPG_HEAVY_CROSSBOW = tag("rpg_series", "weapon_type/heavy_crossbow");
    public static final TagKey<Item> RPG_RAPID_CROSSBOW = tag("rpg_series", "weapon_type/rapid_crossbow");

    
    public static final TagKey<Item> WIZARDS_WANDS = tag("wizards", "wands");
    public static final TagKey<Item> WIZARDS_STAVES = tag("wizards", "staves");
    public static final TagKey<Item> ELEMENTAL_WANDS = tag("elemental_wizards_rpg", "elemental_wands");
    public static final TagKey<Item> ELEMENTAL_STAVES = tag("elemental_wizards_rpg", "elemental_staves");
    public static final TagKey<Item> PALADINS_STAVES = tag("paladins", "staves");
    public static final TagKey<Item> FORCEMASTER_FIST_WEAPONS = tag("forcemaster_rpg", "fist_weapons");
    public static final TagKey<Item> CONVENTION_MELEE_WEAPONS = tag("c", "tools/melee_weapon");

    private GuardItemTags() {}

    private static TagKey<Item> tag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    public static boolean isBardInstrument(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(BARDS_LUTES)
                || stack.is(BARDS_LYRES)
                || stack.is(BARDS_HARP_CROSSBOWS)
                || nameContains(stack, "lute", "lyre", "harp", "flute", "fiddle", "drum");
    }

    public static boolean isHealingWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(RPG_HEALING_WEAPON)
                || stack.is(RPG_HEALING_STAFF)
                || stack.is(RPG_HEALING_WAND)
                || stack.is(PALADINS_STAVES)
                || nameContains(stack, "holy_wand", "holy_staff", "priest", "healing_staff", "healing_wand");
    }

    public static boolean isSpellbladeWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(RPG_SPELL_BLADE) || stack.is(RPG_SPELL_SCYTHE) || stack.is(FORCEMASTER_FIST_WEAPONS)) {
            return true;
        }
        return nameContains(stack, "spell_blade", "spellblade", "frost_blade", "fire_blade", "arcane_blade",
                "frost_claymore", "fire_claymore", "arcane_claymore", "runeblade", "runesword", "cudgel",
                "knuckle", "knuckles");
    }

    public static boolean isMageArchetypeWeapon(ItemStack stack) {
        if (stack.isEmpty() || isSpellbladeWeapon(stack) || isMeleeDamageWeapon(stack) || isRangedDamageWeapon(stack)) {
            return false;
        }
        if (GuardMagic.isMagicStaff(stack)) {
            return true;
        }
        if (isBardInstrument(stack) || isHealingWeapon(stack)) {
            return true;
        }
        if (stack.is(RPG_MAGIC_DAMAGE_WEAPON)
                || stack.is(RPG_DAMAGE_STAFF)
                || stack.is(RPG_DAMAGE_WAND)
                || stack.is(WIZARDS_WANDS)
                || stack.is(WIZARDS_STAVES)
                || stack.is(ELEMENTAL_WANDS)
                || stack.is(ELEMENTAL_STAVES)) {
            return true;
        }
        return nameContains(stack, "wand", "staff", "focus", "scepter", "tome", "orb");
    }

    public static boolean isMagicCastingWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isSpellbladeWeapon(stack) || isMageArchetypeWeapon(stack)) {
            return true;
        }
        if (stack.is(RPG_SPELL_BLADE) || stack.is(RPG_SPELL_SCYTHE)) {
            return true;
        }
        return nameContains(stack, "instrument");
    }

    public static boolean isMeleeDamageWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(RPG_MELEE_DAMAGE_WEAPON)
                || stack.is(RPG_SWORD)
                || nameContains(stack, "claymore", "glaive", "mace", "hammer", "dagger", "sickle", "spear",
                "double_axe", "sword", "longsword", "rapier", "katana", "scimitar", "cutlass")
                || (!hasMagicWeaponTag(stack) && isVanillaMeleeWeapon(stack));
    }

    private static boolean isVanillaMeleeWeapon(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof SwordItem
                || item instanceof AxeItem
                || item instanceof MaceItem
                || item instanceof TridentItem
                || item instanceof DiggerItem
                || stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES)
                || stack.is(CONVENTION_MELEE_WEAPONS);
    }

    private static boolean hasMagicWeaponTag(ItemStack stack) {
        return GuardMagic.isMagicStaff(stack)
                || stack.is(RPG_MAGIC_DAMAGE_WEAPON)
                || stack.is(RPG_HEALING_WEAPON)
                || stack.is(RPG_DAMAGE_STAFF)
                || stack.is(RPG_DAMAGE_WAND)
                || stack.is(RPG_HEALING_STAFF)
                || stack.is(RPG_HEALING_WAND)
                || stack.is(WIZARDS_WANDS)
                || stack.is(WIZARDS_STAVES)
                || stack.is(ELEMENTAL_WANDS)
                || stack.is(ELEMENTAL_STAVES)
                || stack.is(PALADINS_STAVES)
                || stack.is(BARDS_LUTES)
                || stack.is(BARDS_LYRES);
    }

    public static boolean isCrossbowLikeWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof CrossbowItem) {
            return true;
        }
        return stack.is(BARDS_HARP_CROSSBOWS)
                || stack.is(RPG_HEAVY_CROSSBOW)
                || stack.is(RPG_RAPID_CROSSBOW)
                || (stack.is(RPG_RANGED_DAMAGE_WEAPON) && nameContains(stack, "crossbow"));
    }

    public static boolean isBowLikeWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isCrossbowLikeWeapon(stack)) {
            return false;
        }
        return stack.getItem() instanceof BowItem
                || stack.is(RPG_LONG_BOW)
                || stack.is(RPG_SHORT_BOW)
                || stack.is(RPG_RANGED_DAMAGE_WEAPON);
    }

    
    public static boolean isRangedDamageWeapon(ItemStack stack) {
        return isBowLikeWeapon(stack) || isCrossbowLikeWeapon(stack);
    }

    public static boolean isDefenseWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(RPG_DEFENSE_WEAPON);
    }

    
    @Nullable
    public static String bardInstrumentType(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.is(BARDS_LYRES)) {
            return "lyre";
        }
        if (stack.is(BARDS_LUTES)) {
            return "lute";
        }
        if (stack.is(BARDS_HARP_CROSSBOWS)) {
            return "harp";
        }
        return nameContains(stack, "lyre") ? "lyre"
                : nameContains(stack, "lute") ? "lute"
                : nameContains(stack, "harp") ? "harp"
                : null;
    }

    

    @Nullable
    public static String scrollPoolSuffix(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (isSpellbladeWeapon(stack)) {
            return spellbladeScrollPoolSuffix(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        }
        if (isHealingWeapon(stack)) {
            return "priest";
        }
        if (isBardInstrument(stack)) {
            return "bard";
        }
        if (isRangedDamageWeapon(stack)) {
            String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            if (path.contains("deadeye")) {
                return "deadeye";
            }
            if (path.contains("tundra")) {
                return "tundra_hunter";
            }
            if (path.contains("war_archer")) {
                return "war_archer";
            }
            return "archer";
        }
        if (isMeleeDamageWeapon(stack)) {
            if (nameContains(stack, "dagger", "sickle")) {
                return "rogue";
            }
            if (nameContains(stack, "glaive", "double_axe")) {
                return "warrior";
            }
            if (nameContains(stack, "great_hammer", "paladin")) {
                return "paladin";
            }
            return "warrior";
        }
        if (stack.is(WIZARDS_WANDS) || stack.is(WIZARDS_STAVES)
                || stack.is(ELEMENTAL_WANDS) || stack.is(ELEMENTAL_STAVES)
                || isMagicCastingWeapon(stack)) {
            return scrollPoolSuffixFromPath(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        }
        return scrollPoolSuffixFromPath(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
    }

    @Nullable
    private static String scrollPoolSuffixFromPath(String path) {
        if (path.contains("holy_wand") || path.contains("priest")) {
            return "priest";
        }
        if (path.contains("paladin") || path.contains("great_hammer")) {
            return "paladin";
        }
        if (path.contains("lute") || path.contains("lyre") || path.contains("harp") || path.contains("bard")) {
            return "bard";
        }
        if (path.contains("rogue") || path.contains("dagger") || path.contains("sickle")) {
            return "rogue";
        }
        if (path.contains("warrior") || path.contains("glaive") || path.contains("double_axe")) {
            return "warrior";
        }
        if (path.contains("wand_aqua") || path.contains("aqua")) {
            return "aqua";
        }
        if (path.contains("wand_terra") || path.contains("terra")) {
            return "terra";
        }
        if (path.contains("wand_air") || path.contains("wind")) {
            return "wind";
        }
        if (path.contains("wand_fire") || path.contains("fire_staff") || path.contains("staff_fire")) {
            return "fire";
        }
        if (path.contains("wand_frost") || path.contains("frost_staff") || path.contains("staff_frost")) {
            return "frost";
        }
        if (path.contains("wand_arcane") || path.contains("arcane_staff") || path.contains("staff_arcane")) {
            return "arcane";
        }
        if (path.contains("berserker")) {
            return "berserker";
        }
        if (path.contains("druid") || path.contains("nature")) {
            return "nature";
        }
        if (path.contains("shepherd") || path.contains("soulwarden")) {
            return "shepherd";
        }
        if (path.contains("archer") || (path.contains("bow") && !path.contains("crossbow"))) {
            return "archer";
        }
        if (path.contains("deadeye")) {
            return "deadeye";
        }
        if (path.contains("tundra")) {
            return "tundra_hunter";
        }
        if (path.contains("war_archer")) {
            return "war_archer";
        }
        if (path.contains("forcemaster")) {
            return "forcemaster";
        }
        if (path.contains("witcher") || path.contains("sign")) {
            return "signs";
        }
        if (path.contains("fencing") || path.contains("rapier")) {
            return "fencing";
        }
        if (path.contains("brimstone") || path.contains("battlemage")) {
            return "arcana";
        }
        return null;
    }

    @Nullable
    private static String spellbladeScrollPoolSuffix(String path) {
        if (path.contains("frost") || path.contains("ice")) {
            return "frost_battlemage";
        }
        if (path.contains("fire") || path.contains("flame")) {
            return "fire_battlemage";
        }
        if (path.contains("arcane") || path.contains("rune")) {
            return "arcane_battlemage";
        }
        if (path.contains("lightning") || path.contains("thunder")) {
            return "lightning_battlemage";
        }
        if (path.contains("phoenix")) {
            return "phoenix";
        }
        if (path.contains("death") || path.contains("chill")) {
            return "deathchill";
        }
        if (path.contains("echo")) {
            return "runic_echoes";
        }
        return null;
    }

    private static boolean nameContains(ItemStack stack, String... tokens) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        for (String token : tokens) {
            if (path.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
