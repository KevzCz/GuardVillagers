package dev.sterner.guardvillagers.compat.spellengine;

import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.item.weapon.StaffItem;

public final class SpellEngineItemChecks {

    private SpellEngineItemChecks() {}

    public static boolean isStaff(ItemStack stack) {
        return stack.getItem() instanceof StaffItem;
    }
}
