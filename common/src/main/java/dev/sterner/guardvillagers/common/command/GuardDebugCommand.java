package dev.sterner.guardvillagers.common.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.special.GuardEffectiveConfig;
import dev.sterner.guardvillagers.common.entity.GrantedSpell;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import dev.sterner.guardvillagers.common.magic.GuardMagicBrain;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.special.SpecialGuardDefinition;
import dev.sterner.guardvillagers.common.special.SpecialGuardRegistry;
import dev.sterner.guardvillagers.common.special.SpecialGuardSpawner;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class GuardDebugCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess, Commands.CommandSelection environment) {
        dispatcher.register(
                Commands.literal("guardvillagers")
                        .then(Commands.literal("debug")
                                .executes(GuardDebugCommand::toggleDebug)
                        )
                        .then(Commands.literal("watch")
                                .then(Commands.argument("guard", EntityArgument.entity())
                                        .executes(GuardDebugCommand::watchGuard)
                                )
                        )
                        .then(Commands.literal("animation_debug")
                                .then(Commands.argument("guard", EntityArgument.entity())
                                        .executes(GuardDebugCommand::toggleAnimationDebug)
                                )
                        )
                        .then(Commands.literal("cooldown")
                                .then(Commands.literal("list")
                                        .executes(GuardDebugCommand::cooldownList)
                                )
                                .then(Commands.literal("clear")
                                        .executes(GuardDebugCommand::cooldownClear)
                                )
                                .then(Commands.literal("reset")
                                        .then(Commands.argument("spell", StringArgumentType.string())
                                                .executes(GuardDebugCommand::cooldownReset)
                                        )
                                )
                                .then(Commands.literal("set")
                                        .then(Commands.argument("spell", StringArgumentType.string())
                                                .then(Commands.argument("ticks", IntegerArgumentType.integer(0))
                                                        .executes(GuardDebugCommand::cooldownSet)
                                                )
                                        )
                                )
                        )
                        .then(Commands.literal("reputation")
                                .executes(GuardDebugCommand::showReputation)
                        )
                        .then(Commands.literal("special")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("list")
                                        .executes(GuardDebugCommand::listSpecialGuards))
                                .then(Commands.literal("summon")
                                        .then(Commands.argument("type", ResourceLocationArgument.id())
                                                .suggests(GuardDebugCommand::suggestSpecialGuardTypes)
                                                .executes(GuardDebugCommand::summonSpecialGuard))))
                        .then(Commands.literal("spell")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("grant")
                                        .then(Commands.argument("guard", EntityArgument.entity())
                                                .then(Commands.argument("spell", ResourceLocationArgument.id())
                                                        .suggests(GuardDebugCommand::suggestSpells)
                                                        .executes(context -> grantSpell(context, false))
                                                        .then(Commands.argument("passive_only", BoolArgumentType.bool())
                                                                .executes(context -> grantSpell(
                                                                        context,
                                                                        BoolArgumentType.getBool(context, "passive_only")))))))
                                .then(Commands.literal("revoke")
                                        .then(Commands.argument("guard", EntityArgument.entity())
                                                .then(Commands.argument("spell", ResourceLocationArgument.id())
                                                        .suggests(GuardDebugCommand::suggestGrantedSpells)
                                                        .executes(GuardDebugCommand::revokeSpell))))
                                .then(Commands.literal("clear")
                                        .then(Commands.argument("guard", EntityArgument.entity())
                                                .executes(GuardDebugCommand::clearGrantedSpells)))
                                .then(Commands.literal("list")
                                        .then(Commands.argument("guard", EntityArgument.entity())
                                                .executes(GuardDebugCommand::listGuardSpells))))
        );
    }

    private static int toggleDebug(CommandContext<CommandSourceStack> context) {
        if (context.getSource().getEntity() instanceof ServerPlayer player) {
            GuardDebugManager.toggleDebug(player);
            return 1;
        }
        return 0;
    }

    private static int toggleAnimationDebug(CommandContext<CommandSourceStack> context) {
        try {
            var entity = EntityArgument.getEntity(context, "guard");
            if (entity instanceof GuardEntity guard) {
                if (context.getSource().getEntity() instanceof ServerPlayer player) {
                    GuardDebugManager.toggleAnimationDebug(player, guard);
                    return 1;
                }
            } else {
                context.getSource().sendFailure(Component.literal("Target is not a Guard"));
            }
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Failed to get guard: " + e.getMessage()));
        }
        return 0;
    }

    private static int watchGuard(CommandContext<CommandSourceStack> context) {
        try {
            var entity = EntityArgument.getEntity(context, "guard");
            if (entity instanceof GuardEntity guard) {
                if (context.getSource().getEntity() instanceof ServerPlayer player) {
                    GuardDebugManager.setWatchedGuard(player, guard);
                    return 1;
                }
            } else {
                context.getSource().sendFailure(Component.literal("Target is not a Guard"));
            }
        } catch (Exception e) {
            context.getSource().sendFailure(Component.literal("Failed to get guard: " + e.getMessage()));
        }
        return 0;
    }

    

    private static GuardEntity requireWatchedGuard(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) return null;
        GuardEntity guard = GuardDebugManager.getWatchedGuard(player);
        if (guard == null) {
            context.getSource().sendFailure(Component.literal("No guard being watched. Use /guardvillagers watch <guard> first.").withStyle(ChatFormatting.RED));
        }
        return guard;
    }

    private static int showReputation(CommandContext<CommandSourceStack> context) {
        ServerLevel world = context.getSource().getLevel();
        Vec3 pos = context.getSource().getPosition();
        AABB box = AABB.ofSize(pos, 64, 32, 64);

        List<GuardEntity> guards = world.getEntitiesOfClass(GuardEntity.class, box, g -> g.isAlive());
        List<Player> players = world.getEntitiesOfClass(Player.class, box, p -> !p.isSpectator());

        if (guards.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal("No guards within 32 blocks.").withStyle(ChatFormatting.YELLOW), false);
            return 0;
        }

        for (GuardEntity guard : guards) {
            int guardId = guard.getId();
            context.getSource().sendSuccess(() ->
                    Component.literal("Guard #" + guardId + ":").withStyle(ChatFormatting.AQUA), false);
            for (Player p : players) {
                int rep = guard.getPlayerEntityReputation(p);
                boolean hotv = p.hasEffect(MobEffects.HERO_OF_THE_VILLAGE);
                boolean canGui = guard.playerHasHeroInteractionAccess(p)
                        && rep >= GuardEffectiveConfig.reputationRequirement(guard);
                ChatFormatting color = rep >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED;
                String flags = (hotv ? " [HOTV]" : "") + (canGui ? " [GUI]" : "");
                context.getSource().sendSuccess(() ->
                        Component.literal("  " + p.getName().getString() + ": " + rep + flags).withStyle(color), false);
            }
        }
        return 1;
    }

    private static int cooldownList(CommandContext<CommandSourceStack> context) {
        GuardEntity guard = requireWatchedGuard(context);
        if (guard == null) return 0;

        Map<ResourceLocation, Integer> cooldowns = GuardDebugManager.getMergedCooldowns(guard);
        long worldTick = guard.level().getGameTime();
        if (cooldowns.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal("[Guard #" + guard.getId() + "] No active cooldowns (world tick " + worldTick + ")").withStyle(ChatFormatting.GREEN), false);
        } else {
            context.getSource().sendSuccess(() -> Component.literal("[Guard #" + guard.getId() + "] Cooldowns (world tick " + worldTick + "):").withStyle(ChatFormatting.AQUA), false);
            cooldowns.forEach((id, ticks) -> {
                if (ticks > 0) {
                    long readyAt = worldTick + ticks;
                    String seconds = String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0);
                    context.getSource().sendSuccess(() ->
                            Component.literal("  " + id + " → " + ticks + " ticks left, ready at tick " + readyAt + " (~" + seconds + "s)").withStyle(ChatFormatting.WHITE), false);
                }
            });
        }
        return 1;
    }

    private static int cooldownClear(CommandContext<CommandSourceStack> context) {
        GuardEntity guard = requireWatchedGuard(context);
        if (guard == null) return 0;

        GuardDebugManager.clearAllCooldowns(guard);
        context.getSource().sendSuccess(() ->
                Component.literal("[Guard #" + guard.getId() + "] All spell cooldowns cleared").withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int cooldownReset(CommandContext<CommandSourceStack> context) {
        GuardEntity guard = requireWatchedGuard(context);
        if (guard == null) return 0;

        String spellStr = StringArgumentType.getString(context, "spell");
        ResourceLocation spellId = ResourceLocation.tryParse(spellStr);
        if (spellId == null) {
            context.getSource().sendFailure(Component.literal("Invalid spell identifier: " + spellStr));
            return 0;
        }

        GuardDebugManager.clearCooldown(guard, spellId);
        context.getSource().sendSuccess(() ->
                Component.literal("[Guard #" + guard.getId() + "] Cooldown cleared for " + spellId).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int cooldownSet(CommandContext<CommandSourceStack> context) {
        GuardEntity guard = requireWatchedGuard(context);
        if (guard == null) return 0;

        String spellStr = StringArgumentType.getString(context, "spell");
        int ticks = IntegerArgumentType.getInteger(context, "ticks");
        ResourceLocation spellId = ResourceLocation.tryParse(spellStr);
        if (spellId == null) {
            context.getSource().sendFailure(Component.literal("Invalid spell identifier: " + spellStr));
            return 0;
        }

        GuardDebugManager.setCooldown(guard, spellId, ticks);
        context.getSource().sendSuccess(() ->
                Component.literal("[Guard #" + guard.getId() + "] Cooldown for " + spellId + " set to " + ticks + " ticks").withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    @Nullable
    private static GuardEntity resolveGuard(CommandContext<CommandSourceStack> context) {
        try {
            if (EntityArgument.getEntity(context, "guard") instanceof GuardEntity guard) {
                return guard;
            }
            context.getSource().sendFailure(Component.literal("Target is not a Guard"));
        } catch (Exception error) {
            context.getSource().sendFailure(Component.literal("Failed to get guard: " + error.getMessage()));
        }
        return null;
    }

    private static int grantSpell(CommandContext<CommandSourceStack> context, boolean passiveOnly) {
        GuardEntity guard = resolveGuard(context);
        if (guard == null) {
            return 0;
        }
        ResourceLocation spellId = ResourceLocationArgument.getId(context, "spell");
        if (!(guard.level() instanceof ServerLevel serverLevel) || !GuardMagic.engine().isKnownSpell(serverLevel, spellId)) {
            context.getSource().sendFailure(Component.literal("No such spell: " + spellId));
            return 0;
        }
        if (!guard.grantSpell(new GrantedSpell(spellId, passiveOnly))) {
            context.getSource().sendFailure(
                    Component.literal("Guard #" + guard.getId() + " already has " + spellId + " granted"));
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("[Guard #" + guard.getId() + "] Granted " + spellId
                        + (passiveOnly ? " (passive only)" : ""))
                        .withStyle(ChatFormatting.GREEN),
                true);
        return 1;
    }

    private static int revokeSpell(CommandContext<CommandSourceStack> context) {
        GuardEntity guard = resolveGuard(context);
        if (guard == null) {
            return 0;
        }
        ResourceLocation spellId = ResourceLocationArgument.getId(context, "spell");
        if (!guard.revokeSpell(spellId)) {
            context.getSource().sendFailure(
                    Component.literal("Guard #" + guard.getId() + " has no granted spell " + spellId));
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("[Guard #" + guard.getId() + "] Revoked " + spellId)
                        .withStyle(ChatFormatting.YELLOW),
                true);
        return 1;
    }

    private static int clearGrantedSpells(CommandContext<CommandSourceStack> context) {
        GuardEntity guard = resolveGuard(context);
        if (guard == null) {
            return 0;
        }
        int removed = guard.clearGrantedSpells();
        context.getSource().sendSuccess(
                () -> Component.literal("[Guard #" + guard.getId() + "] Cleared " + removed + " granted spell(s)")
                        .withStyle(removed > 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY),
                true);
        return removed;
    }

    private static int listGuardSpells(CommandContext<CommandSourceStack> context) {
        GuardEntity guard = resolveGuard(context);
        if (guard == null) {
            return 0;
        }
        List<GuardMagicBrain.SpellListing> all = guard.magic().listSpells();
        if (all.isEmpty()) {
            context.getSource().sendSuccess(
                    () -> Component.literal("[Guard #" + guard.getId() + "] Knows no spells")
                            .withStyle(ChatFormatting.YELLOW),
                    false);
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("[Guard #" + guard.getId() + "] Spells (" + all.size() + "):")
                        .withStyle(ChatFormatting.AQUA),
                false);
        for (GuardMagicBrain.SpellListing spell : all) {
            ChatFormatting color = spell.granted()
                    ? ChatFormatting.LIGHT_PURPLE
                    : ChatFormatting.WHITE;
            String line = "  " + spell.spellId()
                    + "  " + spell.category()
                    + "  " + spell.source();
            context.getSource().sendSuccess(() -> Component.literal(line).withStyle(color), false);
        }
        return all.size();
    }

    private static CompletableFuture<Suggestions> suggestSpells(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        return SharedSuggestionProvider.suggestResource(
                GuardMagic.engine().spellIds(context.getSource().getLevel()),
                builder
        );
    }

    private static CompletableFuture<Suggestions> suggestGrantedSpells(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        GuardEntity guard;
        try {
            guard = EntityArgument.getEntity(context, "guard") instanceof GuardEntity found ? found : null;
        } catch (Exception error) {
            guard = null;
        }
        if (guard == null) {
            return Suggestions.empty();
        }
        return SharedSuggestionProvider.suggestResource(
                guard.getGrantedSpells().stream().map(GrantedSpell::spellId).toList(),
                builder
        );
    }

    private static CompletableFuture<Suggestions> suggestSpecialGuardTypes(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        return SharedSuggestionProvider.suggestResource(
                SpecialGuardRegistry.INSTANCE.all().stream().map(SpecialGuardDefinition::id).toList(),
                builder
        );
    }

    private static int listSpecialGuards(CommandContext<CommandSourceStack> context) {
        var definitions = SpecialGuardRegistry.INSTANCE.all();
        if (definitions.isEmpty()) {
            context.getSource().sendSuccess(
                    () -> Component.literal("No special guard definitions loaded.").withStyle(ChatFormatting.YELLOW),
                    false
            );
            return 0;
        }

        context.getSource().sendSuccess(
                () -> Component.literal("Loaded special guards (" + definitions.size() + "):").withStyle(ChatFormatting.AQUA),
                false
        );
        for (SpecialGuardDefinition definition : definitions) {
            String name = definition.displayName() != null ? definition.displayName() : definition.id().toString();
            context.getSource().sendSuccess(
                    () -> Component.literal("  " + definition.id() + " — " + name + " (weight " + definition.spawnWeight() + ")")
                            .withStyle(ChatFormatting.GRAY),
                    false
            );
        }
        return definitions.size();
    }

    private static int summonSpecialGuard(CommandContext<CommandSourceStack> context) {
        ResourceLocation typeId = ResourceLocationArgument.getId(context, "type");
        SpecialGuardDefinition definition = SpecialGuardRegistry.INSTANCE.get(typeId).orElse(null);
        if (definition == null) {
            context.getSource().sendFailure(Component.literal("Unknown special guard type: " + typeId));
            return 0;
        }

        ServerLevel world = context.getSource().getLevel();
        Vec3 pos = context.getSource().getPosition();
        float yaw = context.getSource().getRotation().y;

        GuardEntity guard = SpecialGuardSpawner.spawn(world, definition, BlockPos.containing(pos), yaw, MobSpawnType.COMMAND);
        if (guard == null) {
            context.getSource().sendFailure(Component.literal("Failed to spawn special guard: " + typeId));
            return 0;
        }

        context.getSource().sendSuccess(
                () -> Component.literal("Spawned special guard ")
                        .withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(typeId.toString()).withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" (entity #" + guard.getId() + ")").withStyle(ChatFormatting.GRAY)),
                true
        );
        return 1;
    }
}