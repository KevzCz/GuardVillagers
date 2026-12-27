package dev.sterner.guardvillagers.common.debug;

import java.util.function.Supplier;
import dev.sterner.guardvillagers.mixin.accessor.MobAccessor;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.goal.GuardEntityMeleeGoal;
import dev.sterner.guardvillagers.common.magic.GuardSpellGoalInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class GuardDebugManager {
    private static final Set<UUID> debugEnabledPlayers = new HashSet<>();
    private static final Map<Integer, UUID> watchedGuards = new HashMap<>();
    
    private static final Map<UUID, UUID> animationDebugGuards = new HashMap<>();
    private static final WeakHashMap<GuardEntity, String> lastGoalSnapshot = new WeakHashMap<>();
    private static final WeakHashMap<GuardEntity, AnimSnapshot> lastAnimSnapshot = new WeakHashMap<>();
    private static final String TARGET_FORMAT = " | target: %s, %.1f blocks";
    private static final String NO_TARGET = " | no target";

    public static void toggleDebug(ServerPlayer player) {
        UUID playerId = player.getUUID();
        if (debugEnabledPlayers.contains(playerId)) {
            debugEnabledPlayers.remove(playerId);
            watchedGuards.remove(playerId.hashCode());
            player.displayClientMessage(Component.literal("Guard debug mode disabled").withStyle(ChatFormatting.RED), false);
        } else {
            debugEnabledPlayers.add(playerId);
            player.displayClientMessage(Component.literal("Guard debug mode enabled").withStyle(ChatFormatting.GREEN), false);
        }
    }

    public static void toggleAnimationDebug(ServerPlayer player, GuardEntity guard) {
        UUID playerId = player.getUUID();
        UUID current = animationDebugGuards.get(playerId);
        if (guard.getUUID().equals(current)) {
            animationDebugGuards.remove(playerId);
            lastAnimSnapshot.remove(guard);
            player.displayClientMessage(Component.literal("Animation debug off for Guard #" + guard.getId()).withStyle(ChatFormatting.RED), false);
            return;
        }
        animationDebugGuards.put(playerId, guard.getUUID());
        lastAnimSnapshot.remove(guard);
        player.displayClientMessage(Component.literal("Animation debug on for Guard #" + guard.getId()
                + " (events only; run again to disable)").withStyle(ChatFormatting.GREEN), false);
        broadcastAnimation(guard, "watching — " + AnimSnapshot.capture(guard).summary(guard), ChatFormatting.GRAY);
    }

    public static boolean isAnimationDebugging(ServerPlayer player, GuardEntity guard) {
        UUID watched = animationDebugGuards.get(player.getUUID());
        return watched != null && watched.equals(guard.getUUID());
    }

    public static boolean hasAnimationDebugWatchers(GuardEntity guard) {
        if (animationDebugGuards.isEmpty()) {
            return false;
        }
        UUID guardId = guard.getUUID();
        return animationDebugGuards.containsValue(guardId);
    }

    public static void setWatchedGuard(ServerPlayer player, GuardEntity guard) {
        if (!debugEnabledPlayers.contains(player.getUUID())) {
            player.displayClientMessage(Component.literal("Enable debug mode first with /guardvillagers debug").withStyle(ChatFormatting.RED), false);
            return;
        }
        watchedGuards.put(player.getUUID().hashCode(), guard.getUUID());
        player.displayClientMessage(Component.literal("Now watching Guard #" + guard.getId()).withStyle(ChatFormatting.YELLOW), false);
    }

    public static GuardEntity getWatchedGuard(ServerPlayer player) {
        UUID watchedId = watchedGuards.get(player.getUUID().hashCode());
        if (watchedId == null) return null;
        var entity = player.serverLevel().getEntity(watchedId);
        return entity instanceof GuardEntity g ? g : null;
    }

    public static boolean isDebugging(ServerPlayer player) {
        return debugEnabledPlayers.contains(player.getUUID());
    }

    public static boolean isWatching(ServerPlayer player, GuardEntity guard) {
        UUID watched = watchedGuards.get(player.getUUID().hashCode());
        return watched != null && watched.equals(guard.getUUID());
    }

    
    public static boolean hasWatchers(GuardEntity guard) {
        if (debugEnabledPlayers.isEmpty()) {
            return false;
        }
        UUID guardId = guard.getUUID();
        for (UUID playerId : debugEnabledPlayers) {
            UUID watched = watchedGuards.get(playerId.hashCode());
            if (watched == null || watched.equals(guardId)) {
                return true;
            }
        }
        return false;
    }

    
    public static void tickAnimationDebug(GuardEntity guard) {
        if (!hasAnimationDebugWatchers(guard)) {
            return;
        }

        AnimSnapshot current = AnimSnapshot.capture(guard);
        AnimSnapshot previous = lastAnimSnapshot.get(guard);
        if (previous == null) {
            lastAnimSnapshot.put(guard, current);
            return;
        }
        if (current.equals(previous)) {
            return;
        }

        for (String event : current.describeTransitions(previous, guard)) {
            broadcastAnimation(guard, event, eventColor(event));
        }
        lastAnimSnapshot.put(guard, current);
    }

    public static void broadcastAnimation(GuardEntity guard, String message, ChatFormatting color) {
        if (guard.level().isClientSide()) {
            return;
        }
        UUID guardId = guard.getUUID();
        for (Map.Entry<UUID, UUID> entry : animationDebugGuards.entrySet()) {
            if (!guardId.equals(entry.getValue())) {
                continue;
            }
            var player = guard.level().getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            player.displayClientMessage(
                    Component.literal("[Anim #" + guard.getId() + "] ").withStyle(ChatFormatting.DARK_GRAY)
                            .append(Component.literal(message).withStyle(color)),
                    false
            );
        }
    }

    private static ChatFormatting eventColor(String event) {
        if (event.startsWith("⚔") || event.startsWith("▶ melee goal")) {
            return ChatFormatting.YELLOW;
        }
        if (event.startsWith("■")) {
            return ChatFormatting.DARK_GRAY;
        }
        if (event.startsWith("▶ CAST") || event.startsWith("▶ spell")) {
            return ChatFormatting.AQUA;
        }
        if (event.startsWith("▶ HOLD") || event.startsWith("▶ SWING")) {
            return ChatFormatting.GREEN;
        }
        if (event.startsWith("▶ RELEASE")) {
            return ChatFormatting.GOLD;
        }
        if (event.startsWith("■ spell") || event.startsWith("■ clips")) {
            return ChatFormatting.GRAY;
        }
        return ChatFormatting.LIGHT_PURPLE;
    }

    @Nullable
    private static String shortAnimId(@Nullable String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }

    private static boolean isGoalRunning(GuardEntity guard, Class<?> goalClass) {
        for (WrappedGoal prioritized : ((MobAccessor) guard).guardvillagers$getGoalSelector().getAvailableGoals()) {
            if (prioritized.isRunning() && goalClass.isInstance(prioritized.getGoal())) {
                return true;
            }
        }
        return false;
    }

    private static final class AnimSnapshot {
        private final String cast;
        private final String hold;
        private final String swing;
        private final String release;
        private final boolean casting;
        private final boolean meleeCast;
        private final int sequence;
        private final String proc;
        private final boolean meleeGoal;
        private final boolean spellMeleeGoal;
        private final boolean handSwinging;

        private AnimSnapshot(
                String cast, String hold, String swing, String release,
                boolean casting, boolean meleeCast, int sequence, String proc,
                boolean meleeGoal, boolean spellMeleeGoal, boolean handSwinging
        ) {
            this.cast = cast;
            this.hold = hold;
            this.swing = swing;
            this.release = release;
            this.casting = casting;
            this.meleeCast = meleeCast;
            this.sequence = sequence;
            this.proc = proc;
            this.meleeGoal = meleeGoal;
            this.spellMeleeGoal = spellMeleeGoal;
            this.handSwinging = handSwinging;
        }

        static AnimSnapshot capture(GuardEntity guard) {
            String procLabel = guard.magic().castProgressLabel();
            return new AnimSnapshot(
                    shortAnimId(guard.getCastAnimationId()),
                    shortAnimId(guard.getCastHoldAnimationId()),
                    shortAnimId(guard.getSwingAnimationId()),
                    shortAnimId(guard.getReleaseAnimationId()),
                    guard.isCastingSpell(),
                    guard.isCastingMeleeSpell(),
                    guard.getAnimationSequence(),
                    procLabel,
                    isGoalRunning(guard, GuardEntityMeleeGoal.class),
                    isGoalRunning(guard, GuardSpellGoalInfo.MeleeSpellGoal.class),
                    guard.swinging
            );
        }

        String summary(GuardEntity guard) {
            return String.format(
                    "t=%d age=%d cast=%s hold=%s swing=%s rel=%s casting=%s seq=%d proc=%s meleeGoal=%s spellGoal=%s",
                    guard.level().getGameTime(), guard.tickCount,
                    label(cast), label(hold), label(swing), label(release),
                    casting, sequence, proc,
                    meleeGoal, spellMeleeGoal
            );
        }

        private static String label(@Nullable String value) {
            return value == null ? "-" : value;
        }

        List<String> describeTransitions(AnimSnapshot prev, GuardEntity guard) {
            List<String> events = new ArrayList<>();
            long tick = guard.level().getGameTime();
            int age = guard.tickCount;

            if (!prev.spellMeleeGoal && spellMeleeGoal) {
                events.add("▶ spell melee goal active (t=" + tick + " age=" + age + ")");
            } else if (prev.spellMeleeGoal && !spellMeleeGoal) {
                events.add("■ spell melee goal stopped (t=" + tick + " age=" + age + ")");
            }

            if (!prev.meleeGoal && meleeGoal) {
                events.add("▶ melee goal active (t=" + tick + " age=" + age + ")");
            } else if (prev.meleeGoal && !meleeGoal) {
                events.add("■ melee goal stopped (t=" + tick + " age=" + age + ")");
            }

            if (!prev.casting && casting) {
                events.add("▶ spell casting began (proc=" + proc + " seq=" + sequence + ")");
            } else if (prev.casting && !casting) {
                events.add("■ spell casting ended (seq=" + sequence + ")");
            }

            if (prev.cast == null && cast != null) {
                events.add("▶ CAST " + cast + " (proc=" + proc + " seq=" + sequence + ")");
            } else if (prev.cast != null && cast == null) {
                events.add("■ CAST ended (was " + prev.cast + ")");
            } else if (!Objects.equals(prev.cast, cast) && cast != null) {
                events.add("▶ CAST " + cast + " (was " + prev.cast + ")");
            }

            if (prev.hold == null && hold != null) {
                events.add("▶ HOLD " + hold + " (seq=" + sequence + ")");
            } else if (prev.hold != null && hold == null) {
                events.add("■ HOLD ended (was " + prev.hold + ")");
            }

            if (prev.swing == null && swing != null) {
                events.add("▶ SWING " + swing + " (seq=" + sequence + ")");
            } else if (prev.swing != null && swing == null) {
                events.add("■ SWING ended (was " + prev.swing + ")");
            } else if (!Objects.equals(prev.swing, swing) && swing != null) {
                events.add("▶ SWING " + swing + " (was " + prev.swing + ")");
            }

            if (prev.release == null && release != null) {
                events.add("▶ RELEASE " + release + " (seq=" + sequence + ")");
            } else if (prev.release != null && release == null) {
                events.add("■ RELEASE ended (was " + prev.release + ")");
            }

            boolean hadClip = prev.cast != null || prev.hold != null || prev.swing != null || prev.release != null;
            boolean hasClip = cast != null || hold != null || swing != null || release != null;
            if (hadClip && !hasClip && !casting) {
                events.add("■ clips cleared → idle (seq=" + sequence + ")");
            }

            if (!prev.handSwinging && handSwinging && !casting && cast == null && hold == null && swing == null) {
                events.add("⚔ vanilla melee weapon swing (t=" + tick + " age=" + age + ")");
            }

            if (events.isEmpty() && sequence != prev.sequence) {
                events.add("seq " + prev.sequence + "→" + sequence
                        + " proc=" + proc
                        + " cast=" + label(cast)
                        + " hold=" + label(hold)
                        + " swing=" + label(swing)
                        + " rel=" + label(release));
            }

            return events;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof AnimSnapshot other)) {
                return false;
            }
            return casting == other.casting
                    && meleeCast == other.meleeCast
                    && sequence == other.sequence
                    && meleeGoal == other.meleeGoal
                    && spellMeleeGoal == other.spellMeleeGoal
                    && handSwinging == other.handSwinging
                    && Objects.equals(cast, other.cast)
                    && Objects.equals(hold, other.hold)
                    && Objects.equals(swing, other.swing)
                    && Objects.equals(release, other.release)
                    && Objects.equals(proc, other.proc);
        }

        @Override
        public int hashCode() {
            return Objects.hash(cast, hold, swing, release, casting, meleeCast, sequence, proc,
                    meleeGoal, spellMeleeGoal, handSwinging);
        }
    }

    
    public static void tickGoalDebug(GuardEntity guard) {
        if (!hasWatchers(guard)) {
            return;
        }

        String snapshot = describeRunningGoals(guard);
        String previous = lastGoalSnapshot.get(guard);
        boolean changed = !Objects.equals(snapshot, previous);
        if (!changed && guard.tickCount % 40 != 0) {
            return;
        }

        lastGoalSnapshot.put(guard, snapshot);
        broadcast(guard, "🎯 Goals: " + snapshot + describeTarget(guard), ChatFormatting.AQUA);
    }

    private static String describeTarget(GuardEntity guard) {
        LivingEntity target = guard.getTarget();
        return target == null
                ? NO_TARGET
                : String.format(Locale.ROOT, TARGET_FORMAT, target.getName().getString(), guard.distanceTo(target));
    }

    private static String describeRunningGoals(GuardEntity guard) {
        StringBuilder sb = new StringBuilder();
        for (WrappedGoal prioritized : ((MobAccessor) guard).guardvillagers$getGoalSelector().getAvailableGoals()) {
            if (!prioritized.isRunning()) {
                continue;
            }
            Goal goal = prioritized.getGoal();
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(goal.getClass().getSimpleName());
            sb.append('@').append(prioritized.getPriority());
            if (goal instanceof GuardSpellGoalInfo spellGoal) {
                String spell = spellGoal.getActiveSpellLabel();
                if (spell != null) {
                    sb.append('[').append(spell).append(']');
                }
            }
        }
        return sb.isEmpty() ? "(none)" : sb.toString();
    }

    public static void broadcast(GuardEntity guard, Supplier<String> message, ChatFormatting color) {
        if (hasWatchers(guard)) {
            broadcast(guard, message.get(), color);
        }
    }

    public static void broadcast(GuardEntity guard, String message, ChatFormatting color) {
        if (guard.level().isClientSide()) return;

        for (UUID playerId : debugEnabledPlayers) {
            var player = guard.level().getServer().getPlayerList().getPlayer(playerId);
            if (player != null) {
                UUID watched = watchedGuards.get(playerId.hashCode());
                if (watched == null || watched.equals(guard.getUUID())) {
                    player.displayClientMessage(
                            Component.literal("[Guard #" + guard.getId() + "] ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(message).withStyle(color)),
                            false
                    );
                }
            }
        }
    }

    

    public static void clearAllCooldowns(GuardEntity guard) {
        guard.magic().clearCooldowns();
    }

    public static void clearCooldown(GuardEntity guard, ResourceLocation spellId) {
        guard.magic().clearCooldown(spellId);
    }

    public static void setCooldown(GuardEntity guard, ResourceLocation spellId, int ticks) {
        guard.magic().setCooldown(spellId, ticks);
    }

    public static Map<ResourceLocation, Integer> getMergedCooldowns(GuardEntity guard) {
        return guard.magic().cooldowns();
    }
}
