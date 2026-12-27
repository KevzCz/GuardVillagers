package dev.sterner.guardvillagers.compat.irons;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.redspace.ironsspellbooks.api.item.ISpellbook;
import io.redspace.ironsspellbooks.api.item.curios.AffinityData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.compat.Curios;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

final class WornSpellBook {

    private static final int BOOK_SLOT_INDEX = 0;

    private final GuardEntity guard;
    private ItemStack worn = ItemStack.EMPTY;
    private Multimap<Holder<Attribute>, AttributeModifier> modifiers = ImmutableMultimap.of();

    WornSpellBook(GuardEntity guard) {
        this.guard = guard;
    }

    void refresh() {
        ItemStack book = currentBook();
        if (guard.level().isClientSide() || ItemStack.matches(worn, book)) {
            return;
        }
        worn = book.copy();
        guard.getAttributes().removeAttributeModifiers(modifiers);
        modifiers = modifiersOf(worn);
        guard.getAttributes().addTransientAttributeModifiers(modifiers);
    }

    int levelBonusFor(AbstractSpell spell) {
        return AffinityData.getAffinityData(worn).getBonusFor(spell);
    }

    private ItemStack currentBook() {
        ItemStack slotted = guard.getSpellSlotStack();
        if (slotted.getItem() instanceof ISpellbook) {
            return slotted;
        }
        ItemStack held = guard.getOffhandItem();
        return held.getItem() instanceof ISpellbook ? held : ItemStack.EMPTY;
    }

    private Multimap<Holder<Attribute>, AttributeModifier> modifiersOf(ItemStack book) {
        if (book.isEmpty()) {
            return ImmutableMultimap.of();
        }
        SlotContext slot = new SlotContext(Curios.SPELLBOOK_SLOT, guard, BOOK_SLOT_INDEX, false, true);
        return ImmutableMultimap.copyOf(CuriosApi.getAttributeModifiers(slot, CuriosApi.getSlotId(slot), book));
    }
}
