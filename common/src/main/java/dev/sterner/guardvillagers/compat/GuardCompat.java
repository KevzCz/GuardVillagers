package dev.sterner.guardvillagers.compat;

import dev.architectury.platform.Platform;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.compat.bettermobcombat.GuardMobCombatCompat;
import dev.sterner.guardvillagers.compat.rpgdialogue.GuardDialogueCompat;
import net.minecraft.world.entity.Mob;

public final class GuardCompat {

    public static final String RPG_DIALOGUE = "rpg_dialogue";
    public static final String RPG_VILLAGERS = "rpg_villagers";
    public static final String BETTER_MOB_COMBAT = "better_mob_combat_reimagined";

    private static final boolean BETTER_MOB_COMBAT_LOADED = Platform.isModLoaded(BETTER_MOB_COMBAT);

    private GuardCompat() {}

    public static boolean isBetterMobCombatLoaded() {
        return BETTER_MOB_COMBAT_LOADED;
    }

    public static boolean isComboFinisher(Mob mob) {
        return BETTER_MOB_COMBAT_LOADED && GuardMobCombatCompat.isComboFinisher(mob);
    }

    public static boolean isOffhandSwing(Mob mob) {
        return BETTER_MOB_COMBAT_LOADED && GuardMobCombatCompat.isOffhandSwing(mob);
    }

    public static boolean isRpgDialogueLoaded() {
        return Platform.isModLoaded(RPG_DIALOGUE);
    }

    public static boolean isRpgVillagersLoaded() {
        return Platform.isModLoaded(RPG_VILLAGERS);
    }

    public static void init() {
        if (isRpgDialogueLoaded()) {
            GuardVillagers.GUARD_VILLAGER.listen(GuardDialogueCompat::init);
        }
    }
}
