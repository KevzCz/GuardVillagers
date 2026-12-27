package dev.sterner.guardvillagers.compat.jade;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.special.GuardHiring;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public enum GuardHireCostProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = GuardVillagers.id("hire_cost");
    private static final String NBT_COST = "GuardHireCost";
    private static final String NBT_ITEMS = "GuardHireItems";
    private static final String TOOLTIP_KEY = "guardvillagers.jade.hire_cost";

    @Override
    public void appendServerData(CompoundTag data, EntityAccessor accessor) {
        if (!(accessor.getEntity() instanceof GuardEntity guard) || !GuardHiring.canBeHired(guard)) {
            return;
        }
        ListTag items = new ListTag();
        for (String entry : GuardHiring.entriesFor(guard)) {
            items.add(StringTag.valueOf(entry));
        }
        data.put(NBT_ITEMS, items);
        data.putInt(NBT_COST, GuardHiring.costFor(guard));
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(NBT_ITEMS)) {
            return;
        }
        List<String> entries = new ArrayList<>();
        for (Tag element : data.getList(NBT_ITEMS, Tag.TAG_STRING)) {
            entries.add(element.getAsString());
        }
        if (entries.isEmpty()) {
            return;
        }
        tooltip.add(Component.translatable(TOOLTIP_KEY, data.getInt(NBT_COST), GuardHiring.describe(entries)).withStyle(ChatFormatting.GOLD));
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
