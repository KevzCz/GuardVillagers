package dev.sterner.guardvillagers;

import dev.architectury.core.item.ArchitecturySpawnEggItem;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.EntityEvent;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.registry.CreativeTabRegistry;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.registry.level.entity.EntityAttributeRegistry;
import dev.architectury.registry.menu.MenuRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import dev.architectury.utils.Env;
import dev.sterner.guardvillagers.common.animation.GuardAnimationDurations;
import dev.sterner.guardvillagers.common.command.GuardContractCommand;
import dev.sterner.guardvillagers.common.command.GuardDebugCommand;
import dev.sterner.guardvillagers.common.contract.ContractCatalog;
import dev.sterner.guardvillagers.common.contract.ContractItem;
import dev.sterner.guardvillagers.common.contract.ContractLootRegistry;
import dev.sterner.guardvillagers.common.contract.GuardContractComponents;
import dev.sterner.guardvillagers.common.entity.GuardArmorThemeManager;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.VillageMobGoals;
import dev.sterner.guardvillagers.common.loot.GuardLootRegistration;
import dev.sterner.guardvillagers.common.network.ContractListPacket;
import dev.sterner.guardvillagers.common.network.GuardBuffPriorityPacket;
import dev.sterner.guardvillagers.common.network.GuardData;
import dev.sterner.guardvillagers.common.network.GuardDismissPacket;
import dev.sterner.guardvillagers.common.network.GuardFollowPacket;
import dev.sterner.guardvillagers.common.network.GuardFormationPacket;
import dev.sterner.guardvillagers.common.network.GuardPatrolPacket;
import dev.sterner.guardvillagers.common.screenhandler.GuardVillagerScreenHandler;
import dev.sterner.guardvillagers.common.special.GuardEffectiveConfig;
import dev.sterner.guardvillagers.common.special.SpecialGuardRegistry;
import dev.sterner.guardvillagers.common.special.SpecialGuardSpawner;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import dev.sterner.guardvillagers.compat.GuardCompat;
import eu.midnightdust.lib.config.MidnightConfig;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class GuardVillagers {
    public static final String MODID = "guardvillagers";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    private static final float GUARD_WIDTH = 0.6f;
    private static final float GUARD_HEIGHT = 1.8f;
    private static final int SPAWN_EGG_BACKGROUND = 5651507;
    private static final int SPAWN_EGG_HIGHLIGHT = 8412749;
    private static final float GUARANTEED_DROP_CHANCE = 100.0F;
    private static final int CONVERT_PARTICLE_COUNT = 10;
    private static final double CONVERT_PARTICLE_SPREAD = 0.02D;
    private static final double CONVERT_PARTICLE_Y_OFFSET = 0.5D;
    private static final double HELP_RANGE_VERTICAL = 5.0D;
    private static final String GUARD_ROLLED_TAG = MODID + ".guard_rolled";
    private static final String GUARD_ENTITY_ID = "guard";
    private static final String TAB_ID = "main";
    private static final String TAB_TITLE = "itemGroup." + MODID + "." + TAB_ID;
    private static final EquipmentSlot[] DROP_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.FEET,
            EquipmentSlot.LEGS, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(MODID, Registries.ENTITY_TYPE);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(MODID, Registries.ITEM);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(MODID, Registries.MENU);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(MODID, Registries.SOUND_EVENT);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(MODID, Registries.CREATIVE_MODE_TAB);

    public static final RegistrySupplier<EntityType<GuardEntity>> GUARD_VILLAGER = ENTITY_TYPES.register(GUARD_ENTITY_ID,
            () -> EntityType.Builder.of(GuardEntity::new, MobCategory.CREATURE).sized(GUARD_WIDTH, GUARD_HEIGHT).build(id(GUARD_ENTITY_ID).toString()));

    public static final RegistrySupplier<Item> CONTRACT = ITEMS.register("contract",
            () -> new ContractItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final RegistrySupplier<Item> GUARD_SPAWN_EGG = ITEMS.register("guard_spawn_egg",
            () -> new ArchitecturySpawnEggItem(GUARD_VILLAGER, SPAWN_EGG_BACKGROUND, SPAWN_EGG_HIGHLIGHT, new Item.Properties()));

    public static final RegistrySupplier<CreativeModeTab> TAB = TABS.register(TAB_ID, () -> CreativeTabRegistry.create(builder -> builder
            .title(Component.translatable(TAB_TITLE))
            .icon(() -> new ItemStack(GUARD_SPAWN_EGG.get()))
            .displayItems((parameters, output) -> {
                output.accept(GUARD_SPAWN_EGG.get());
                ContractCatalog.get().forEach(terms -> output.accept(ContractItem.of(terms)));
            })));

    public static final MenuType<GuardVillagerScreenHandler> GUARD_SCREEN_HANDLER =
            MenuRegistry.ofExtended((syncId, inventory, buf) -> new GuardVillagerScreenHandler(syncId, inventory, GuardData.PACKET_CODEC.decode(buf)));

    public static final SoundEvent GUARD_AMBIENT = SoundEvent.createVariableRangeEvent(id("entity.guard.ambient"));
    public static final SoundEvent GUARD_HURT = SoundEvent.createVariableRangeEvent(id("entity.guard.hurt"));
    public static final SoundEvent GUARD_DEATH = SoundEvent.createVariableRangeEvent(id("entity.guard.death"));

    private static final List<Runnable> PENDING_GUARD_SPAWNS = new ArrayList<>();

    private GuardVillagers() {}

    public static InteractionHand getHandWith(LivingEntity livingEntity, Predicate<Item> itemPredicate) {
        return itemPredicate.test(livingEntity.getMainHandItem().getItem()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(MODID, name);
    }

    public static void init() {
        MidnightConfig.init(MODID, GuardVillagersConfig.class);
        GuardMagic.init();

        MENUS.register("guard_screen", () -> GUARD_SCREEN_HANDLER);
        SOUNDS.register(GUARD_AMBIENT.getLocation(), () -> GUARD_AMBIENT);
        SOUNDS.register(GUARD_HURT.getLocation(), () -> GUARD_HURT);
        SOUNDS.register(GUARD_DEATH.getLocation(), () -> GUARD_DEATH);
        ENTITY_TYPES.register();
        ITEMS.register();
        MENUS.register();
        SOUNDS.register();
        TABS.register();
        GuardContractComponents.register();
        GuardLootRegistration.register();
        EntityAttributeRegistry.register(GUARD_VILLAGER, GuardEntity::createAttributes);

        CommandRegistrationEvent.EVENT.register(GuardDebugCommand::register);
        CommandRegistrationEvent.EVENT.register(GuardContractCommand::register);

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, GuardFollowPacket.ID, GuardFollowPacket.PACKET_CODEC,
                (payload, context) -> context.queue(() -> payload.handle(context)));
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, GuardPatrolPacket.ID, GuardPatrolPacket.PACKET_CODEC,
                (payload, context) -> context.queue(() -> payload.handle(context)));
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, GuardBuffPriorityPacket.ID, GuardBuffPriorityPacket.PACKET_CODEC,
                (payload, context) -> context.queue(() -> payload.handle(context)));
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, GuardFormationPacket.ID, GuardFormationPacket.PACKET_CODEC,
                (payload, context) -> context.queue(() -> payload.handle(context)));
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, GuardDismissPacket.ID, GuardDismissPacket.PACKET_CODEC,
                (payload, context) -> context.queue(() -> payload.handle(context)));
        if (Platform.getEnvironment() == Env.SERVER) {
            NetworkManager.registerS2CPayloadType(ContractListPacket.ID, ContractListPacket.PACKET_CODEC);
        }
        PlayerEvent.PLAYER_JOIN.register(GuardVillagers::sendContracts);
        TickEvent.SERVER_POST.register(GuardVillagers::resendContractsAfterReload);

        LifecycleEvent.SERVER_STARTING.register(server -> GuardAnimationDurations.loadFromMods());
        ReloadListenerRegistry.register(PackType.SERVER_DATA, SpecialGuardRegistry.INSTANCE, SpecialGuardRegistry.INSTANCE.getId());
        ReloadListenerRegistry.register(PackType.SERVER_DATA, GuardArmorThemeManager.INSTANCE, GuardArmorThemeManager.INSTANCE.getId());
        ReloadListenerRegistry.register(PackType.SERVER_DATA, ContractLootRegistry.INSTANCE, ContractLootRegistry.INSTANCE.getId());
        GuardCompat.init();

        CreativeTabRegistry.append(CreativeModeTabs.SPAWN_EGGS, GUARD_SPAWN_EGG);

        EntityEvent.LIVING_HURT.register(GuardVillagers::onDamage);
        InteractionEvent.INTERACT_ENTITY.register(GuardVillagers::villagerConvert);
        TickEvent.SERVER_LEVEL_POST.register(level -> runPendingSpawns());
    }

    private static void sendContracts(ServerPlayer player) {
        if (NetworkManager.canPlayerReceive(player, ContractListPacket.ID)) {
            NetworkManager.sendToPlayer(player, ContractListPacket.current());
        }
    }

    private static void resendContractsAfterReload(MinecraftServer server) {
        if (ContractLootRegistry.INSTANCE.takeChanged()) {
            server.getPlayerList().getPlayers().forEach(GuardVillagers::sendContracts);
        }
    }

    public static void onEntityLoad(Entity entity, Level world) {
        VillageMobGoals.add(entity, world);
        rollVillageGuard(entity, world);
    }

    private static void rollVillageGuard(Entity entity, Level world) {
        if (!(world instanceof ServerLevel serverWorld)) {
            return;
        }
        if (entity instanceof Villager villagerEntity && villagerEntity.assignProfessionWhenSpawned() && villagerEntity.addTag(GUARD_ROLLED_TAG)) {
            float spawnChance = Mth.clamp(GuardVillagersConfig.spawnChancePerVillager, 0f, 1f);
            if (serverWorld.random.nextFloat() < spawnChance) {
                synchronized (PENDING_GUARD_SPAWNS) {
                    PENDING_GUARD_SPAWNS.add(() -> spawnGuardFor(villagerEntity, serverWorld));
                }
            }
        }
    }

    private static void spawnGuardFor(Villager villagerEntity, ServerLevel world) {
        if (villagerEntity.isRemoved() || !villagerEntity.isAlive()) {
            return;
        }
        GuardEntity guardEntity = GUARD_VILLAGER.get().create(world);
        if (guardEntity == null) {
            return;
        }
        guardEntity.spawnWithArmor = true;
        guardEntity.finalizeSpawn(world, world.getCurrentDifficultyAt(villagerEntity.blockPosition()), MobSpawnType.NATURAL, null);
        guardEntity.moveTo(villagerEntity.blockPosition(), 0.0f, 0.0f);
        guardEntity.setGuardVariant(GuardEntity.getRandomTypeForBiome(guardEntity.level(), guardEntity.blockPosition()));
        guardEntity.setPersistenceRequired();
        SpecialGuardSpawner.configureNaturalSpawn(guardEntity, world, villagerEntity);
        guaranteeDrops(guardEntity);
        world.addFreshEntityWithPassengers(guardEntity);
    }

    private static void runPendingSpawns() {
        List<Runnable> toRun;
        synchronized (PENDING_GUARD_SPAWNS) {
            if (PENDING_GUARD_SPAWNS.isEmpty()) {
                return;
            }
            toRun = new ArrayList<>(PENDING_GUARD_SPAWNS);
            PENDING_GUARD_SPAWNS.clear();
        }
        toRun.forEach(Runnable::run);
    }

    private static void guaranteeDrops(GuardEntity guard) {
        for (EquipmentSlot slot : DROP_SLOTS) {
            guard.setDropChance(slot, GUARANTEED_DROP_CHANCE);
        }
    }

    private static EventResult onDamage(LivingEntity entity, DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (entity == null || attacker == null || entity.level().isClientSide()) {
            return EventResult.pass();
        }
        EntityType<GuardEntity> guardType = GUARD_VILLAGER.get();
        boolean shouldDamage = true;
        boolean isVillager = entity.getType() == EntityType.VILLAGER || entity.getType() == guardType;
        boolean isGolem = isVillager || entity.getType() == EntityType.IRON_GOLEM;
        if (isGolem && attacker.getType() == guardType && !GuardVillagersConfig.guardArrowsHurtVillagers) {
            shouldDamage = false;
        }
        if (isVillager && attacker instanceof Mob attackerMob) {
            List<Mob> list = attacker.level().getEntitiesOfClass(Mob.class, attacker.getBoundingBox().inflate(GuardVillagersConfig.guardVillagerHelpRange, HELP_RANGE_VERTICAL, GuardVillagersConfig.guardVillagerHelpRange));
            for (Mob mob : list) {
                boolean type = mob.getType() == guardType || mob.getType() == EntityType.IRON_GOLEM;
                boolean trueSourceGolem = attacker.getType() == guardType || attacker.getType() == EntityType.IRON_GOLEM;
                if (!trueSourceGolem && type && mob.getTarget() == null) {
                    mob.setTarget(attackerMob);
                }
            }
        }
        return shouldDamage ? EventResult.pass() : EventResult.interruptFalse();
    }

    private static EventResult villagerConvert(Player player, Entity target, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);
        if (!(itemStack.getItem() instanceof SwordItem || itemStack.getItem() instanceof CrossbowItem) || !player.isShiftKeyDown()) {
            return EventResult.pass();
        }
        if (!(target instanceof Villager villagerEntity) || villagerEntity.isBaby()) {
            return EventResult.pass();
        }
        VillagerProfession profession = villagerEntity.getVillagerData().getProfession();
        if (profession != VillagerProfession.NONE && profession != VillagerProfession.NITWIT) {
            return EventResult.pass();
        }
        if (GuardVillagersConfig.convertVillagerIfHaveHotv && !player.hasEffect(MobEffects.HERO_OF_THE_VILLAGE)) {
            return EventResult.pass();
        }
        convertVillager(villagerEntity, player, player.level());
        if (!player.getAbilities().instabuild) {
            itemStack.shrink(1);
        }
        return EventResult.interruptTrue();
    }

    private static void convertVillager(Villager villagerEntity, Player player, Level world) {
        player.swing(InteractionHand.MAIN_HAND);
        if (world.isClientSide()) {
            spawnConvertParticles(villagerEntity);
            return;
        }
        ItemStack itemstack = player.getItemBySlot(EquipmentSlot.MAINHAND);
        GuardEntity guard = GUARD_VILLAGER.get().create(world);
        if (guard == null) {
            return;
        }
        guard.copyPosition(villagerEntity);
        guard.yHeadRot = villagerEntity.yHeadRot;
        guard.moveTo(villagerEntity.getX(), villagerEntity.getY(), villagerEntity.getZ(), villagerEntity.getYRot(), villagerEntity.getXRot());
        guard.playSound(SoundEvents.VILLAGER_YES, 1.0F, 1.0F);
        guard.setItemSlot(EquipmentSlot.MAINHAND, itemstack.copy());
        guard.guardInventory.setItem(GuardEntity.MAINHAND_INVENTORY_SLOT, itemstack.copy());
        guard.setGuardVariant(GuardEntity.getRandomTypeForBiome(guard.level(), guard.blockPosition()));
        guard.setPersistenceRequired();
        if (world instanceof ServerLevel serverWorld) {
            SpecialGuardSpawner.configureNaturalSpawn(guard, serverWorld, villagerEntity);
        }
        guaranteeDrops(guard);
        world.addFreshEntity(guard);
        villagerEntity.releasePoi(MemoryModuleType.HOME);
        villagerEntity.releasePoi(MemoryModuleType.JOB_SITE);
        villagerEntity.releasePoi(MemoryModuleType.MEETING_POINT);
        villagerEntity.discard();
    }

    private static void spawnConvertParticles(Villager villagerEntity) {
        ParticleOptions particleEffect = ParticleTypes.HAPPY_VILLAGER;
        for (int i = 0; i < CONVERT_PARTICLE_COUNT; ++i) {
            double d0 = villagerEntity.getRandom().nextGaussian() * CONVERT_PARTICLE_SPREAD;
            double d1 = villagerEntity.getRandom().nextGaussian() * CONVERT_PARTICLE_SPREAD;
            double d2 = villagerEntity.getRandom().nextGaussian() * CONVERT_PARTICLE_SPREAD;
            villagerEntity.level().addParticle(particleEffect,
                    villagerEntity.getX() + (double) (villagerEntity.getRandom().nextFloat() * villagerEntity.getBbWidth() * 2.0F) - (double) villagerEntity.getBbWidth(),
                    villagerEntity.getY() + CONVERT_PARTICLE_Y_OFFSET + (double) (villagerEntity.getRandom().nextFloat() * villagerEntity.getBbWidth()),
                    villagerEntity.getZ() + (double) (villagerEntity.getRandom().nextFloat() * villagerEntity.getBbWidth() * 2.0F) - (double) villagerEntity.getBbWidth(),
                    d0, d1, d2);
        }
    }

    public static boolean hotvChecker(Player player, GuardEntity guard) {
        if (guard.isHired()) {
            return guard.getOwnerId() != null && guard.getOwnerId().equals(player.getUUID());
        }
        return guard.playerHasHeroInteractionAccess(player) && GuardEffectiveConfig.giveGuardStuffHotv(guard)
                || !GuardEffectiveConfig.giveGuardStuffHotv(guard)
                || guard.getPlayerEntityReputation(player) > GuardEffectiveConfig.reputationRequirement(guard) && !player.level().isClientSide();
    }
}
