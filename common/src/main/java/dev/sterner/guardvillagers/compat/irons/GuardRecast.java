package dev.sterner.guardvillagers.compat.irons;

import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import io.redspace.ironsspellbooks.capabilities.magic.SummonedEntitiesCastData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

final class GuardRecast extends RecastInstance {

    private GuardRecast() {
    }

    private GuardRecast(RecastInstance source) {
        super(source.getSpellId(), source.getSpellLevel(), source.getTotalRecasts(), source.getTicksToLive(),
                source.getCastSource(), source.getCastData());
        this.remainingRecasts = source.getRemainingRecasts();
        this.remainingTicks = source.getTicksRemaining();
    }

    static GuardRecast of(RecastInstance source) {
        return source instanceof GuardRecast recast ? recast : new GuardRecast(source);
    }

    static GuardRecast read(HolderLookup.Provider registries, CompoundTag nbt) {
        GuardRecast recast = new GuardRecast();
        recast.deserializeNBT(registries, nbt);
        return recast;
    }

    boolean isActive() {
        return remainingRecasts > 0 && remainingTicks > 0;
    }

    void passTime(int ticks) {
        remainingTicks -= ticks;
    }

    void useOne() {
        remainingRecasts--;
        if (remainingRecasts > 0) {
            remainingTicks = ticksToLive;
        }
    }

    @Nullable
    SummonedEntitiesCastData summons() {
        return getCastData() instanceof SummonedEntitiesCastData summons ? summons : null;
    }
}
