package dev.sterner.guardvillagers;

import dev.sterner.guardvillagers.common.magic.GuardMagic;
import eu.midnightdust.lib.config.MidnightConfig;

import java.util.ArrayList;
import java.util.List;

public class GuardVillagersConfig extends MidnightConfig {

    public static final String TAB_GUARDS = "guards";
    public static final String TAB_COMBAT = "combat";
    public static final String TAB_VILLAGE = "village";
    public static final String TAB_HIRING = "hiring";
    public static final String TAB_MAGIC = "magic";

    private static final String ALLOW_HIRING = "allowHiring";
    private static final String CONTRACTS_ENABLED = "contractsEnabled";
    private static final int ITEM_ID = 0;

    public enum MagicEngine { SPELL_ENGINE, IRONS_SPELLBOOKS }

    public enum SupportBuffPriority { SELF, OWNER, NEAREST_ALLY }

    public enum FollowFormation { FREE, BEHIND }

    public enum BannerPosition { BACK, HEAD }

    @Comment(category = TAB_GUARDS, centered = true)
    public static Comment guardStatsHeading;
    @Entry(category = TAB_GUARDS, min = 1, max = 1024)
    public static double healthModifier = 20D;
    @Entry(category = TAB_GUARDS, min = 0, max = 100)
    public static float amountOfHealthRegenerated = 1F;
    @Entry(category = TAB_GUARDS, min = 0.1, max = 2)
    public static double speedModifier = 0.5D;

    @Comment(category = TAB_GUARDS, centered = true)
    public static Comment guardSpawningHeading;
    @Entry(category = TAB_GUARDS, min = 0, max = 1, isSlider = true)
    public static float spawnChancePerVillager = 0.5f;
    @Entry(category = TAB_GUARDS, min = 0, max = 10000)
    public static int plainGuardWeight = 100;
    @Entry(category = TAB_GUARDS, min = 0, max = 1, isSlider = true)
    public static float chanceToDropEquipment = 0F;

    @Comment(category = TAB_GUARDS, centered = true)
    public static Comment guardBehaviorHeading;
    @Entry(category = TAB_GUARDS)
    public static boolean guardEntitysOpenDoors = true;
    @Entry(category = TAB_GUARDS)
    public static boolean guardEntityFormation = true;
    @Entry(category = TAB_GUARDS)
    public static boolean guardEntitysRunFromPolarBears = false;
    @Entry(category = TAB_GUARDS)
    public static boolean lightningConvertsGuardToWitch = true;

    @Comment(category = TAB_GUARDS, centered = true)
    public static Comment guardLooksHeading;
    @Entry(category = TAB_GUARDS)
    public static boolean useSteveModel = false;
    @Entry(category = TAB_GUARDS)
    public static BannerPosition bannerPosition = BannerPosition.BACK;

    @Comment(category = TAB_COMBAT, centered = true)
    public static Comment combatTargetsHeading;
    @Entry(category = TAB_COMBAT)
    public static boolean attackAllMobs = false;
    @Entry(category = TAB_COMBAT)
    public static List<String> mobBlackList = new ArrayList<>();
    @Entry(category = TAB_COMBAT, min = 1, max = 128)
    public static double followRangeModifier = 20D;
    @Entry(category = TAB_COMBAT, min = 0, max = 256)
    public static double guardVillagerHelpRange = 50;

    @Comment(category = TAB_COMBAT, centered = true)
    public static Comment combatSafetyHeading;
    @Entry(category = TAB_COMBAT)
    public static boolean friendlyFire = true;
    @Entry(category = TAB_COMBAT)
    public static boolean guardArrowsHurtVillagers = true;
    @Entry(category = TAB_COMBAT)
    public static boolean guardAlwaysShield = false;

    @Comment(category = TAB_VILLAGE, centered = true)
    public static Comment villageReputationHeading;
    @Entry(category = TAB_VILLAGE, min = -1000, max = 1000)
    public static int reputationRequirement = 15;
    @Entry(category = TAB_VILLAGE, min = 0, max = 1000)
    public static int reputationLostOnAttack = 25;
    @Entry(category = TAB_VILLAGE, min = -1000, max = 1000)
    public static int reputationRequirementToBeAttacked = -100;

    @Comment(category = TAB_VILLAGE, centered = true)
    public static Comment villageHeroHeading;
    @Entry(category = TAB_VILLAGE)
    public static boolean followHero = true;
    @Entry(category = TAB_VILLAGE)
    public static boolean giveGuardStuffHotv = false;
    @Entry(category = TAB_VILLAGE)
    public static boolean setGuardPatrolHotv = false;
    @Entry(category = TAB_VILLAGE)
    public static boolean convertVillagerIfHaveHotv = false;

    @Comment(category = TAB_VILLAGE, centered = true)
    public static Comment villageHelpersHeading;
    @Entry(category = TAB_VILLAGE)
    public static boolean clericHealing = true;
    @Entry(category = TAB_VILLAGE)
    public static boolean armorerRepairGuardEntityArmor = true;
    @Entry(category = TAB_VILLAGE)
    public static boolean blackSmithHealing = true;

    @Comment(category = TAB_VILLAGE, centered = true)
    public static Comment villageThreatsHeading;
    @Entry(category = TAB_VILLAGE)
    public static boolean witchesVillager = true;
    @Entry(category = TAB_VILLAGE)
    public static boolean raidAnimals = false;
    @Entry(category = TAB_VILLAGE)
    public static boolean villagersRunFromPolarBears = true;
    @Entry(category = TAB_VILLAGE)
    public static boolean illagersRunFromPolarBears = true;

    @Comment(category = TAB_HIRING, centered = true)
    public static Comment hiringHeading;
    @Entry(category = TAB_HIRING)
    public static boolean allowHiring = true;
    @Condition(requiredOption = ALLOW_HIRING, visibleButLocked = true)
    @Entry(category = TAB_HIRING, idMode = ITEM_ID)
    public static String hiringItem = "minecraft:emerald";
    @Condition(requiredOption = ALLOW_HIRING, visibleButLocked = true)
    @Entry(category = TAB_HIRING, min = 0, max = 2304)
    public static int hiringItemCount = 5;

    @Comment(category = TAB_HIRING, centered = true)
    public static Comment contractsHeading;
    @Entry(category = TAB_HIRING)
    public static boolean contractsEnabled = true;
    @Condition(requiredOption = CONTRACTS_ENABLED, visibleButLocked = true)
    @Entry(category = TAB_HIRING)
    public static boolean contractLootEnabled = true;
    @Condition(requiredOption = CONTRACTS_ENABLED, visibleButLocked = true)
    @Entry(category = TAB_HIRING, min = 1, max = 1000)
    public static int defaultContractTermDays = 3;
    @Condition(requiredOption = CONTRACTS_ENABLED, visibleButLocked = true)
    @Entry(category = TAB_HIRING, min = 0, max = 100)
    public static int maxSummonedGuards = 3;

    @Comment(category = TAB_MAGIC, centered = true)
    public static Comment magicCastingHeading;
    @Entry(category = TAB_MAGIC)
    public static MagicEngine magicEngine = MagicEngine.SPELL_ENGINE;
    @Entry(category = TAB_MAGIC)
    public static List<String> ignoredSpells = new ArrayList<>();

    @Comment(category = TAB_MAGIC, centered = true)
    public static Comment magicLoadoutHeading;
    @Entry(category = TAB_MAGIC, min = 0, max = 1, isSlider = true)
    public static float spellSlotScrollChance = 0.25f;
    @Entry(category = TAB_MAGIC, min = 0, max = 5, isSlider = true)
    public static int spellSlotScrollMaxTier = 3;

    @Comment(category = TAB_MAGIC, centered = true)
    public static Comment magicSupportHeading;
    @Entry(category = TAB_MAGIC, min = 0, max = 1, isSlider = true)
    public static float hiredOwnerHealThreshold = 0.75f;
    @Condition(requiredModId = GuardMagic.SPELL_ENGINE_MOD, visibleButLocked = true)
    @Entry(category = TAB_MAGIC)
    public static SupportBuffPriority supportBuffPriority = SupportBuffPriority.OWNER;

    @Comment(category = TAB_MAGIC, centered = true)
    public static Comment magicSummonsHeading;
    @Condition(requiredModId = GuardMagic.IRONS_SPELLBOOKS_MOD, visibleButLocked = true)
    @Entry(category = TAB_MAGIC, min = 0, max = 600)
    public static int summonDismissSeconds = 60;
}
