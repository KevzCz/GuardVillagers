package dev.sterner.guardvillagers.common.magic;

import dev.architectury.platform.Platform;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.compat.irons.IronsMagicEngine;
import dev.sterner.guardvillagers.compat.irons.IronsItemChecks;
import dev.sterner.guardvillagers.compat.irons.IronsSummonLookup;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineItemChecks;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineMagicEngine;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineSummonLookup;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class GuardMagic {

    public static final String SPELL_ENGINE_MOD = "spell_engine";
    public static final String SPELL_POWER_MOD = "spell_power";
    public static final String IRONS_SPELLBOOKS_MOD = "irons_spellbooks";
    public static final String CURIOS_MOD = "curios";

    private static final List<Predicate<ItemStack>> STAFF_CHECKS = new ArrayList<>();
    private static final List<SummonLookup> SUMMON_LOOKUPS = new ArrayList<>();
    private static GuardMagicEngine engine = new NoMagicEngine();
    private static boolean spellEngineLoaded;
    private static boolean ironsLoaded;

    private GuardMagic() {}

    public static void init() {
        spellEngineLoaded = Platform.isModLoaded(SPELL_ENGINE_MOD) && Platform.isModLoaded(SPELL_POWER_MOD);
        ironsLoaded = Platform.isModLoaded(IRONS_SPELLBOOKS_MOD);
        if (spellEngineLoaded) {
            STAFF_CHECKS.add(SpellEngineItemChecks::isStaff);
            SUMMON_LOOKUPS.add(new SpellEngineSummonLookup());
        }
        if (ironsLoaded) {
            STAFF_CHECKS.add(IronsItemChecks::isStaff);
            SUMMON_LOOKUPS.add(new IronsSummonLookup());
        }
        engine = resolve(GuardVillagersConfig.magicEngine);
        GuardVillagers.LOGGER.info("Guard spell casting: {}", engine.id());
        engine.init();
    }

    private static GuardMagicEngine resolve(GuardVillagersConfig.MagicEngine preference) {
        boolean preferIrons = preference == GuardVillagersConfig.MagicEngine.IRONS_SPELLBOOKS;
        if (preferIrons && ironsLoaded) {
            return new IronsMagicEngine();
        }
        if (spellEngineLoaded) {
            return new SpellEngineMagicEngine();
        }
        if (ironsLoaded) {
            return new IronsMagicEngine();
        }
        return new NoMagicEngine();
    }

    public static GuardMagicEngine engine() {
        return engine;
    }

    public static boolean isSpellEngineActive() {
        return SpellEngineMagicEngine.ID.equals(engine.id());
    }

    public static boolean isIronsActive() {
        return IronsMagicEngine.ID.equals(engine.id());
    }

    public static boolean isSpellEngineLoaded() {
        return spellEngineLoaded;
    }

    public static boolean isIronsLoaded() {
        return ironsLoaded;
    }

    public static boolean isSummon(Entity entity) {
        for (SummonLookup lookup : SUMMON_LOOKUPS) {
            if (lookup.isSummon(entity)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static LivingEntity summonerOf(Entity entity) {
        for (SummonLookup lookup : SUMMON_LOOKUPS) {
            LivingEntity summoner = lookup.summonerOf(entity);
            if (summoner != null && summoner != entity) {
                return summoner;
            }
        }
        return null;
    }

    public static boolean isMagicStaff(ItemStack stack) {
        for (Predicate<ItemStack> check : STAFF_CHECKS) {
            if (check.test(stack)) {
                return true;
            }
        }
        return false;
    }
}
