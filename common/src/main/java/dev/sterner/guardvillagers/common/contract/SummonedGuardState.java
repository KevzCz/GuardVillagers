package dev.sterner.guardvillagers.common.contract;

import dev.sterner.guardvillagers.GuardVillagers;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class SummonedGuardState extends SavedData {

    private static final String SAVE_KEY = GuardVillagers.MODID + "_summoned_guards";
    private static final String NBT_SUMMONS = "Summons";
    private static final String NBT_GUARD = "Guard";
    private static final String NBT_OWNER = "Owner";
    private static final String NBT_CONTRACT = "Contract";
    private static final String NBT_EXPIRES = "ExpiresAt";

    private static final SavedData.Factory<SummonedGuardState> TYPE =
            new SavedData.Factory<>(SummonedGuardState::new, SummonedGuardState::fromNbt, null);

    public record Summon(UUID guard, UUID owner, UUID contract, long expiresAt) {}

    private final List<Summon> summons = new ArrayList<>();

    public static SummonedGuardState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE, SAVE_KEY);
    }

    public int activeFor(UUID owner, long now) {
        int count = 0;
        for (Summon summon : summons) {
            if (summon.owner().equals(owner) && summon.expiresAt() > now) {
                count++;
            }
        }
        return count;
    }

    public List<UUID> guardsFor(UUID contract, long now) {
        List<UUID> guards = new ArrayList<>();
        for (Summon summon : summons) {
            if (summon.contract().equals(contract) && summon.expiresAt() > now) {
                guards.add(summon.guard());
            }
        }
        return guards;
    }

    public void add(Summon summon) {
        summons.add(summon);
        setDirty();
    }

    public void remove(UUID guard) {
        if (summons.removeIf(summon -> summon.guard().equals(guard))) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag nbt, HolderLookup.Provider registryLookup) {
        ListTag list = new ListTag();
        for (Summon summon : summons) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID(NBT_GUARD, summon.guard());
            entry.putUUID(NBT_OWNER, summon.owner());
            entry.putUUID(NBT_CONTRACT, summon.contract());
            entry.putLong(NBT_EXPIRES, summon.expiresAt());
            list.add(entry);
        }
        nbt.put(NBT_SUMMONS, list);
        return nbt;
    }

    private static SummonedGuardState fromNbt(CompoundTag nbt, HolderLookup.Provider registryLookup) {
        SummonedGuardState state = new SummonedGuardState();
        for (Tag element : nbt.getList(NBT_SUMMONS, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            state.summons.add(new Summon(entry.getUUID(NBT_GUARD), entry.getUUID(NBT_OWNER),
                    entry.getUUID(NBT_CONTRACT), entry.getLong(NBT_EXPIRES)));
        }
        return state;
    }
}
