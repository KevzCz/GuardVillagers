package dev.sterner.guardvillagers.common.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record GrantedSpell(ResourceLocation spellId, boolean passiveOnly) {

    private static final String KEY_ID = "Id";
    private static final String KEY_PASSIVE_ONLY = "PassiveOnly";

    public GrantedSpell(ResourceLocation spellId) {
        this(spellId, false);
    }

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        nbt.putString(KEY_ID, spellId.toString());
        if (passiveOnly) {
            nbt.putBoolean(KEY_PASSIVE_ONLY, true);
        }
        return nbt;
    }

    @Nullable
    public static GrantedSpell fromNbt(CompoundTag nbt) {
        ResourceLocation id = ResourceLocation.tryParse(nbt.getString(KEY_ID));
        if (id == null) {
            return null;
        }
        return new GrantedSpell(id, nbt.getBoolean(KEY_PASSIVE_ONLY));
    }
}
