package dev.sterner.guardvillagers.common.ai;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import dev.sterner.guardvillagers.common.magic.GuardMagicBrain;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class GuardCombatRole {

    public enum SupportRole {
        PRIEST,
        BARD,
        NONE
    }

    private GuardCombatRole() {}

    public static SupportRole resolve(GuardEntity guard) {
        if (guard.guardInventory == null) {
            return SupportRole.NONE;
        }
        ItemStack main = guard.getMainHandItem();
        if (isBardWeapon(main)) {
            return SupportRole.BARD;
        }
        if (isPriestWeapon(main) || wearsPriestArmor(guard)) {
            return SupportRole.PRIEST;
        }
        if (wearsBardArmor(guard) && guard.magic().hasSupportSpells()) {
            return SupportRole.BARD;
        }

        GuardMagicBrain manager = guard.magic();
        if (manager.hasCastablePhysicalMeleeSpell()) {
            return SupportRole.NONE;
        }
        if (!manager.shouldUseProjectileCasting() && !manager.isMagicCastingWeapon()) {
            return SupportRole.NONE;
        }

        if (manager.hasAllyBuffSong()
                || (manager.hasSupportBuffSpells() && GuardItemTags.isBardInstrument(main))) {
            return SupportRole.BARD;
        }
        if ((manager.hasHealingSpells() || manager.hasSupportSpells())
                && GuardItemTags.isHealingWeapon(main)) {
            return SupportRole.PRIEST;
        }
        return SupportRole.NONE;
    }

    public static boolean isDedicatedSupport(GuardEntity guard) {
        return resolve(guard) != SupportRole.NONE;
    }

    
    public static boolean isRetreatHealer(GuardEntity guard) {
        SupportRole role = resolve(guard);
        if (role == SupportRole.PRIEST) {
            return guard.magic().hasHealingSpells() || guard.magic().hasSupportSpells();
        }
        if (role == SupportRole.BARD) {
            return guard.magic().hasHealingSpells()
                    || guard.magic().hasAllyBuffSong();
        }
        return false;
    }

    private static boolean isBardWeapon(ItemStack stack) {
        return GuardItemTags.isBardInstrument(stack);
    }

    private static boolean isPriestWeapon(ItemStack stack) {
        return GuardItemTags.isHealingWeapon(stack);
    }

    private static boolean wearsPriestArmor(GuardEntity guard) {
        return armorPathContains(guard, "priest");
    }

    private static boolean wearsBardArmor(GuardEntity guard) {
        return armorPathContains(guard, "bard");
    }

    private static boolean armorPathContains(GuardEntity guard, String token) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack armor = guard.getItemBySlot(slot);
            if (!armor.isEmpty() && BuiltInRegistries.ITEM.getKey(armor.getItem()).getPath().contains(token)) {
                return true;
            }
        }
        return false;
    }
}
