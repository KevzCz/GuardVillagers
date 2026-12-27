package dev.sterner.guardvillagers.compat.irons;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;
import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

final class GuardRecasts extends PlayerRecasts {

    private final Map<String, GuardRecast> recasts = new LinkedHashMap<>();
    private final BiConsumer<GuardRecast, RecastResult> onFinished;

    GuardRecasts(BiConsumer<GuardRecast, RecastResult> onFinished) {
        this.onFinished = onFinished;
    }

    List<GuardRecast> active() {
        return recasts.values().stream().filter(GuardRecast::isActive).toList();
    }

    @Nullable
    GuardRecast activeFor(AbstractSpell spell) {
        GuardRecast recast = recasts.get(spell.getSpellId());
        return recast != null && recast.isActive() ? recast : null;
    }

    @Override
    public boolean addRecast(RecastInstance recastInstance, MagicData magicData) {
        if (hasRecastForSpell(recastInstance.getSpellId())) {
            return false;
        }
        magicData.getPlayerCooldowns().removeCooldown(recastInstance.getSpellId());
        forceAddRecast(recastInstance);
        return true;
    }

    @Override
    public void forceAddRecast(RecastInstance recastInstance) {
        recasts.put(recastInstance.getSpellId(), GuardRecast.of(recastInstance));
    }

    @Override
    public boolean hasRecastsActive() {
        return !recasts.isEmpty();
    }

    @Override
    public boolean hasRecastForSpell(AbstractSpell spell) {
        return hasRecastForSpell(spell.getSpellId());
    }

    @Override
    public boolean hasRecastForSpell(String spellId) {
        return getRemainingRecastsForSpell(spellId) > 0;
    }

    @Override
    public int getRemainingRecastsForSpell(String spellId) {
        GuardRecast recast = recasts.get(spellId);
        return recast != null && recast.isActive() ? recast.getRemainingRecasts() : 0;
    }

    @Override
    public RecastInstance getRecastInstance(String spellId) {
        return recasts.get(spellId);
    }

    @Override
    public List<RecastInstance> getAllRecasts() {
        return List.copyOf(recasts.values());
    }

    @Override
    public List<RecastInstance> getActiveRecasts() {
        return List.copyOf(active());
    }

    @Override
    public void decrementRecastCount(String spellId) {
        GuardRecast recast = recasts.get(spellId);
        if (recast == null) {
            return;
        }
        if (!recast.isActive()) {
            removeRecast(recast, RecastResult.TIMEOUT);
            return;
        }
        recast.useOne();
        if (!recast.isActive()) {
            removeRecast(recast, RecastResult.USED_ALL_RECASTS);
        }
    }

    @Override
    public void removeRecast(RecastInstance recastInstance, RecastResult recastResult) {
        GuardRecast recast = recasts.remove(recastInstance.getSpellId());
        if (recast != null) {
            onFinished.accept(recast, recastResult);
        }
    }

    @Override
    public void removeAll(RecastResult recastResult) {
        List.copyOf(recasts.values()).forEach(recast -> removeRecast(recast, recastResult));
    }

    @Override
    public void tick(int actualTicks) {
        for (GuardRecast recast : List.copyOf(recasts.values())) {
            recast.passTime(actualTicks);
            if (!recast.isActive()) {
                removeRecast(recast, RecastResult.TIMEOUT);
            }
        }
    }

    @Override
    public ListTag saveNBTData(HolderLookup.Provider provider) {
        ListTag saved = new ListTag();
        active().forEach(recast -> saved.add(recast.serializeNBT(provider)));
        return saved;
    }

    @Override
    public void loadNBTData(ListTag listTag, HolderLookup.Provider provider) {
        recasts.clear();
        for (Tag tag : listTag) {
            GuardRecast recast = GuardRecast.read(provider, (CompoundTag) tag);
            if (recast.isActive()) {
                recasts.put(recast.getSpellId(), recast);
            }
        }
    }

    @Override
    public String toString() {
        return recasts.keySet().toString();
    }
}
