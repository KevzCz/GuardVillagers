package dev.sterner.guardvillagers.common.contract;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.special.GuardHiring;
import dev.sterner.guardvillagers.common.special.SpecialGuardDefinition;
import dev.sterner.guardvillagers.common.special.SpecialGuardSpawner;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public class ContractItem extends Item {

    public static final long TICKS_PER_DAY = 24000L;
    private static final long TICKS_PER_MINUTE = 1200L;
    private static final int SYNC_INTERVAL_TICKS = 20;
    private static final int SUMMON_DISTANCE = 2;
    private static final int SUMMON_SEARCH_RADIUS = 3;
    private static final int SUMMON_PARTICLES = 20;
    private static final double PARTICLE_SPREAD = 0.4D;
    private static final double PARTICLE_HEIGHT = 1.0D;
    private static final float SOUND_VOLUME = 1.0F;
    private static final float SOUND_PITCH = 1.0F;
    private static final float HALF_TURN = 180.0F;
    private static final double BLOCK_CENTER = 0.5D;

    private static final String KEY = "item.guardvillagers.contract.";
    private static final String MSG_DISABLED = KEY + "disabled";
    private static final String MSG_BLANK = KEY + "blank";
    private static final String MSG_WRONG_PLACE = KEY + "wrong_place";
    private static final String MSG_SPENT = KEY + "spent";
    private static final String MSG_COOLING = KEY + "cooling";
    private static final String MSG_GLOBAL_CAP = KEY + "global_cap";
    private static final String MSG_RECALLED = KEY + "recalled";
    private static final String MSG_INVALID = KEY + "invalid";
    private static final String MSG_NO_ROOM = KEY + "no_room";
    private static final String MSG_COST = KEY + "cost";
    private static final String MSG_SUMMONED = KEY + "summoned";
    private static final String TIP_GUARD = KEY + "tooltip.guard";
    private static final String TIP_TERM = KEY + "tooltip.term";
    private static final String TIP_COST = KEY + "tooltip.cost";
    private static final String TIP_FREE = KEY + "tooltip.free";
    private static final String TIP_USES = KEY + "tooltip.uses";
    private static final String TIP_UNLIMITED = KEY + "tooltip.unlimited";
    private static final String TIP_MAX_ACTIVE = KEY + "tooltip.max_active";
    private static final String TIP_COOLDOWN = KEY + "tooltip.cooldown";
    private static final String TIP_ACTIVE = KEY + "tooltip.active";
    private static final String TIP_SPENT = KEY + "tooltip.spent";
    private static final String TIP_BLANK = KEY + "tooltip.blank";

    public ContractItem(Properties settings) {
        super(settings);
    }

    public static ItemStack of(ContractTerms terms) {
        ItemStack stack = new ItemStack(GuardVillagers.CONTRACT);
        stack.set(GuardContractComponents.CONTRACT_TERMS, terms);
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (!(world instanceof ServerLevel serverWorld) || !(user instanceof ServerPlayer player)) {
            return InteractionResultHolder.sidedSuccess(stack, world.isClientSide());
        }
        if (!GuardVillagersConfig.contractsEnabled) {
            return fail(player, stack, Component.translatable(MSG_DISABLED));
        }
        ContractTerms terms = stack.get(GuardContractComponents.CONTRACT_TERMS);
        if (terms == null) {
            return fail(player, stack, Component.translatable(MSG_BLANK));
        }
        if (!terms.dimensions().isEmpty() && !terms.dimensions().contains(serverWorld.dimension().location())) {
            return fail(player, stack, Component.translatable(MSG_WRONG_PLACE));
        }

        ContractProgress progress = stack.getOrDefault(GuardContractComponents.CONTRACT_PROGRESS, ContractProgress.fresh());
        SummonedGuardState state = SummonedGuardState.get(serverWorld.getServer());
        long now = serverWorld.getGameTime();
        List<UUID> ownGuards = state.guardsFor(progress.contractId(), now);

        if (ownGuards.size() >= Math.max(1, terms.maxActive())) {
            int recalled = recall(serverWorld, player, ownGuards);
            player.displayClientMessage(Component.translatable(MSG_RECALLED, recalled), true);
            return InteractionResultHolder.success(stack);
        }
        if (progress.isSpent(terms)) {
            return fail(player, stack, Component.translatable(MSG_SPENT));
        }
        if (now < progress.cooldownUntil()) {
            long minutes = Math.max(1L, Math.ceilDiv(progress.cooldownUntil() - now, TICKS_PER_MINUTE));
            return fail(player, stack, Component.translatable(MSG_COOLING, minutes));
        }
        if (state.activeFor(player.getUUID(), now) >= GuardVillagersConfig.maxSummonedGuards) {
            return fail(player, stack, Component.translatable(MSG_GLOBAL_CAP, GuardVillagersConfig.maxSummonedGuards));
        }
        Optional<SpecialGuardDefinition> definition = terms.resolve();
        if (definition.isEmpty()) {
            return fail(player, stack, Component.translatable(MSG_INVALID));
        }
        ContractCost cost = terms.cost();
        if (!cost.isFree() && !GuardHiring.canAffordItems(player, cost.items(), cost.count())) {
            return fail(player, stack, Component.translatable(MSG_COST, cost.count(), GuardHiring.describe(cost.items())));
        }
        BlockPos spawnPos = findSpawnPos(serverWorld, player);
        if (spawnPos == null) {
            return fail(player, stack, Component.translatable(MSG_NO_ROOM));
        }
        GuardEntity guard = SpecialGuardSpawner.spawn(serverWorld, definition.get(), spawnPos,
                player.getYRot() + HALF_TURN, MobSpawnType.MOB_SUMMONED);
        if (guard == null) {
            return fail(player, stack, Component.translatable(MSG_INVALID));
        }
        if (!cost.isFree()) {
            GuardHiring.payItems(player, cost.items(), cost.count());
        }

        long expiresAt = now + terms.effectiveTermDays() * TICKS_PER_DAY;
        terms.guard().ifRight(json -> {
            if (json.isJsonObject()) {
                guard.setInlineDefinitionSource(json.getAsJsonObject());
            }
        });
        guard.hireBy(player);
        guard.markSummoned(player.getUUID(), progress.contractId(), expiresAt);
        state.add(new SummonedGuardState.Summon(guard.getUUID(), player.getUUID(), progress.contractId(), expiresAt));

        long cooldownUntil = terms.cooldownDays() > 0 ? now + terms.cooldownDays() * TICKS_PER_DAY : 0L;
        stack.set(GuardContractComponents.CONTRACT_PROGRESS, progress.afterSummon(cooldownUntil, ownGuards.size() + 1));

        serverWorld.sendParticles(ParticleTypes.ENCHANT, guard.getX(), guard.getY() + PARTICLE_HEIGHT, guard.getZ(),
                SUMMON_PARTICLES, PARTICLE_SPREAD, PARTICLE_HEIGHT, PARTICLE_SPREAD, 0.0D);
        serverWorld.playSound(null, guard.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS,
                SOUND_VOLUME, SOUND_PITCH);
        player.displayClientMessage(Component.translatable(MSG_SUMMONED, terms.displayName(), terms.effectiveTermDays()), true);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level world, Entity entity, int slot, boolean selected) {
        if (!(world instanceof ServerLevel serverWorld) || !(entity instanceof Player)
                || world.getGameTime() % SYNC_INTERVAL_TICKS != 0) {
            return;
        }
        ContractProgress progress = stack.get(GuardContractComponents.CONTRACT_PROGRESS);
        if (progress == null) {
            return;
        }
        int active = SummonedGuardState.get(serverWorld.getServer()).guardsFor(progress.contractId(), world.getGameTime()).size();
        if (active != progress.active()) {
            stack.set(GuardContractComponents.CONTRACT_PROGRESS, progress.withActive(active));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag type) {
        ContractTerms terms = stack.get(GuardContractComponents.CONTRACT_TERMS);
        if (terms == null) {
            tooltip.add(Component.translatable(TIP_BLANK).withStyle(ChatFormatting.GRAY));
            return;
        }
        ContractProgress progress = stack.get(GuardContractComponents.CONTRACT_PROGRESS);
        tooltip.add(Component.translatable(TIP_GUARD, terms.displayName()).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable(TIP_TERM, terms.effectiveTermDays()).withStyle(ChatFormatting.GRAY));
        ContractCost cost = terms.cost();
        tooltip.add(cost.isFree()
                ? Component.translatable(TIP_FREE).withStyle(ChatFormatting.GRAY)
                : Component.translatable(TIP_COST, cost.count(), GuardHiring.describe(cost.items())).withStyle(ChatFormatting.GRAY));
        int spent = progress == null ? 0 : progress.usesSpent();
        tooltip.add(terms.hasUnlimitedUses()
                ? Component.translatable(TIP_UNLIMITED).withStyle(ChatFormatting.GRAY)
                : Component.translatable(TIP_USES, Math.max(0, terms.uses() - spent), terms.uses()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(TIP_MAX_ACTIVE, Math.max(1, terms.maxActive())).withStyle(ChatFormatting.GRAY));
        if (terms.cooldownDays() > 0) {
            tooltip.add(Component.translatable(TIP_COOLDOWN, terms.cooldownDays()).withStyle(ChatFormatting.GRAY));
        }
        if (progress != null && progress.active() > 0) {
            tooltip.add(Component.translatable(TIP_ACTIVE, progress.active(), Math.max(1, terms.maxActive())).withStyle(ChatFormatting.GREEN));
        } else if (progress != null && progress.isSpent(terms)) {
            tooltip.add(Component.translatable(TIP_SPENT).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static InteractionResultHolder<ItemStack> fail(Player player, ItemStack stack, Component message) {
        player.displayClientMessage(message, true);
        return InteractionResultHolder.fail(stack);
    }

    private static int recall(ServerLevel world, Player player, List<UUID> guards) {
        int recalled = 0;
        for (UUID id : guards) {
            if (world.getEntity(id) instanceof GuardEntity guard && guard.isAlive()) {
                BlockPos pos = findSpawnPos(world, player);
                if (pos == null) {
                    continue;
                }
                guard.getNavigation().stop();
                guard.moveTo(pos.getX() + BLOCK_CENTER, pos.getY(), pos.getZ() + BLOCK_CENTER, guard.getYRot(), guard.getXRot());
                recalled++;
            }
        }
        return recalled;
    }

    @Nullable
    private static BlockPos findSpawnPos(ServerLevel world, Player player) {
        Direction facing = player.getDirection();
        BlockPos ahead = player.blockPosition().relative(facing, SUMMON_DISTANCE);
        if (fits(world, ahead)) {
            return ahead;
        }
        for (BlockPos candidate : BlockPos.withinManhattan(player.blockPosition(), SUMMON_SEARCH_RADIUS, 1, SUMMON_SEARCH_RADIUS)) {
            if (fits(world, candidate)) {
                return candidate.immutable();
            }
        }
        return null;
    }

    private static boolean fits(ServerLevel world, BlockPos pos) {
        AABB box = GuardVillagers.GUARD_VILLAGER.get().getDimensions().makeBoundingBox(pos.getX() + BLOCK_CENTER, pos.getY(), pos.getZ() + BLOCK_CENTER);
        return world.noCollision(box) && world.getBlockState(pos.below()).isRedstoneConductor(world, pos.below());
    }
}
