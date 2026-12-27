package dev.sterner.guardvillagers.compat.irons;

import io.redspace.ironsspellbooks.item.weapons.StaffItem;
import net.minecraft.world.item.ItemStack;

public final class IronsItemChecks {

    private IronsItemChecks() {}

    public static boolean isStaff(ItemStack stack) {
        return stack.getItem() instanceof StaffItem;
    }
}
