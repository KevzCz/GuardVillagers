package dev.sterner.guardvillagers.common.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.JsonOps;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.contract.ContractCost;
import dev.sterner.guardvillagers.common.contract.ContractLootRegistry;
import dev.sterner.guardvillagers.common.contract.ContractProgress;
import dev.sterner.guardvillagers.common.contract.ContractTerms;
import dev.sterner.guardvillagers.common.contract.GuardContractComponents;
import dev.sterner.guardvillagers.common.special.SpecialGuardDefinition;
import dev.sterner.guardvillagers.common.special.SpecialGuardRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;

public final class GuardContractCommand {

    private static final int PERMISSION_LEVEL = 2;
    private static final int RGB_MASK = 0xFFFFFF;
    private static final int HEX_RADIX = 16;
    private static final int PERCENT = 100;
    private static final int FIRST_INDEX = 1;
    private static final String HEX_PREFIX = "0x";
    private static final String TAG_PREFIX = "#";
    private static final String GIVE_TEMPLATE = "/give @s %s[%s=%s]";
    private static final String LOOT_TEMPLATE = "/%s %s %s %s %s";

    private static final String LITERAL_CONTRACT = "contract";
    private static final String LITERAL_GIVE = "give";
    private static final String LITERAL_LOOT = "loot";
    private static final String LITERAL_LIST = "list";
    private static final String LITERAL_SET = "set";
    private static final String LITERAL_RESET = "reset";
    private static final String LITERAL_EXPORT = "export";
    private static final String LITERAL_TERM_DAYS = "term_days";
    private static final String LITERAL_USES = "uses";
    private static final String LITERAL_MAX_ACTIVE = "max_active";
    private static final String LITERAL_COOLDOWN_DAYS = "cooldown_days";
    private static final String LITERAL_RIBBON = "ribbon";
    private static final String LITERAL_COST = "cost";
    private static final String LITERAL_FREE = "free";
    private static final String LITERAL_TAG = "tag";
    private static final String LITERAL_NAME = "name";
    private static final String LITERAL_CLEAR = "clear";
    private static final String LITERAL_DIMENSION = "dimension";
    private static final String LITERAL_ADD = "add";
    private static final String TARGET_SELF = "@s";

    private static final String ARG_TARGETS = "targets";
    private static final String ARG_GUARD = "guard";
    private static final String ARG_FILE = "file";
    private static final String ARG_INDEX = "index";
    private static final String ARG_VALUE = "value";
    private static final String ARG_COUNT = "count";
    private static final String ARG_ITEM = "item";
    private static final String ARG_COLOR = "color";
    private static final String ARG_TEXT = "text";
    private static final String ARG_DIMENSION = "dimension";

    private static final String KEY = "commands.guardvillagers.contract.";
    private static final String MSG_NOT_HOLDING = KEY + "not_holding";
    private static final String MSG_UNKNOWN_GUARD = KEY + "unknown_guard";
    private static final String MSG_UNKNOWN_FILE = KEY + "unknown_file";
    private static final String MSG_BAD_INDEX = KEY + "bad_index";
    private static final String MSG_EMPTY_FILE = KEY + "empty_file";
    private static final String MSG_GIVEN = KEY + "given";
    private static final String MSG_UPDATED = KEY + "updated";
    private static final String MSG_RESET = KEY + "reset";
    private static final String MSG_BAD_COLOR = KEY + "bad_color";
    private static final String MSG_LIST_EMPTY = KEY + "list.empty";
    private static final String MSG_LIST_FILE = KEY + "list.file";
    private static final String MSG_LIST_ENTRY = KEY + "list.entry";
    private static final String MSG_EXPORT_GIVE = KEY + "export.give";
    private static final String MSG_EXPORT_JSON = KEY + "export.json";
    private static final String HINT_COPY = KEY + "hint.copy";
    private static final String HINT_GIVE = KEY + "hint.give";

    private GuardContractCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(Commands.literal(GuardVillagers.MODID)
                .then(Commands.literal(LITERAL_CONTRACT)
                        .requires(source -> source.hasPermission(PERMISSION_LEVEL))
                        .then(giveNode())
                        .then(lootNode())
                        .then(Commands.literal(LITERAL_LIST).executes(GuardContractCommand::list))
                        .then(setNode())
                        .then(Commands.literal(LITERAL_RESET).executes(GuardContractCommand::reset))
                        .then(Commands.literal(LITERAL_EXPORT).executes(GuardContractCommand::export))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> giveNode() {
        return Commands.literal(LITERAL_GIVE)
                .then(Commands.argument(ARG_TARGETS, EntityArgument.players())
                        .then(Commands.argument(ARG_GUARD, ResourceLocationArgument.id())
                                .suggests(GuardContractCommand::suggestGuards)
                                .executes(context -> give(context, terms -> terms))
                                .then(Commands.argument(LITERAL_TERM_DAYS, IntegerArgumentType.integer(1))
                                        .executes(context -> give(context, terms -> terms
                                                .withTermDays(IntegerArgumentType.getInteger(context, LITERAL_TERM_DAYS))))
                                        .then(Commands.argument(LITERAL_USES, IntegerArgumentType.integer(0))
                                                .executes(context -> give(context, terms -> terms
                                                        .withTermDays(IntegerArgumentType.getInteger(context, LITERAL_TERM_DAYS))
                                                        .withUses(IntegerArgumentType.getInteger(context, LITERAL_USES))))
                                                .then(Commands.argument(LITERAL_MAX_ACTIVE, IntegerArgumentType.integer(1))
                                                        .executes(context -> give(context, terms -> terms
                                                                .withTermDays(IntegerArgumentType.getInteger(context, LITERAL_TERM_DAYS))
                                                                .withUses(IntegerArgumentType.getInteger(context, LITERAL_USES))
                                                                .withMaxActive(IntegerArgumentType.getInteger(context, LITERAL_MAX_ACTIVE)))))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> lootNode() {
        return Commands.literal(LITERAL_LOOT)
                .then(Commands.argument(ARG_TARGETS, EntityArgument.players())
                        .then(Commands.argument(ARG_FILE, ResourceLocationArgument.id())
                                .suggests(GuardContractCommand::suggestFiles)
                                .executes(context -> loot(context, null))
                                .then(Commands.argument(ARG_INDEX, IntegerArgumentType.integer(FIRST_INDEX))
                                        .executes(context -> loot(context, IntegerArgumentType.getInteger(context, ARG_INDEX))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> setNode() {
        return Commands.literal(LITERAL_SET)
                .then(intField(LITERAL_TERM_DAYS, 1, ContractTerms::withTermDays))
                .then(intField(LITERAL_USES, 0, ContractTerms::withUses))
                .then(intField(LITERAL_MAX_ACTIVE, 1, ContractTerms::withMaxActive))
                .then(intField(LITERAL_COOLDOWN_DAYS, 0, ContractTerms::withCooldownDays))
                .then(Commands.literal(LITERAL_RIBBON)
                        .then(Commands.argument(ARG_COLOR, StringArgumentType.word())
                                .suggests(GuardContractCommand::suggestColors)
                                .executes(GuardContractCommand::setRibbon)))
                .then(Commands.literal(LITERAL_COST)
                        .then(Commands.literal(LITERAL_FREE)
                                .executes(context -> edit(context, LITERAL_COST, terms -> terms.withCost(ContractCost.FREE))))
                        .then(Commands.argument(ARG_COUNT, IntegerArgumentType.integer(1))
                                .then(Commands.argument(ARG_ITEM, ResourceLocationArgument.id())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                                        .executes(context -> setCost(context, ResourceLocationArgument.getId(context, ARG_ITEM).toString())))
                                .then(Commands.literal(LITERAL_TAG)
                                        .then(Commands.argument(ARG_ITEM, ResourceLocationArgument.id())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                                        BuiltInRegistries.ITEM.getTagNames().map(tag -> tag.location()), builder))
                                                .executes(context -> setCost(context,
                                                        TAG_PREFIX + ResourceLocationArgument.getId(context, ARG_ITEM)))))))
                .then(Commands.literal(LITERAL_NAME)
                        .then(Commands.literal(LITERAL_CLEAR)
                                .executes(context -> edit(context, LITERAL_NAME, terms -> terms.withName(Optional.empty()))))
                        .then(Commands.argument(ARG_TEXT, StringArgumentType.greedyString())
                                .executes(context -> edit(context, LITERAL_NAME, terms -> terms
                                        .withName(Optional.of(StringArgumentType.getString(context, ARG_TEXT)))))))
                .then(Commands.literal(LITERAL_DIMENSION)
                        .then(Commands.literal(LITERAL_CLEAR)
                                .executes(context -> edit(context, LITERAL_DIMENSION, terms -> terms.withDimensions(List.of()))))
                        .then(Commands.literal(LITERAL_ADD)
                                .then(Commands.argument(ARG_DIMENSION, ResourceLocationArgument.id())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                                context.getSource().getServer().levelKeys().stream().map(ResourceKey::location), builder))
                                        .executes(GuardContractCommand::addDimension))));
    }

    private interface IntSetter {
        ContractTerms apply(ContractTerms terms, int value);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> intField(String field, int min, IntSetter setter) {
        return Commands.literal(field)
                .then(Commands.argument(ARG_VALUE, IntegerArgumentType.integer(min))
                        .executes(context -> edit(context, field,
                                terms -> setter.apply(terms, IntegerArgumentType.getInteger(context, ARG_VALUE)))));
    }

    private static int give(CommandContext<CommandSourceStack> context, UnaryOperator<ContractTerms> customize)
            throws CommandSyntaxException {
        ResourceLocation guard = ResourceLocationArgument.getId(context, ARG_GUARD);
        if (SpecialGuardRegistry.INSTANCE.get(guard).isEmpty()) {
            context.getSource().sendFailure(Component.translatable(MSG_UNKNOWN_GUARD, guard.toString()));
            return 0;
        }
        return deliver(context, customize.apply(ContractTerms.of(guard)));
    }

    private static int loot(CommandContext<CommandSourceStack> context, Integer index) throws CommandSyntaxException {
        ResourceLocation file = ResourceLocationArgument.getId(context, ARG_FILE);
        Optional<ContractLootRegistry.Rule> rule = ContractLootRegistry.INSTANCE.get(file);
        if (rule.isEmpty()) {
            context.getSource().sendFailure(Component.translatable(MSG_UNKNOWN_FILE, file.toString()));
            return 0;
        }
        List<ContractLootRegistry.WeightedContract> contracts = rule.get().contracts();
        if (contracts.isEmpty()) {
            context.getSource().sendFailure(Component.translatable(MSG_EMPTY_FILE, file.toString()));
            return 0;
        }
        if (index == null) {
            Optional<ContractTerms> picked = ContractLootRegistry.pick(contracts, context.getSource().getLevel().getRandom());
            return picked.isPresent() ? deliver(context, picked.get()) : 0;
        }
        if (index > contracts.size()) {
            context.getSource().sendFailure(Component.translatable(MSG_BAD_INDEX, file.toString(), index, contracts.size()));
            return 0;
        }
        return deliver(context, contracts.get(index - FIRST_INDEX).terms());
    }

    private static int deliver(CommandContext<CommandSourceStack> context, ContractTerms terms) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, ARG_TARGETS);
        for (ServerPlayer player : targets) {
            ItemStack stack = new ItemStack(GuardVillagers.CONTRACT);
            stack.set(GuardContractComponents.CONTRACT_TERMS, terms);
            player.getInventory().placeItemBackInInventory(stack);
        }
        context.getSource().sendSuccess(() -> Component.translatable(MSG_GIVEN, targets.size(), terms.displayName()), true);
        return targets.size();
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        List<ContractLootRegistry.Rule> rules = ContractLootRegistry.INSTANCE.all();
        if (rules.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.translatable(MSG_LIST_EMPTY), false);
            return 0;
        }
        for (ContractLootRegistry.Rule rule : rules) {
            context.getSource().sendSuccess(() -> Component.translatable(MSG_LIST_FILE, rule.id().toString(),
                    Math.round(rule.chance() * PERCENT), rule.lootTables().size()).withStyle(ChatFormatting.GOLD), false);
            List<ContractLootRegistry.WeightedContract> contracts = rule.contracts();
            for (int i = 0; i < contracts.size(); i++) {
                int index = i + FIRST_INDEX;
                ContractLootRegistry.WeightedContract contract = contracts.get(i);
                String command = String.format(Locale.ROOT, LOOT_TEMPLATE, GuardVillagers.MODID, LITERAL_CONTRACT + " " + LITERAL_LOOT,
                        TARGET_SELF, rule.id(), index);
                MutableComponent line = Component.translatable(MSG_LIST_ENTRY, index, contract.terms().displayName(), contract.weight())
                        .withStyle(style -> style
                                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(HINT_GIVE))));
                context.getSource().sendSuccess(() -> line, false);
            }
        }
        return rules.size();
    }

    private static int setRibbon(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String raw = StringArgumentType.getString(context, ARG_COLOR);
        Optional<Integer> color = parseColor(raw);
        if (color.isEmpty()) {
            context.getSource().sendFailure(Component.translatable(MSG_BAD_COLOR, raw));
            return 0;
        }
        return edit(context, LITERAL_RIBBON, terms -> terms.withRibbon(color.get()));
    }

    private static int setCost(CommandContext<CommandSourceStack> context, String entry) throws CommandSyntaxException {
        int count = IntegerArgumentType.getInteger(context, ARG_COUNT);
        return edit(context, LITERAL_COST, terms -> terms.withCost(new ContractCost(List.of(entry), count)));
    }

    private static int addDimension(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ResourceLocation dimension = ResourceLocationArgument.getId(context, ARG_DIMENSION);
        return edit(context, LITERAL_DIMENSION, terms -> {
            List<ResourceLocation> dimensions = new ArrayList<>(terms.dimensions());
            if (!dimensions.contains(dimension)) {
                dimensions.add(dimension);
            }
            return terms.withDimensions(dimensions);
        });
    }

    private static int edit(CommandContext<CommandSourceStack> context, String field, UnaryOperator<ContractTerms> change)
            throws CommandSyntaxException {
        ItemStack stack = heldContract(context);
        if (stack == null) {
            return 0;
        }
        ContractTerms terms = change.apply(stack.get(GuardContractComponents.CONTRACT_TERMS));
        stack.set(GuardContractComponents.CONTRACT_TERMS, terms);
        context.getSource().sendSuccess(() -> Component.translatable(MSG_UPDATED, field), false);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ItemStack stack = heldContract(context);
        if (stack == null) {
            return 0;
        }
        ContractProgress progress = stack.get(GuardContractComponents.CONTRACT_PROGRESS);
        if (progress != null) {
            stack.set(GuardContractComponents.CONTRACT_PROGRESS, progress.reset());
        }
        context.getSource().sendSuccess(() -> Component.translatable(MSG_RESET), false);
        return 1;
    }

    private static int export(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ItemStack stack = heldContract(context);
        if (stack == null) {
            return 0;
        }
        ContractTerms terms = stack.get(GuardContractComponents.CONTRACT_TERMS);
        String snbt = ContractTerms.CODEC.encodeStart(NbtOps.INSTANCE, terms).getOrThrow().getAsString();
        String give = String.format(Locale.ROOT, GIVE_TEMPLATE, BuiltInRegistries.ITEM.getKey(GuardVillagers.CONTRACT.get()),
                BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(GuardContractComponents.CONTRACT_TERMS), snbt);
        JsonElement encoded = ContractTerms.CODEC.encodeStart(JsonOps.INSTANCE, terms).getOrThrow();
        JsonObject entry = new JsonObject();
        entry.add(ContractLootRegistry.KEY_WEIGHT, new JsonPrimitive(ContractLootRegistry.DEFAULT_WEIGHT));
        encoded.getAsJsonObject().entrySet().forEach(field -> entry.add(field.getKey(), field.getValue()));
        context.getSource().sendSuccess(() -> Component.translatable(MSG_EXPORT_GIVE, copyable(give)), false);
        context.getSource().sendSuccess(() -> Component.translatable(MSG_EXPORT_JSON, copyable(entry.toString())), false);
        return 1;
    }

    private static Component copyable(String value) {
        return Component.literal(value).withStyle(style -> style
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, value))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(HINT_COPY))));
    }

    private static ItemStack heldContract(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(GuardVillagers.CONTRACT) || !stack.has(GuardContractComponents.CONTRACT_TERMS)) {
            context.getSource().sendFailure(Component.translatable(MSG_NOT_HOLDING));
            return null;
        }
        return stack;
    }

    private static Optional<Integer> parseColor(String raw) {
        DyeColor dye = DyeColor.byName(raw.toLowerCase(Locale.ROOT), null);
        if (dye != null) {
            return Optional.of(dye.getTextureDiffuseColor() & RGB_MASK);
        }
        try {
            String lower = raw.toLowerCase(Locale.ROOT);
            int value = lower.startsWith(HEX_PREFIX)
                    ? Integer.parseInt(lower.substring(HEX_PREFIX.length()), HEX_RADIX)
                    : Integer.parseInt(lower);
            return Optional.of(value & RGB_MASK);
        } catch (NumberFormatException error) {
            return Optional.empty();
        }
    }

    private static CompletableFuture<Suggestions> suggestGuards(CommandContext<CommandSourceStack> context,
                                                                SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(
                SpecialGuardRegistry.INSTANCE.all().stream().map(SpecialGuardDefinition::id), builder);
    }

    private static CompletableFuture<Suggestions> suggestFiles(CommandContext<CommandSourceStack> context,
                                                               SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(
                ContractLootRegistry.INSTANCE.all().stream().map(ContractLootRegistry.Rule::id), builder);
    }

    private static CompletableFuture<Suggestions> suggestColors(CommandContext<CommandSourceStack> context,
                                                                SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(Arrays.stream(DyeColor.values()).map(DyeColor::getName), builder);
    }
}
