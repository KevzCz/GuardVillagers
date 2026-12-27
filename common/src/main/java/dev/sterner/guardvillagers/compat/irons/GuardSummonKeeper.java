package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.capabilities.magic.SummonedEntitiesCastData;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class GuardSummonKeeper {

    private static final String NBT_LEFT_BEHIND = "IronsSummonsLeftBehind";
    private static final int CHECK_INTERVAL_TICKS = 20;
    private static final int LOST_AFTER_TICKS = 200;
    private static final int LEFT_BEHIND_LIMIT = 32;

    private final GuardEntity guard;
    private final GuardRecasts recasts;
    private final Map<UUID, Entity> lastSeen = new HashMap<>();
    private final Map<UUID, Integer> ticksOutOfSight = new HashMap<>();
    private final Set<UUID> leftBehind = new LinkedHashSet<>();
    private int calmTicks;

    GuardSummonKeeper(GuardEntity guard, GuardRecasts recasts) {
        this.guard = guard;
        this.recasts = recasts;
    }

    boolean holds(AbstractSpell spell) {
        return countOf(spell) > 0;
    }

    int countOf(AbstractSpell spell) {
        GuardRecast recast = recasts.activeFor(spell);
        return recast != null && recast.summons() != null ? recast.summons().getSummons().size() : 0;
    }

    boolean hasNothingLeftToFight() {
        int patience = GuardVillagersConfig.summonDismissSeconds * SharedConstants.TICKS_PER_SECOND;
        return patience > 0 && calmTicks >= patience;
    }

    void tick() {
        if (guard.tickCount % CHECK_INTERVAL_TICKS != 0 || !(guard.level() instanceof ServerLevel level)) {
            return;
        }
        leftBehind.removeIf(id -> dismiss(level, id));
        boolean fighting = isFighting(guard);
        boolean holdsAny = false;
        for (GuardRecast recast : recasts.active()) {
            SummonedEntitiesCastData group = recast.summons();
            if (group == null) {
                continue;
            }
            holdsAny = true;
            fighting |= checkGroup(level, recast, group);
            if (group.getSummons().isEmpty()) {
                recasts.removeRecast(recast, RecastResult.USED_ALL_RECASTS);
            }
        }
        calmTicks = fighting || !holdsAny ? 0 : calmTicks + CHECK_INTERVAL_TICKS;
    }

    private boolean checkGroup(ServerLevel level, GuardRecast recast, SummonedEntitiesCastData group) {
        boolean fighting = false;
        for (UUID id : List.copyOf(group.getSummons())) {
            Entity summon = level.getEntity(id);
            if (summon != null) {
                lastSeen.put(id, summon);
                ticksOutOfSight.remove(id);
                claim(summon, recast);
                fighting |= isFighting(summon);
            } else if (isDestroyed(id)) {
                forget(group, id);
            } else if (ticksOutOfSight.merge(id, CHECK_INTERVAL_TICKS, Integer::sum) >= LOST_AFTER_TICKS) {
                leaveBehind(id);
                forget(group, id);
            }
        }
        return fighting;
    }

    private void claim(Entity summon, GuardRecast recast) {
        if (SummonManager.getOwner(summon) == null) {
            SummonManager.setOwner(summon, guard);
            SummonManager.setDuration(summon, recast.getTicksRemaining());
        }
    }

    private boolean isDestroyed(UUID id) {
        Entity summon = lastSeen.get(id);
        return summon != null && summon.getRemovalReason() != null && summon.getRemovalReason().shouldDestroy();
    }

    private void forget(SummonedEntitiesCastData group, UUID id) {
        group.getSummons().remove(id);
        lastSeen.remove(id);
        ticksOutOfSight.remove(id);
    }

    private void leaveBehind(UUID id) {
        leftBehind.add(id);
        if (leftBehind.size() > LEFT_BEHIND_LIMIT) {
            leftBehind.remove(leftBehind.iterator().next());
        }
    }

    private static boolean isFighting(Entity entity) {
        LivingEntity target = entity instanceof Mob mob ? mob.getTarget() : null;
        return target != null && target.isAlive();
    }

    void dismissGroup(SummonedEntitiesCastData group) {
        if (!(guard.level() instanceof ServerLevel level)) {
            return;
        }
        for (UUID id : List.copyOf(group.getSummons())) {
            if (!dismiss(level, id) && !isDestroyed(id)) {
                leaveBehind(id);
            }
            forget(group, id);
        }
    }

    void dismissAll() {
        recasts.removeAll(RecastResult.DEATH);
        if (guard.level() instanceof ServerLevel level) {
            leftBehind.addAll(SummonManager.getSummons(guard));
            leftBehind.removeIf(id -> dismiss(level, id));
        }
    }

    private static boolean dismiss(ServerLevel level, UUID id) {
        for (ServerLevel candidate : level.getServer().getAllLevels()) {
            Entity summon = candidate.getEntity(id);
            if (summon instanceof IMagicSummon magicSummon) {
                magicSummon.onUnSummon();
                return true;
            }
            if (summon != null) {
                summon.discard();
                return true;
            }
        }
        return false;
    }

    void read(CompoundTag nbt) {
        leftBehind.clear();
        for (Tag id : nbt.getList(NBT_LEFT_BEHIND, Tag.TAG_INT_ARRAY)) {
            leftBehind.add(NbtUtils.loadUUID(id));
        }
    }

    void write(CompoundTag nbt) {
        if (leftBehind.isEmpty()) {
            return;
        }
        ListTag ids = new ListTag();
        leftBehind.forEach(id -> ids.add(NbtUtils.createUUID(id)));
        nbt.put(NBT_LEFT_BEHIND, ids);
    }
}
