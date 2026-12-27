package dev.sterner.guardvillagers.common.entity;

import com.google.common.collect.*;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.*;
import dev.architectury.registry.menu.ExtendedMenuProvider;
import dev.architectury.registry.menu.MenuRegistry;
import dev.sterner.guardvillagers.*;
import dev.sterner.guardvillagers.common.ai.GuardCombatRole;
import dev.sterner.guardvillagers.common.contract.ContractTerms;
import dev.sterner.guardvillagers.common.contract.SummonedGuardState;
import dev.sterner.guardvillagers.common.debug.*;
import dev.sterner.guardvillagers.common.entity.goal.*;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import dev.sterner.guardvillagers.common.magic.GuardMagicBrain;
import dev.sterner.guardvillagers.common.network.*;
import dev.sterner.guardvillagers.common.screenhandler.*;
import dev.sterner.guardvillagers.common.special.GuardEffectiveConfig;
import dev.sterner.guardvillagers.common.special.GuardHiring;
import dev.sterner.guardvillagers.common.special.GuardPermanentEffect;
import dev.sterner.guardvillagers.common.special.SpecialGuardApplicator;
import dev.sterner.guardvillagers.common.special.SpecialGuardDefinition;
import dev.sterner.guardvillagers.common.special.SpecialGuardRegistry;
import dev.sterner.guardvillagers.compat.GuardCompat;
import dev.sterner.guardvillagers.compat.bettermobcombat.GuardMobCombatCompat;
import dev.sterner.guardvillagers.mixin.accessor.LivingEntityAccessor;
import dev.sterner.guardvillagers.mixin.accessor.VillagerAccessor;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerListener;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ReputationEventHandler;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.*;

public class GuardEntity extends TamableAnimal implements CrossbowAttackMob, RangedAttackMob, NeutralMob, ContainerListener, ReputationEventHandler {
    private static final AttributeModifier USE_ITEM_SPEED_PENALTY = new AttributeModifier(GuardVillagers.id("speed_penalty"), -0.25D, AttributeModifier.Operation.ADD_VALUE);
    private static final EntityDataAccessor<Optional<BlockPos>> GUARD_POS = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Boolean> PATROLLING = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> GUARD_VARIANT = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RUNNING_TO_EAT = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CHARGING_STATE = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> KICKING = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FOLLOWING = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FOLLOWABLE = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CASTING_SPELL = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CASTING_MELEE_SPELL = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN); 
    private static final EntityDataAccessor<Integer> CAST_PROGRESS = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT); 
    private static final EntityDataAccessor<Integer> SPELL_SWING_TICKS = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT); 
    private static final EntityDataAccessor<String> CAST_ANIMATION_ID = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.STRING); 
    
    private static final EntityDataAccessor<String> CAST_HOLD_ANIMATION_ID = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> RELEASE_ANIMATION_ID = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.STRING); 
    private static final EntityDataAccessor<String> SWING_ANIMATION_ID = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.STRING); 
    private static final EntityDataAccessor<Float> SWING_ANIMATION_SPEED = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> ANIMATION_SEQUENCE = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
    
    private static final EntityDataAccessor<Float> CAST_ANIMATION_SPIN = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> CAST_STARTED_AT = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> CAST_LENGTH_TICKS = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CAST_CHANNEL_TICKS = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> CAST_ANIMATION_SPEED = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> CAST_ANIMATION_PITCH = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    
    private static final EntityDataAccessor<String> SYNCED_CAST_SPELL_ID = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> IS_BEAMING = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> BANNER = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<CompoundTag> BEAM_DATA = SynchedEntityData.defineId(GuardEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final Map<Pose, EntityDimensions> SIZE_BY_POSE = ImmutableMap.<Pose, EntityDimensions>builder().put(Pose.STANDING, EntityDimensions.scalable(0.6F, 1.95F)).put(Pose.SLEEPING, SLEEPING_DIMENSIONS).put(Pose.FALL_FLYING, EntityDimensions.scalable(0.6F, 0.6F)).put(Pose.SWIMMING, EntityDimensions.scalable(0.6F, 0.6F)).put(Pose.SPIN_ATTACK, EntityDimensions.scalable(0.6F, 0.6F)).put(Pose.CROUCHING, EntityDimensions.scalable(0.6F, 1.75F)).put(Pose.DYING, EntityDimensions.fixed(0.2F, 0.2F)).build();
    private static final UniformInt angerTime = TimeUtil.rangeOfSeconds(20, 39);
    public static final Map<EquipmentSlot, ResourceKey<LootTable>> EQUIPMENT_SLOT_ITEMS = Util.make(Maps.newHashMap(), (slotItems) -> {
        slotItems.put(EquipmentSlot.MAINHAND, GuardEntityLootTables.GUARD_MAIN_HAND);
        slotItems.put(EquipmentSlot.OFFHAND, GuardEntityLootTables.GUARD_OFF_HAND);
        slotItems.put(EquipmentSlot.HEAD, GuardEntityLootTables.GUARD_HELMET);
        slotItems.put(EquipmentSlot.CHEST, GuardEntityLootTables.GUARD_CHEST);
        slotItems.put(EquipmentSlot.LEGS, GuardEntityLootTables.GUARD_LEGGINGS);
        slotItems.put(EquipmentSlot.FEET, GuardEntityLootTables.GUARD_FEET);
    });

    @Nullable
    private GuardMagicBrain magicBrain;
    private final GossipContainer gossips = new GossipContainer();
    public long lastGossipTime;
    public long lastGossipDecayTime;
    public static final int MAINHAND_INVENTORY_SLOT = 5;
    public static final int SPELL_SLOT_INDEX = 6;
    public static final int BANNER_SLOT_INDEX = 7;
    private static final int INVENTORY_SIZE = 8;
    public SimpleContainer guardInventory = new SimpleContainer(INVENTORY_SIZE);
    private static final int PERMANENT_EFFECT_REFRESH_TICKS = 40;
    private static final String NBT_HIRING_ITEMS = "HiringItems";
    private static final String NBT_LEGACY_HIRING_ITEM = "HiringItemOverride";
    private static final String NBT_PERMANENT_EFFECTS = "PermanentEffects";
    private static final String HIRING_HINT_KEY = "guardvillagers.hiring.hint";
    private static final String HIRED_KEY = "guardvillagers.hiring.hired";
    private static final String NBT_FOLLOWABLE = "Followable";
    private static final String RELEASED_KEY = "guardvillagers.hiring.released";
    private static final String NBT_SUMMON_OWNER = "SummonOwner";
    private static final String NBT_INLINE_DEFINITION = "InlineSpecialGuard";
    private static final String NBT_SUMMON_CONTRACT = "SummonContract";
    private static final String NBT_SUMMON_EXPIRES = "SummonExpiresAt";
    private static final String DEPARTED_KEY = "item.guardvillagers.contract.departed";
    private static final long NOT_SUMMONED = -1L;
    private static final int SUMMON_CHECK_INTERVAL = 20;
    private static final int DEPART_PARTICLE_COUNT = 20;
    private static final double DEPART_PARTICLE_SPREAD = 0.4D;
    private static final double DEPART_PARTICLE_SPEED = 0.02D;
    private static final double DEPART_PARTICLE_HEIGHT = 0.5D;
    public static final int KICK_TICKS = 10;
    private static final byte KICK_STATUS = 4;
    private static final float KICK_KNOCKBACK = 1.0F;
    private static final float KICK_LOOK_TURN = 90.0F;
    private static final int MELEE_HIT_WEAR = 1;
    @Nullable private UUID summonOwner;
    @Nullable private UUID summonContract;
    private long summonExpiresAt = NOT_SUMMONED;
    public int kickTicks;
    public int shieldCoolDown;
    public int kickCoolDown;
    public boolean interacting;
    @Nullable private UUID hotvFollowerId;
    public boolean isBeingViewedInGui;
    public boolean isRenderingGuiPreview;
    public boolean spawnWithArmor;
    
    public int spellCastGraceTicks;
    private int remainingPersistentAngerTime;
    private UUID persistentAngerTarget;
    public Queue<Pair<Integer, Runnable>> delayedTasks = new LinkedList<>();
    
    public int animationTaskGeneration = 0;
    private final Set<UUID> spellSummons = new HashSet<>();
    private final List<GrantedSpell> grantedSpells = new ArrayList<>();
    @Nullable private ResourceLocation specialGuardType;
    @Nullable private SpecialGuardDefinition appliedDefinition;
    @Nullable private JsonObject inlineDefinitionSource;
    private Map<String, JsonElement> configOverrides = Map.of();
    private GuardVillagersConfig.SupportBuffPriority buffPriority = GuardVillagersConfig.supportBuffPriority;
    private GuardVillagersConfig.FollowFormation followFormation = GuardVillagersConfig.FollowFormation.FREE;
    private CompoundTag specialEntityData = new CompoundTag();
    private boolean treatAsHeroOfTheVillage;
    @Nullable private Boolean hireableOverride;
    @Nullable private Boolean followHeroOverride;
    private boolean skipLootTables;
    private boolean applyEquipmentOverridesAfterLoot;
    private boolean blockGui;
    private boolean lockEquipment;
    private boolean immutableEquipment;
    private boolean attackPlayers;
    private List<ResourceLocation> attackMobs = List.of();
    private List<String> hiringItemsOverride = List.of();
    private List<GuardPermanentEffect> permanentEffects = List.of();
    @Nullable private Integer hiringCostOverride;
    @Nullable private Float equipmentDropChanceOverride;
    @Nullable private ResourceLocation deathLootTable;
    private List<ItemStack> deathDropItems = new ArrayList<>();

    public int nextAnimationTaskGeneration() {
        return ++animationTaskGeneration;
    }

    public GuardMagicBrain magic() {
        if (this.magicBrain == null) {
            this.magicBrain = GuardMagic.engine().createBrain(this);
        }
        return this.magicBrain;
    }

    public boolean isCastingSpell() {
        return this.entityData.get(CASTING_SPELL) || magic().isEngineCasting();
    }

    
    public boolean isSpellCastBusy() {
        return isCastingSpell()
                || magic().isEngineCasting()
                || !getCastAnimationId().isEmpty()
                || !getCastHoldAnimationId().isEmpty()
                || !getSwingAnimationId().isEmpty()
                || !getReleaseAnimationId().isEmpty();
    }

    public void setCastingSpell(boolean casting) {
        this.entityData.set(CASTING_SPELL, casting);
        if (!casting) {
            this.entityData.set(CAST_PROGRESS, 0);
            this.entityData.set(CASTING_MELEE_SPELL, false);
            this.entityData.set(SYNCED_CAST_SPELL_ID, "");
            magic().endCastProcess();
        }
    }

    public void setSyncedCastSpellId(@Nullable ResourceLocation spellId) {
        this.entityData.set(SYNCED_CAST_SPELL_ID, spellId != null ? spellId.toString() : "");
    }

    @Nullable
    public ResourceLocation getSyncedCastSpellId() {
        String raw = this.entityData.get(SYNCED_CAST_SPELL_ID);
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        return ResourceLocation.tryParse(raw);
    }

    public int getAnimationSequence() {
        return this.entityData.get(ANIMATION_SEQUENCE);
    }

    public void bumpAnimationSequence() {
        this.entityData.set(ANIMATION_SEQUENCE, getAnimationSequence() + 1);
    }

    public void clearTransientVisualClips() {
        nextAnimationTaskGeneration();
        clearTransientClips();
        bumpAnimationSequence();
    }

    public void clearTransientClips() {
        setReleaseAnimationId(null);
        setSwingAnimationId(null);
        setCastHoldAnimationId(null);
        setCastAnimationId(null);
    }

    
    public boolean shouldSuppressVanillaSpellSwing() {
        if (isCastingSpell()) {
            return true;
        }
        return !getCastAnimationId().isEmpty()
                || !getCastHoldAnimationId().isEmpty()
                || !getSwingAnimationId().isEmpty();
    }

    @Override
    public boolean isLeftHanded() {
        return false;
    }

    @Override
    public void swing(InteractionHand hand) {
        if (shouldSuppressVanillaSpellSwing()) {
            return;
        }
        super.swing(hand);
    }

    @Override
    public void swing(InteractionHand hand, boolean fromServer) {
        if (shouldSuppressVanillaSpellSwing()) {
            return;
        }
        super.swing(hand, fromServer);
    }

    
    public void interruptSpellCast() {
        nextAnimationTaskGeneration();
        bumpAnimationSequence();
        setCastingSpell(false);
        setReleaseAnimationId(null);
        setSwingAnimationId(null);
        setCastAnimationId(null);
        setCastHoldAnimationId(null);
        bumpAnimationSequence();
        releaseUsingItem();
        clearChannelCastVisuals();
        magic().interruptCast();
    }

    

    public boolean isCastingMeleeSpell() {
        return this.entityData.get(CASTING_MELEE_SPELL);
    }

    

    public void setCastingMeleeSpell(boolean melee) {
        this.entityData.set(CASTING_MELEE_SPELL, melee);
    }

    

    public String getCastAnimationId() {
        return this.entityData.get(CAST_ANIMATION_ID);
    }

    public void setCastAnimationId(String animationId) {
        this.entityData.set(CAST_ANIMATION_ID, animationId != null ? animationId : "");
    }

    public String getCastHoldAnimationId() {
        return this.entityData.get(CAST_HOLD_ANIMATION_ID);
    }

    public void setCastHoldAnimationId(@Nullable String animationId) {
        this.entityData.set(CAST_HOLD_ANIMATION_ID, animationId != null ? animationId : "");
    }

    

    public String getReleaseAnimationId() {
        return this.entityData.get(RELEASE_ANIMATION_ID);
    }

    public void setReleaseAnimationId(String animationId) {
        this.entityData.set(RELEASE_ANIMATION_ID, animationId != null ? animationId : "");
    }

    public String getSwingAnimationId() {
        return this.entityData.get(SWING_ANIMATION_ID);
    }

    public void setSwingAnimationId(String animationId) {
        this.entityData.set(SWING_ANIMATION_ID, animationId != null ? animationId : "");
    }

    public float getSwingAnimationSpeed() {
        return this.entityData.get(SWING_ANIMATION_SPEED);
    }

    public void setSwingAnimationSpeed(float speed) {
        this.entityData.set(SWING_ANIMATION_SPEED, speed > 0 ? speed : 1f);
    }

    public float getCastAnimationSpin() {
        return this.entityData.get(CAST_ANIMATION_SPIN);
    }

    public long getCastStartedAt() {
        return this.entityData.get(CAST_STARTED_AT);
    }

    public float getCastChannelInterval() {
        int lengthTicks = this.entityData.get(CAST_LENGTH_TICKS);
        int channelTicks = this.entityData.get(CAST_CHANNEL_TICKS);
        return channelTicks > 0 ? lengthTicks / (float) channelTicks : lengthTicks;
    }

    public int getCastChannelTickCount() {
        return this.entityData.get(CAST_CHANNEL_TICKS);
    }

    public int getCastLengthTicks() {
        return this.entityData.get(CAST_LENGTH_TICKS);
    }

    public float getCastAnimationSpeed() {
        return this.entityData.get(CAST_ANIMATION_SPEED);
    }

    public void setCastAnimationSpeed(float speed) {
        this.entityData.set(CAST_ANIMATION_SPEED, speed > 0 ? speed : 1f);
    }

    public boolean getCastAnimationPitch() {
        return this.entityData.get(CAST_ANIMATION_PITCH);
    }

    

    public void setChannelCastVisuals(float animationSpin, long worldTime, int lengthTicks,
                                      int channelTickCount, float animationSpeed, boolean animationPitch) {
        this.entityData.set(CAST_ANIMATION_SPIN, animationSpin);
        this.entityData.set(CAST_STARTED_AT, worldTime);
        this.entityData.set(CAST_LENGTH_TICKS, lengthTicks);
        this.entityData.set(CAST_CHANNEL_TICKS, channelTickCount);
        this.entityData.set(CAST_ANIMATION_SPEED, animationSpeed > 0 ? animationSpeed : 1f);
        this.entityData.set(CAST_ANIMATION_PITCH, animationPitch);
    }

    public void clearChannelCastVisuals() {
        this.entityData.set(CAST_ANIMATION_SPIN, 0f);
        this.entityData.set(CAST_STARTED_AT, 0L);
        this.entityData.set(CAST_LENGTH_TICKS, 0);
        this.entityData.set(CAST_CHANNEL_TICKS, 0);
        this.entityData.set(CAST_ANIMATION_SPEED, 1f);
        this.entityData.set(CAST_ANIMATION_PITCH, true);
    }

    

    public int getCastProgress() {
        return this.entityData.get(CAST_PROGRESS);
    }

    

    public void setCastProgress(int progress) {
        this.entityData.set(CAST_PROGRESS, Math.max(0, Math.min(100, progress)));
    }

    

    public int getSpellSwingTicks() {
        return this.entityData.get(SPELL_SWING_TICKS);
    }

    

    public void triggerSpellSwing(int duration) {
        this.entityData.set(SPELL_SWING_TICKS, duration);
    }

    

    public void tickSpellSwing() {
        int current = this.entityData.get(SPELL_SWING_TICKS);
        if (current > 0) {
            this.entityData.set(SPELL_SWING_TICKS, current - 1);
        }
    }

    public GuardEntity(EntityType<? extends GuardEntity> type, Level world) {
        super(type, world);
        this.guardInventory.addListener(this);
        this.setPersistenceRequired();
        if (GuardVillagersConfig.guardEntitysOpenDoors)
            ((GroundPathNavigation) this.getNavigation()).setCanOpenDoors(true);
    }

    public void setBeamData(boolean beaming, CompoundTag beamData) {
        this.entityData.set(IS_BEAMING, beaming);
        this.entityData.set(BEAM_DATA, beamData);
    }

    public boolean hasSyncedBeam() {
        return this.entityData.get(IS_BEAMING);
    }

    public CompoundTag getBeamData() {
        return this.entityData.get(BEAM_DATA);
    }

    public boolean isBeaming() {
        return this.entityData.get(IS_BEAMING) && this.isCastingSpell();
    }

    public boolean hasSpellSources() {
        return magic().hasSpellSources();
    }

    public static int slotToInventoryIndex(EquipmentSlot slot) {
        return switch (slot) {
            case CHEST -> 1;
            case FEET -> 3;
            case LEGS -> 2;
            default -> 0;
        };
    }

    public ItemStack getSpellSlotStack() {
        return this.guardInventory.getItem(SPELL_SLOT_INDEX);
    }

    public void setSpellSlotStack(ItemStack stack) {
        this.guardInventory.setItem(SPELL_SLOT_INDEX, stack);
    }

    public static boolean isBanner(ItemStack stack) {
        return stack.getItem() instanceof BannerItem;
    }

    public ItemStack getWornBanner() {
        return this.entityData.get(BANNER);
    }

    private void syncWornBanner() {
        ItemStack banner = this.guardInventory.getItem(BANNER_SLOT_INDEX);
        if (!ItemStack.matches(banner, this.getWornBanner())) {
            this.entityData.set(BANNER, banner.copy());
        }
    }

    public List<GrantedSpell> getGrantedSpells() {
        return List.copyOf(this.grantedSpells);
    }

    public boolean grantSpell(GrantedSpell granted) {
        if (granted == null) {
            return false;
        }
        for (GrantedSpell existing : this.grantedSpells) {
            if (existing.spellId().equals(granted.spellId())) {
                return false;
            }
        }
        this.grantedSpells.add(granted);
        this.magic().refresh();
        return true;
    }

    public boolean revokeSpell(ResourceLocation spellId) {
        if (spellId == null) {
            return false;
        }
        if (!this.grantedSpells.removeIf(granted -> granted.spellId().equals(spellId))) {
            return false;
        }
        this.magic().refresh();
        return true;
    }

    public int clearGrantedSpells() {
        int removed = this.grantedSpells.size();
        if (removed > 0) {
            this.grantedSpells.clear();
            this.magic().refresh();
        }
        return removed;
    }

    public void setGrantedSpells(List<GrantedSpell> granted) {
        this.grantedSpells.clear();
        for (GrantedSpell entry : granted) {
            boolean duplicate = false;
            for (GrantedSpell existing : this.grantedSpells) {
                if (existing.spellId().equals(entry.spellId())) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                this.grantedSpells.add(entry);
            }
        }
        this.magic().refresh();
    }

    public static int getRandomTypeForBiome(LevelAccessor world, BlockPos pos) {
        VillagerType type = VillagerType.byBiome(world.getBiome(pos));
        if (type == VillagerType.SNOW) return 6;
        else if (type == VillagerType.TAIGA) return 5;
        else if (type == VillagerType.JUNGLE) return 4;
        else if (type == VillagerType.SWAMP) return 3;
        else if (type == VillagerType.SAVANNA) return 2;
        else if (type == VillagerType.DESERT) return 1;
        else return 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        
        double health = GuardVillagersConfig.healthModifier > 0 ? GuardVillagersConfig.healthModifier : 20.0D;
        double speed = GuardVillagersConfig.speedModifier > 0 ? GuardVillagersConfig.speedModifier : 0.5D;
        double followRange = GuardVillagersConfig.followRangeModifier > 0 ? GuardVillagersConfig.followRangeModifier : 20.0D;
        
        var builder = Mob.createMobAttributes();
        GuardMagic.engine().addAttributes(builder);
        builder.add(Attributes.MAX_HEALTH, health)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, followRange);

        try {
            var critChanceId = ResourceLocation.fromNamespaceAndPath("critical_strike", "chance");
            var critDamageId = ResourceLocation.fromNamespaceAndPath("critical_strike", "damage");

            BuiltInRegistries.ATTRIBUTE.getHolder(critChanceId).ifPresent(attr -> builder.add(attr, 105));
            BuiltInRegistries.ATTRIBUTE.getHolder(critDamageId).ifPresent(attr -> builder.add(attr, 150));

            BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("ranged_weapon", "damage"))
                    .ifPresent(attr -> builder.add(attr, 0.0));

        } catch (Exception e) {
            GuardVillagers.LOGGER.error("Error adding spell power attributes to GuardEntity", e);
        }

        return builder;
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType spawnReason, @Nullable SpawnGroupData entityData) {
        this.setPersistenceRequired();
        int type = GuardEntity.getRandomTypeForBiome(world, this.blockPosition());
        if (entityData instanceof GuardEntity.GuardEntityData) {
            type = ((GuardEntity.GuardEntityData) entityData).variantData;
            entityData = new GuardEntity.GuardEntityData(type);
        }

        this.setGuardEntityVariant(type);
        RandomSource random = world.getRandom();
        this.populateDefaultEquipmentSlots(random, difficulty);
        return super.finalizeSpawn(world, difficulty, spawnReason, entityData);
    }

    @Override
    protected void doPush(Entity entity) {
        if (entity instanceof PathfinderMob living) {
            boolean attackTargets = living.getTarget() instanceof Villager || living.getTarget() instanceof IronGolem || living.getTarget() instanceof GuardEntity;
            if (attackTargets) this.setTarget(living);
        }
        super.doPush(entity);
    }

    @Nullable
    public BlockPos getPatrolPos() {
        return this.entityData.get(GUARD_POS).orElse(null);
    }

    @Nullable
    public void setPatrolPos(BlockPos position) {
        this.entityData.set(GUARD_POS, Optional.ofNullable(position));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return GuardVillagers.GUARD_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
        if (this.isBlocking()) {
            return SoundEvents.SHIELD_BLOCK;
        } else {
            return GuardVillagers.GUARD_HURT;
        }
    }

    @Override
    protected SoundEvent getDeathSound() {
        return GuardVillagers.GUARD_DEATH;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel world, DamageSource source, boolean causedByPlayer) {
        if (this.isSummoned()) {
            return;
        }
        if (this.isHired()) {
            this.dropAllHiredGear();
            return;
        }
        for (int i = 0; i < this.guardInventory.getContainerSize(); ++i) {
            ItemStack itemstack = this.guardInventory.getItem(i);
            RandomSource random = level().getRandom();
            float dropChance = this.equipmentDropChanceOverride != null
                    ? this.equipmentDropChanceOverride
                    : GuardEffectiveConfig.chanceToDropEquipment(this);
            if (!itemstack.isEmpty() && !EnchantmentHelper.has(itemstack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP) && random.nextFloat() < dropChance) {
                this.spawnAtLocation(itemstack);
            }
        }
    }

    private void dropAllHiredGear() {
        for (int i = 0; i < this.guardInventory.getContainerSize(); ++i) {
            ItemStack stack = this.guardInventory.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            this.spawnAtLocation(stack.copy());
            this.guardInventory.setItem(i, ItemStack.EMPTY);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    private void protectHiredEquipment() {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0F);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        if (nbt.contains("Hired") && !nbt.getBoolean("Hired") && isTame()) {
            hotvFollowerId = getOwnerUUID();
            setOwnerUUID(null);
            setTame(false, false);
        }
        this.setGuardEntityVariant(nbt.getInt("Type"));
        this.kickTicks = nbt.getInt("KickTicks");
        this.setFollowable(!nbt.contains(NBT_FOLLOWABLE) || nbt.getBoolean(NBT_FOLLOWABLE));
        if (nbt.hasUUID(NBT_SUMMON_OWNER) && nbt.hasUUID(NBT_SUMMON_CONTRACT)) {
            this.summonOwner = nbt.getUUID(NBT_SUMMON_OWNER);
            this.summonContract = nbt.getUUID(NBT_SUMMON_CONTRACT);
            this.summonExpiresAt = nbt.getLong(NBT_SUMMON_EXPIRES);
        }
        this.setFollowing(nbt.getBoolean("Following"));
        this.interacting = nbt.getBoolean("Interacting");
        this.setPatrolling(nbt.getBoolean("Patrolling"));
        this.shieldCoolDown = nbt.getInt("ShieldCooldown");
        this.kickCoolDown = nbt.getInt("KickCooldown");
        this.lastGossipDecayTime = nbt.getLong("LastGossipDecay");
        this.lastGossipTime = nbt.getLong("LastGossipTime");
        this.spawnWithArmor = nbt.getBoolean("SpawnWithArmor");
        if (nbt.contains("SpecialGuardType")) {
            this.specialGuardType = ResourceLocation.tryParse(nbt.getString("SpecialGuardType"));
        }
        if (nbt.contains(NBT_INLINE_DEFINITION)) {
            this.restoreInlineDefinition(nbt.getString(NBT_INLINE_DEFINITION));
        }
        this.treatAsHeroOfTheVillage = nbt.getBoolean("TreatAsHeroOfTheVillage");
        this.hireableOverride = nbt.contains("HireableOverride") ? nbt.getBoolean("HireableOverride") : null;
        this.followHeroOverride = nbt.contains("FollowHeroOverride") ? nbt.getBoolean("FollowHeroOverride") : null;
        this.skipLootTables = nbt.getBoolean("SkipLootTables");
        this.applyEquipmentOverridesAfterLoot = nbt.getBoolean("ApplyEquipmentOverridesAfterLoot");
        this.blockGui = nbt.getBoolean("BlockGui");
        this.lockEquipment = nbt.getBoolean("LockEquipment");
        this.immutableEquipment = nbt.getBoolean("ImmutableEquipment");
        this.attackPlayers = nbt.getBoolean("AttackPlayers");
        if (nbt.contains("AttackMobs")) {
            List<ResourceLocation> mobs = new ArrayList<>();
            for (Tag el : nbt.getList("AttackMobs", Tag.TAG_STRING)) {
                ResourceLocation id = ResourceLocation.tryParse(el.getAsString());
                if (id != null) mobs.add(id);
            }
            this.attackMobs = mobs;
        } else {
            this.attackMobs = List.of();
        }
        this.grantedSpells.clear();
        if (nbt.contains("GrantedSpells")) {
            for (Tag el : nbt.getList("GrantedSpells", Tag.TAG_COMPOUND)) {
                GrantedSpell granted = GrantedSpell.fromNbt((CompoundTag) el);
                if (granted != null) {
                    this.grantedSpells.add(granted);
                }
            }
        }
        if (nbt.contains(NBT_HIRING_ITEMS)) {
            List<String> hiringItems = new ArrayList<>();
            for (Tag el : nbt.getList(NBT_HIRING_ITEMS, Tag.TAG_STRING)) {
                hiringItems.add(el.getAsString());
            }
            this.hiringItemsOverride = List.copyOf(hiringItems);
        } else if (nbt.contains(NBT_LEGACY_HIRING_ITEM)) {
            this.hiringItemsOverride = List.of(nbt.getString(NBT_LEGACY_HIRING_ITEM));
        } else {
            this.hiringItemsOverride = List.of();
        }
        List<GuardPermanentEffect> effects = new ArrayList<>();
        for (Tag el : nbt.getList(NBT_PERMANENT_EFFECTS, Tag.TAG_COMPOUND)) {
            GuardPermanentEffect effect = GuardPermanentEffect.fromNbt((CompoundTag) el);
            if (effect != null) {
                effects.add(effect);
            }
        }
        this.permanentEffects = List.copyOf(effects);
        this.hiringCostOverride = nbt.contains("HiringCostOverride") ? nbt.getInt("HiringCostOverride") : null;
        this.equipmentDropChanceOverride = nbt.contains("EquipmentDropChanceOverride")
                ? nbt.getFloat("EquipmentDropChanceOverride")
                : null;
        this.deathLootTable = nbt.contains("DeathLootTable")
                ? ResourceLocation.tryParse(nbt.getString("DeathLootTable"))
                : null;
        this.deathDropItems = new ArrayList<>();
        if (nbt.contains("DeathDropItems")) {
            ListTag deathDropsNbt = nbt.getList("DeathDropItems", Tag.TAG_COMPOUND);
            for (int i = 0; i < deathDropsNbt.size(); i++) {
                ItemStack.parse(this.registryAccess(), deathDropsNbt.getCompound(i))
                        .ifPresent(this.deathDropItems::add);
            }
        }
        this.specialEntityData = nbt.contains("SpecialEntityData") ? nbt.getCompound("SpecialEntityData") : new CompoundTag();
        this.configOverrides = readConfigOverridesFromNbt(nbt);
        if (nbt.contains("BuffPriority")) {
            try { this.buffPriority = GuardVillagersConfig.SupportBuffPriority.valueOf(nbt.getString("BuffPriority")); }
            catch (IllegalArgumentException ignored) { this.buffPriority = GuardVillagersConfig.supportBuffPriority; }
        }
        if (nbt.contains("FollowFormation")) {
            try { this.followFormation = GuardVillagersConfig.FollowFormation.valueOf(nbt.getString("FollowFormation")); }
            catch (IllegalArgumentException ignored) { this.followFormation = GuardVillagersConfig.FollowFormation.FREE; }
        }

        if (nbt.contains("PatrolPosX")) {
            int x = nbt.getInt("PatrolPosX");
            int y = nbt.getInt("PatrolPosY");
            int z = nbt.getInt("PatrolPosZ");
            this.entityData.set(GUARD_POS, Optional.ofNullable(new BlockPos(x, y, z)));
        }

        ListTag listtag = nbt.getList("Gossips", 10);
        this.gossips.update(new Dynamic<>(NbtOps.INSTANCE, listtag));

        ListTag listnbt = nbt.getList("Inventory", 10);
        for (int i = 0; i < listnbt.size(); ++i) {
            CompoundTag nbtnbt = listnbt.getCompound(i);
            int slot = nbtnbt.getByte("Slot") & 255;

            if (slot >= 0 && slot < this.guardInventory.getContainerSize()) {
                ItemStack stack = ItemStack.parse(this.registryAccess(), nbtnbt).orElse(ItemStack.EMPTY);
                this.guardInventory.setItem(slot, stack);

                if (slot <= 3) {
                    EquipmentSlot equipSlot = switch(slot) {
                        case 0 -> EquipmentSlot.HEAD;
                        case 1 -> EquipmentSlot.CHEST;
                        case 2 -> EquipmentSlot.LEGS;
                        case 3 -> EquipmentSlot.FEET;
                        default -> null;
                    };
                    if (equipSlot != null) {
                        this.setItemSlot(equipSlot, stack);
                    }
                } else if (slot == 4) {
                    this.setItemSlot(EquipmentSlot.OFFHAND, stack);
                } else if (slot == 5) {
                    this.setItemSlot(EquipmentSlot.MAINHAND, stack);
                }
            }
        }

        if (! level().isClientSide) {
            this.readPersistentAngerSaveData(level(), nbt);
        }
        if (this.isHired()) {
            this.protectHiredEquipment();
        }
        this.magic().readNbt(nbt);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        nbt.putInt("Type", this.getGuardEntityVariant());
        nbt.putInt("KickTicks", this.kickTicks);
        nbt.putInt("ShieldCooldown", this.shieldCoolDown);
        nbt.putInt("KickCooldown", this.kickCoolDown);
        nbt.putBoolean("Following", this.isFollowing());
        nbt.putBoolean("Interacting", this.interacting);
        nbt.putBoolean("Patrolling", this.isPatrolling());
        nbt.putBoolean("SpawnWithArmor", this.spawnWithArmor);
        if (this.specialGuardType != null) {
            nbt.putString("SpecialGuardType", this.specialGuardType.toString());
        }
        if (this.inlineDefinitionSource != null) {
            nbt.putString(NBT_INLINE_DEFINITION, this.inlineDefinitionSource.toString());
        }
        nbt.putBoolean("TreatAsHeroOfTheVillage", this.treatAsHeroOfTheVillage);
        if (this.hireableOverride != null) {
            nbt.putBoolean("HireableOverride", this.hireableOverride);
        }
        if (this.followHeroOverride != null) {
            nbt.putBoolean("FollowHeroOverride", this.followHeroOverride);
        }
        nbt.putBoolean("SkipLootTables", this.skipLootTables);
        nbt.putBoolean("ApplyEquipmentOverridesAfterLoot", this.applyEquipmentOverridesAfterLoot);
        nbt.putBoolean("BlockGui", this.blockGui);
        nbt.putBoolean(NBT_FOLLOWABLE, this.isFollowable());
        if (this.isSummoned()) {
            nbt.putUUID(NBT_SUMMON_OWNER, this.summonOwner);
            nbt.putUUID(NBT_SUMMON_CONTRACT, this.summonContract);
            nbt.putLong(NBT_SUMMON_EXPIRES, this.summonExpiresAt);
        }
        nbt.putBoolean("LockEquipment", this.lockEquipment);
        nbt.putBoolean("ImmutableEquipment", this.immutableEquipment);
        nbt.putBoolean("AttackPlayers", this.attackPlayers);
        if (!this.attackMobs.isEmpty()) {
            ListTag attackMobsNbt = new ListTag();
            for (ResourceLocation id : this.attackMobs) attackMobsNbt.add(StringTag.valueOf(id.toString()));
            nbt.put("AttackMobs", attackMobsNbt);
        }
        if (!this.grantedSpells.isEmpty()) {
            ListTag grantedNbt = new ListTag();
            for (GrantedSpell granted : this.grantedSpells) {
                grantedNbt.add(granted.toNbt());
            }
            nbt.put("GrantedSpells", grantedNbt);
        }
        if (!this.hiringItemsOverride.isEmpty()) {
            ListTag hiringItemsNbt = new ListTag();
            for (String entry : this.hiringItemsOverride) {
                hiringItemsNbt.add(StringTag.valueOf(entry));
            }
            nbt.put(NBT_HIRING_ITEMS, hiringItemsNbt);
        }
        if (!this.permanentEffects.isEmpty()) {
            ListTag effectsNbt = new ListTag();
            for (GuardPermanentEffect effect : this.permanentEffects) {
                effectsNbt.add(effect.toNbt());
            }
            nbt.put(NBT_PERMANENT_EFFECTS, effectsNbt);
        }
        if (this.hiringCostOverride != null) {
            nbt.putInt("HiringCostOverride", this.hiringCostOverride);
        }
        if (this.equipmentDropChanceOverride != null) {
            nbt.putFloat("EquipmentDropChanceOverride", this.equipmentDropChanceOverride);
        }
        if (this.deathLootTable != null) {
            nbt.putString("DeathLootTable", this.deathLootTable.toString());
        }
        if (!this.deathDropItems.isEmpty()) {
            ListTag deathDropsNbt = new ListTag();
            for (ItemStack stack : this.deathDropItems) {
                CompoundTag stackNbt = new CompoundTag();
                deathDropsNbt.add(stack.save(this.registryAccess(), stackNbt));
            }
            nbt.put("DeathDropItems", deathDropsNbt);
        }
        if (!this.specialEntityData.isEmpty()) {
            nbt.put("SpecialEntityData", this.specialEntityData.copy());
        }
        if (!this.configOverrides.isEmpty()) {
            nbt.putString("ConfigOverrides", writeConfigOverridesJson(this.configOverrides));
        }
        nbt.putString("BuffPriority", this.buffPriority.name());
        nbt.putString("FollowFormation", this.followFormation.name());
        nbt.putLong("LastGossipTime", this.lastGossipTime);
        nbt.putLong("LastGossipDecay", this.lastGossipDecayTime);

        ListTag listnbt = new ListTag();
        for (int i = 0; i < this.guardInventory.getContainerSize(); ++i) {
            ItemStack itemstack = this.guardInventory.getItem(i);
            if (!itemstack.isEmpty()) {
                CompoundTag nbtnbt = new CompoundTag();
                nbtnbt.putByte("Slot", (byte) i);
                listnbt.add(itemstack.save(this.registryAccess(), nbtnbt));
            }
        }
        nbt.put("Inventory", listnbt);

        if (this.getPatrolPos() != null) {
            nbt.putInt("PatrolPosX", this.getPatrolPos().getX());
            nbt.putInt("PatrolPosY", this.getPatrolPos().getY());
            nbt.putInt("PatrolPosZ", this.getPatrolPos().getZ());
        }

        nbt.put("Gossips", this.gossips.store(NbtOps.INSTANCE));
        this.addPersistentAngerSaveData(nbt);
        this.magic().writeNbt(nbt);
    }

    @Override
    protected void completeUsingItem() {
        if (this.isUsingItem()) {
            InteractionHand hand = this.getUsedItemHand();
            if (!this.useItem.equals(this.getItemInHand(hand))) {
                this.releaseUsingItem();
            } else {
                if (!this.useItem.isEmpty() && this.isUsingItem()) {
                    this.triggerItemUseEffects(this.useItem, 16);
                    ItemStack used = this.useItem;
                    int countBefore = used.getCount();
                    ItemStack itemStack = used.finishUsingItem(this.level(), this);
                    if (itemStack == used && used.getCount() == countBefore && GuardEatFoodGoal.isConsumable(used)) {
                        used.shrink(1);
                    }
                    if (itemStack != used) {
                        this.setItemInHand(hand, itemStack);
                    }
                    this.releaseUsingItem();
                }
            }
        }
    }

    private void maybeDecayGossip() {
        long i = level().getGameTime();
        if (this.lastGossipDecayTime == 0L) {
            this.lastGossipDecayTime = i;
        } else if (i >= this.lastGossipDecayTime + 24000L) {
            this.gossips.decay();
            this.lastGossipDecayTime = i;
        }
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        if (this.guardInventory == null) {
            return ItemStack.EMPTY;
        }
        switch (slot) {
            case HEAD:
                return this.guardInventory.getItem(0);
            case CHEST:
                return this.guardInventory.getItem(1);
            case LEGS:
                return this.guardInventory.getItem(2);
            case FEET:
                return this.guardInventory.getItem(3);
            case OFFHAND:
                return this.guardInventory.getItem(4);
            case MAINHAND:
                return this.guardInventory.getItem(MAINHAND_INVENTORY_SLOT);
            default:
                return ItemStack.EMPTY;
        }
    }

    public GossipContainer getGossips() {
        return this.gossips;
    }

    public int getPlayerEntityReputation(Player player) {
        return this.gossips.getReputation(player.getUUID(), (gossipType) -> true);
    }

    public boolean grantsHeroOfTheVillageInteractions() {
        return treatAsHeroOfTheVillage;
    }

    public boolean playerHasHeroInteractionAccess(Player player) {
        return player.hasEffect(MobEffects.HERO_OF_THE_VILLAGE) || grantsHeroOfTheVillageInteractions();
    }

    @Nullable
    public ResourceLocation getSpecialGuardType() {
        return specialGuardType;
    }

    public Optional<SpecialGuardDefinition> getSpecialDefinition() {
        if (this.specialGuardType == null) {
            return Optional.empty();
        }
        Optional<SpecialGuardDefinition> registered = SpecialGuardRegistry.INSTANCE.get(this.specialGuardType);
        return registered.isPresent() ? registered : Optional.ofNullable(this.appliedDefinition);
    }

    public void setInlineDefinitionSource(JsonObject source) {
        this.inlineDefinitionSource = source.deepCopy();
    }

    private void restoreInlineDefinition(String raw) {
        try {
            JsonObject source = JsonParser.parseString(raw).getAsJsonObject();
            this.inlineDefinitionSource = source;
            this.appliedDefinition = SpecialGuardDefinition.parse(ContractTerms.INLINE_GUARD_ID, source);
        } catch (RuntimeException error) {
            GuardVillagers.LOGGER.error("Failed to restore inline special guard on {}", this.getUUID(), error);
        }
    }

    public void setAppliedDefinition(@Nullable SpecialGuardDefinition appliedDefinition) {
        this.appliedDefinition = appliedDefinition;
    }

    public void setSpecialGuardType(@Nullable ResourceLocation specialGuardType) {
        this.specialGuardType = specialGuardType;
    }

    public Map<String, JsonElement> getConfigOverrides() {
        return configOverrides;
    }

    public void setConfigOverrides(Map<String, JsonElement> configOverrides) {
        this.configOverrides = configOverrides != null ? Map.copyOf(configOverrides) : Map.of();
    }

    public CompoundTag getSpecialEntityData() {
        return specialEntityData;
    }

    public void setTreatAsHeroOfTheVillage(boolean treatAsHeroOfTheVillage) {
        this.treatAsHeroOfTheVillage = treatAsHeroOfTheVillage;
    }

    @Nullable
    public Boolean getHireableOverride() {
        return hireableOverride;
    }

    public void setHireableOverride(@Nullable Boolean hireableOverride) {
        this.hireableOverride = hireableOverride;
    }

    @Nullable
    public Boolean getFollowHeroOverride() {
        return followHeroOverride;
    }

    public void setFollowHeroOverride(@Nullable Boolean followHeroOverride) {
        this.followHeroOverride = followHeroOverride;
    }

    public void setSkipLootTables(boolean skipLootTables) {
        this.skipLootTables = skipLootTables;
    }

    public void setApplyEquipmentOverridesAfterLoot(boolean applyEquipmentOverridesAfterLoot) {
        this.applyEquipmentOverridesAfterLoot = applyEquipmentOverridesAfterLoot;
    }

    public boolean blocksGuardGui() {
        return blockGui;
    }

    public void setBlockGui(boolean blockGui) {
        this.blockGui = blockGui;
    }

    public boolean isEquipmentLocked() {
        return lockEquipment;
    }

    public void setLockEquipment(boolean lockEquipment) {
        this.lockEquipment = lockEquipment;
    }

    public boolean isEquipmentImmutable() {
        return immutableEquipment;
    }

    public void setImmutableEquipment(boolean immutableEquipment) {
        this.immutableEquipment = immutableEquipment;
    }

    public boolean shouldAttackPlayers() {
        return attackPlayers;
    }

    public void setAttackPlayers(boolean attackPlayers) {
        this.attackPlayers = attackPlayers;
    }

    public List<ResourceLocation> getAttackMobs() {
        return attackMobs;
    }

    public void setAttackMobs(List<ResourceLocation> attackMobs) {
        this.attackMobs = attackMobs;
    }

    public List<String> getHiringItemsOverride() {
        return hiringItemsOverride;
    }

    public void setHiringItemsOverride(List<String> hiringItemsOverride) {
        this.hiringItemsOverride = List.copyOf(hiringItemsOverride);
    }

    public void setPermanentEffects(List<GuardPermanentEffect> permanentEffects) {
        this.permanentEffects = List.copyOf(permanentEffects);
        this.permanentEffects.forEach(effect -> effect.ensureApplied(this));
    }

    @Nullable
    public Integer getHiringCostOverride() {
        return hiringCostOverride;
    }

    public void setHiringCostOverride(@Nullable Integer hiringCostOverride) {
        this.hiringCostOverride = hiringCostOverride;
    }

    public void setEquipmentDropChanceOverride(@Nullable Float equipmentDropChanceOverride) {
        this.equipmentDropChanceOverride = equipmentDropChanceOverride;
    }

    public void setDeathLootTable(@Nullable ResourceLocation deathLootTable) {
        this.deathLootTable = deathLootTable;
    }

    public void setDeathDropItems(List<ItemStack> items) {
        this.deathDropItems = new ArrayList<>(items);
    }

    private void dropSpecialDeathLoot(ServerLevel world, DamageSource damageSource) {
        if (this.isHired()) {
            return;
        }
        if (this.deathLootTable != null) {
            LootTable lootTable = world.getServer().reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, this.deathLootTable));
            LootParams.Builder builder = new LootParams.Builder(world)
                    .withParameter(LootContextParams.THIS_ENTITY, this)
                    .withParameter(LootContextParams.ORIGIN, this.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, damageSource);
            Entity attacker = damageSource.getEntity();
            if (attacker != null) {
                builder.withParameter(LootContextParams.ATTACKING_ENTITY, attacker);
            }
            Entity directAttacker = damageSource.getDirectEntity();
            if (directAttacker != null) {
                builder.withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, directAttacker);
            }
            for (ItemStack stack : lootTable.getRandomItems(builder.create(LootContextParamSets.ENTITY))) {
                if (!stack.isEmpty()) {
                    this.spawnAtLocation(stack);
                }
            }
        }
        for (ItemStack stack : this.deathDropItems) {
            if (!stack.isEmpty()) {
                this.spawnAtLocation(stack.copy());
            }
        }
    }

    public boolean canPlayerOpenGui(Player player) {
        if (!blockGui) {
            return true;
        }
        return isHired() && player.getUUID().equals(getOwnerUUID());
    }

    public boolean canPlayerUseHeroControls(Player player) {
        if (blockGui) {
            return isHired() && player.getUUID().equals(getOwnerUUID());
        }
        return true;
    }

    private static Map<String, JsonElement> readConfigOverridesFromNbt(CompoundTag nbt) {
        if (!nbt.contains("ConfigOverrides")) {
            return Map.of();
        }
        JsonObject root = JsonParser.parseString(nbt.getString("ConfigOverrides")).getAsJsonObject();
        Map<String, JsonElement> overrides = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            overrides.put(entry.getKey(), entry.getValue());
        }
        return overrides;
    }

    private static String writeConfigOverridesJson(Map<String, JsonElement> overrides) {
        JsonObject root = new JsonObject();
        overrides.forEach(root::add);
        return root.toString();
    }

    @Nullable
    public LivingEntity getOwner() {
        try {
            UUID uuid = this.getOwnerId();
            if (uuid == null) return null;
            Player player = level().getPlayerByUUID(uuid);
            if (player == null) return null;
            if (this.isHired()) return player;
            if (blockGui) return null;
            if (GuardEffectiveConfig.followHero(this) && !playerHasHeroInteractionAccess(player)) return null;
            return player;
        } catch (IllegalArgumentException illegalargumentexception) {
            return null;
        }
    }

    public boolean isOwnedBy(LivingEntity entityIn) {
        return entityIn == this.getOwner();
    }

    @Nullable
    public UUID getOwnerId() {
        return isTame() ? getOwnerUUID() : hotvFollowerId;
    }

    public void setOwnerId(@Nullable UUID uuid) {
        if (isTame()) setOwnerUUID(uuid);
        else hotvFollowerId = uuid;
    }

    public boolean trySpellMeleeWeaponHit(Entity target) {
        ((LivingEntityAccessor) this).guardvillagers$setLastAttackedTicks(0);
        return outsideMeleeSwings(() -> doHurtTarget(target));
    }

    public boolean isMeleeSwingBusy() {
        return GuardCompat.isBetterMobCombatLoaded() && GuardMobCombatCompat.isSwingBusy(this);
    }

    public boolean outsideMeleeSwings(BooleanSupplier action) {
        return GuardCompat.isBetterMobCombatLoaded()
                ? GuardMobCombatCompat.outsideSwings(this, action)
                : action.getAsBoolean();
    }

    public void kick(Entity target) {
        if (target instanceof LivingEntity livingTarget) {
            livingTarget.knockback(
                    KICK_KNOCKBACK,
                    Mth.sin(this.getYRot() * Mth.DEG_TO_RAD),
                    -Mth.cos(this.getYRot() * Mth.DEG_TO_RAD)
            );
        }
        this.kickTicks = KICK_TICKS;
        this.level().broadcastEntityEvent(this, KICK_STATUS);
        this.lookAt(target, KICK_LOOK_TURN, KICK_LOOK_TURN);
    }

    public void onMeleeHit(Entity target) {
        this.getMainHandItem().hurtAndBreak(MELEE_HIT_WEAR, this, EquipmentSlot.MAINHAND);
        if (target instanceof LivingEntity livingTarget) {
            magic().onMeleeHit(livingTarget);
        }
    }

    @Override
    public void handleEntityEvent(byte status) {
        if (status == KICK_STATUS) {
            this.kickTicks = KICK_TICKS;
        } else {
            super.handleEntityEvent(status);
        }
    }

    @Override
    public boolean isImmobile() {
        return this.interacting || super.isImmobile();
    }

    @Override
    public void die(DamageSource damageSource) {
        if (level() instanceof ServerLevel serverWorld) {
            if (this.isSummoned()) {
                SummonedGuardState.get(serverWorld.getServer()).remove(this.getUUID());
            } else {
                dropSpecialDeathLoot(serverWorld, damageSource);
            }
        }
        if ((level().getDifficulty() == Difficulty.NORMAL || level().getDifficulty() == Difficulty.HARD) && damageSource.getEntity() instanceof Zombie) {
            ZombieVillager zombieguard = this.convertTo(EntityType.ZOMBIE_VILLAGER, true);
            if (level().getDifficulty() != Difficulty.HARD && this.random.nextBoolean() || zombieguard == null) {
                return;
            }
            zombieguard.finalizeSpawn((ServerLevelAccessor) level(), level().getCurrentDifficultyAt(zombieguard.blockPosition()), MobSpawnType.CONVERSION, new Zombie.ZombieGroupData(false, true));
            if (!this.isSilent()) level().levelEvent(null, 1026, this.blockPosition(), 0);
            this.discard();
        }
        super.die(damageSource);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) {
            magic().dismissSummons();
        }
        super.remove(reason);
    }

    @Override
    public SoundEvent getEatingSound(ItemStack stack) {
        return super.getEatingSound(stack);
    }

    @Override
    public ItemStack eat(Level world, ItemStack stack, FoodProperties food) {
        this.heal(food.nutrition());
        world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5F, world.random.nextFloat() * 0.1F + 0.9F);
        super.eat(world, stack, food);
        return stack;
    }

    @Override
    public void aiStep() {
        if (this.kickTicks > 0)
            --this.kickTicks;
        if (this.kickCoolDown > 0)
            --this.kickCoolDown;
        if (this.shieldCoolDown > 0)
            --this.shieldCoolDown;
        if (this.getHealth() < this.getMaxHealth() && this.tickCount % 200 == 0) {
            this.heal(GuardEffectiveConfig.amountOfHealthRegenerated(this));
        }
        if (spawnWithArmor && this.level() instanceof ServerLevel serverWorld) {
            if (!skipLootTables) {
                for (EquipmentSlot equipmentslottype : EquipmentSlot.values()) {
                    List<ItemStack> rolled = this.getStacksFromLootTable(equipmentslottype, serverWorld);
                    if (!rolled.isEmpty()) {
                        this.setItemSlot(equipmentslottype, rolled.getFirst());
                    }
                }
                this.applyThemedArmorFromMainHand(serverWorld);
                this.rollSpellSlotLoot(serverWorld);
            }
            if (applyEquipmentOverridesAfterLoot && specialGuardType != null) {
                getSpecialDefinition().ifPresent(definition ->
                        SpecialGuardApplicator.applyEquipmentOverrides(this, definition, serverWorld));
                applyEquipmentOverridesAfterLoot = false;
            }
            this.spellCastGraceTicks = 40;
            this.spawnWithArmor = false;
        }
        if (!level().isClientSide) this.updatePersistentAnger((ServerLevel) level(), true);
        this.updateSwingTime();
        super.aiStep();
    }

    @Override
    public void tick() {
        this.maybeDecayGossip();
        super.tick();

        this.magic().tick();
        tickSpellSwing();

        if (!this.level().isClientSide) {
            LivingEntity target = this.getTarget();
            if (target != null && !target.isAlive()) {
                this.setTarget(null);
            } else if (target != null && !this.isCastingSpell() && !this.isCastingMeleeSpell() && !this.canAttack(target)) {
                this.setTarget(null);
            }
            if (this.spellCastGraceTicks > 0) {
                this.spellCastGraceTicks--;
            }
            magic().refresh();
            if (this.isSummoned() && this.tickCount % SUMMON_CHECK_INTERVAL == 0 && this.level().getGameTime() >= this.summonExpiresAt) {
                this.departSummoned();
            }
            if (!this.permanentEffects.isEmpty() && this.tickCount % PERMANENT_EFFECT_REFRESH_TICKS == 0) {
                this.permanentEffects.forEach(effect -> effect.ensureApplied(this));
            }
        }

        if (!this.level().isClientSide) {
            tickDelayedTasks();
            GuardDebugManager.tickGoalDebug(this);
            GuardDebugManager.tickAnimationDebug(this);
        }
    }

    private void tickDelayedTasks() {
        if (delayedTasks.isEmpty()) {
            return;
        }
        int pending = delayedTasks.size();
        for (int i = 0; i < pending; i++) {
            Pair<Integer, Runnable> task = delayedTasks.poll();
            if (task == null) {
                break;
            }
            int ticksLeft = task.getFirst() - 1;
            if (ticksLeft <= 0) {
                task.getSecond().run();
            } else {
                delayedTasks.add(new Pair<>(ticksLeft, task.getSecond()));
            }
        }
    }

    @Override
    public void travel(Vec3 movementInput) {
        if (this.onGround()) {
            movementInput = this.magic().adjustTravel(movementInput);
        }
        super.travel(movementInput);
    }

    private void applyThemedArmorFromMainHand(ServerLevel serverWorld) {
        ItemStack mainHand = getMainHandItem();
        if (mainHand.isEmpty()) {
            return;
        }
        GuardArmorThemeManager.ResolvedArmorTheme theme = GuardArmorThemeManager.INSTANCE.resolve(mainHand);
        if (theme != null) {
            equipThemedArmor(theme, serverWorld);
        }
    }

    private void equipThemedArmor(GuardArmorThemeManager.ResolvedArmorTheme theme, ServerLevel serverWorld) {
        Registry<Item> itemRegistry = serverWorld.registryAccess().registryOrThrow(Registries.ITEM);
        Map<EquipmentSlot, String> armorSlots = new java.util.LinkedHashMap<>();
        if (theme.head()  != null) armorSlots.put(EquipmentSlot.HEAD,  theme.head());
        if (theme.chest() != null) armorSlots.put(EquipmentSlot.CHEST, theme.chest());
        if (theme.legs()  != null) armorSlots.put(EquipmentSlot.LEGS,  theme.legs());
        if (theme.feet()  != null) armorSlots.put(EquipmentSlot.FEET,  theme.feet());

        for (Map.Entry<EquipmentSlot, String> entry : armorSlots.entrySet()) {
            EquipmentSlot slot = entry.getKey();
            int invIndex = switch (slot) {
                case HEAD -> 0;
                case CHEST -> 1;
                case LEGS -> 2;
                case FEET -> 3;
                default -> -1;
            };

            if (invIndex == -1) continue;

            if (!guardInventory.getItem(invIndex).isEmpty()) {
                ResourceLocation robeId = ResourceLocation.tryParse(entry.getValue());
                if (robeId != null && itemRegistry.containsKey(robeId)) {
                    ItemStack robe = new ItemStack(itemRegistry.get(robeId));

                    this.setItemSlot(slot, robe);
                    this.guardInventory.setItem(invIndex, robe);

                    if (!this.level().isClientSide()) {
                        ((ServerLevel) this.level()).getChunkSource().broadcastAndSend(
                                this,
                                new ClientboundSetEquipmentPacket(
                                        this.getId(),
                                        List.of(new Pair<>(slot, robe))
                                )
                        );
                    }
                }
            }
        }
    }

    public boolean isWindingUpSpell() {
        return this.isCastingSpell() && this.getUseItem().isEmpty();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return SIZE_BY_POSE.getOrDefault(pose, EntityDimensions.scalable(0.6F, 1.95F));
    }

    @Override
    protected void blockUsingShield(LivingEntity entityIn) {
        super.blockUsingShield(entityIn);
        if (entityIn.getMainHandItem().getItem() instanceof AxeItem) this.disableShield(true, entityIn.getMainHandItem().getItem());
    }

    @Override
    public void hurtCurrentlyUsedShield(float amount) {
        if (isShield(this.useItem)) {
            if (amount >= 3.0F) {
                int i = 1 + Mth.floor(amount);
                InteractionHand hand = this.getUsedItemHand();
                EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
                this.useItem.hurtAndBreak(i, this, slot);
                if (this.useItem.isEmpty()) {
                    if (hand == InteractionHand.MAIN_HAND) {
                        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    } else {
                        this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                    }
                    this.useItem = ItemStack.EMPTY;
                    this.playSound(SoundEvents.SHIELD_BREAK, 0.8F, 0.8F + level().random.nextFloat() * 0.4F);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);

        if (damaged && amount > 0) {
            if (source.getEntity() instanceof Player player) {
                boolean ownerAttack = this.isHired() && player.getUUID().equals(this.getOwnerUUID());
                if (!ownerAttack) {
                    int reputationLoss = GuardEffectiveConfig.reputationLostOnAttack(this);
                    if (reputationLoss > 0) {
                        this.gossips.add(player.getUUID(), GossipType.MAJOR_NEGATIVE, reputationLoss);
                    }
                }
            }
        }

        return damaged;
    }

    @Override
    public void startUsingItem(InteractionHand hand) {
        super.startUsingItem(hand);
        ItemStack itemstack = this.getItemInHand(hand);
        if (isShield(itemstack)) {
            AttributeInstance modifiableattributeinstance = this.getAttribute(Attributes.MOVEMENT_SPEED);
            modifiableattributeinstance.removeModifier(USE_ITEM_SPEED_PENALTY);
            modifiableattributeinstance.addTransientModifier(USE_ITEM_SPEED_PENALTY);
        }
    }

    @Override
    public void releaseUsingItem() {
        super.releaseUsingItem();
        if (this.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(USE_ITEM_SPEED_PENALTY.id()))
            this.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(USE_ITEM_SPEED_PENALTY);
    }

    public void disableShield(boolean increase, Item item) {
        float chance = 0.25F;
        if (increase) chance += 0.75;
        if (this.random.nextFloat() < chance) {
            this.shieldCoolDown = 100;
            this.releaseUsingItem();
            level().broadcastEntityEvent(this, (byte) 30);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(GUARD_VARIANT, 0);
        builder.define(DATA_CHARGING_STATE, false);
        builder.define(KICKING, false);
        builder.define(FOLLOWING, false);
        builder.define(FOLLOWABLE, true);
        builder.define(GUARD_POS, Optional.empty());
        builder.define(PATROLLING, false);
        builder.define(RUNNING_TO_EAT, false);
        builder.define(CASTING_SPELL, false);
        builder.define(CASTING_MELEE_SPELL, false);
        builder.define(CAST_PROGRESS, 0);
        builder.define(SPELL_SWING_TICKS, 0);
        builder.define(CAST_ANIMATION_ID, "");
        builder.define(CAST_HOLD_ANIMATION_ID, "");
        builder.define(RELEASE_ANIMATION_ID, "");
        builder.define(SWING_ANIMATION_ID, "");
        builder.define(SWING_ANIMATION_SPEED, 1f);
        builder.define(ANIMATION_SEQUENCE, 0);
        builder.define(CAST_ANIMATION_SPIN, 0f);
        builder.define(CAST_STARTED_AT, 0L);
        builder.define(CAST_LENGTH_TICKS, 0);
        builder.define(CAST_CHANNEL_TICKS, 0);
        builder.define(CAST_ANIMATION_SPEED, 1f);
        builder.define(CAST_ANIMATION_PITCH, true);
        builder.define(SYNCED_CAST_SPELL_ID, "");
        builder.define(IS_BEAMING, false);
        builder.define(BEAM_DATA, new CompoundTag());
        builder.define(BANNER, ItemStack.EMPTY);
        super.defineSynchedData(builder);
    }

    public boolean isCharging() {
        return this.entityData.get(DATA_CHARGING_STATE);
    }

    public void setChargingCrossbowGuard(boolean charging) {
        this.entityData.set(DATA_CHARGING_STATE, charging);
    }

    public boolean isKicking() {
        return this.entityData.get(KICKING);
    }

    public void setKicking(boolean kicking) {
        this.entityData.set(KICKING, kicking);
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance localDifficulty) {
        this.handDropChances[EquipmentSlot.MAINHAND.getIndex()] = 100.0F;
        this.handDropChances[EquipmentSlot.OFFHAND.getIndex()] = 100.0F;
        this.spawnWithArmor = true;
    }

    public List<ItemStack> getStacksFromLootTable(EquipmentSlot slot, ServerLevel serverWorld) {
        if (EQUIPMENT_SLOT_ITEMS.containsKey(slot)) {
            LootTable loot = serverWorld.getServer().reloadableRegistries().getLootTable(EQUIPMENT_SLOT_ITEMS.get(slot));
            LootParams.Builder lootcontext$builder = (new LootParams.Builder((ServerLevel) level()).withParameter(LootContextParams.THIS_ENTITY, this));
            return loot.getRandomItems(lootcontext$builder.create(GuardEntityLootTables.SLOT));
        }
        return List.of();
    }

    public void rollSpellSlotLoot(ServerLevel serverWorld) {
        ItemStack rolled = magic().rollSpellSlotLoot(serverWorld);
        if (!rolled.isEmpty()) {
            setSpellSlotStack(rolled);
        }
    }

    public int getGuardEntityVariant() {
        return this.entityData.get(GUARD_VARIANT);
    }

    public void setGuardEntityVariant(int typeId) {
        this.entityData.set(GUARD_VARIANT, typeId);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new KickGoal(this));
        this.goalSelector.addGoal(0, new GuardEatFoodGoal(this));
        this.goalSelector.addGoal(0, new RaiseShieldGoal(this));
        this.goalSelector.addGoal(1, new GuardRunToEatGoal(this));
        this.goalSelector.addGoal(1, new MeleeRetreatForHealingGoal(this, 1.1D));
        this.goalSelector.addGoal(2, new RangedCrossbowAttackPassiveGoal<>(this, 1.0D, 8.0F));
        GuardMagic.engine().registerGoals(this, this.goalSelector);
        this.goalSelector.addGoal(2, new StaffCasterDefensiveGoal(this));
        this.goalSelector.addGoal(2, new RangedBowAttackPassiveGoal<GuardEntity>(this, 0.5D, 20, 15.0F) {
            @Override
            public boolean canUse() {
                return GuardEntity.this.getTarget() != null && this.isBowInMainhand() && !GuardEntity.this.isEating() && !GuardEntity.this.isBlocking();
            }

            private boolean isBowInMainhand() {
                return GuardItemTags.isBowLikeWeapon(GuardEntity.this.getMainHandItem());
            }

            @Override
            public void tick() {
                super.tick();
                if (GuardEntity.this.isPatrolling()) {
                    GuardEntity.this.getNavigation().stop();
                    GuardEntity.this.getMoveControl().strafe(0.0F, 0.0F);
                }
            }

            @Override
            public boolean canContinueToUse() {
                return (this.canUse() || !GuardEntity.this.getNavigation().isDone()) && this.isBowInMainhand();
            }
        });
        this.goalSelector.addGoal(3, new GuardEntityMeleeGoal(this, 0.8D, true));
        this.goalSelector.addGoal(3, new GuardEntity.FollowHeroGoal(this));
        this.goalSelector.addGoal(3, new BehindOwnerFormationGoal(this));
        this.goalSelector.addGoal(3, new HolyAreaAnchorGoal(this, 1.1D, HolyAreaAnchorGoal.rangedOrCaster()));

        if (GuardVillagersConfig.guardEntitysRunFromPolarBears)
            this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, PolarBear.class, 12.0F, 1.0D, 1.2D, bear -> !GuardMagic.isSummon(bear)));
        this.goalSelector.addGoal(3, new MoveBackToVillageGoal(this, 0.5D, false));
        this.goalSelector.addGoal(3, new GolemRandomStrollInVillageGoal(this, 0.5D));
        this.goalSelector.addGoal(3, new MoveThroughVillageGoal(this, 0.5D, false, 4, () -> false));
        if (GuardVillagersConfig.guardEntitysOpenDoors) this.goalSelector.addGoal(3, new GuardInteractDoorGoal(this, true));
        if (GuardVillagersConfig.guardEntityFormation) this.goalSelector.addGoal(5, new FollowShieldGuards(this));
        if (GuardVillagersConfig.clericHealing) this.goalSelector.addGoal(6, new RunToClericGoal(this));
        if (GuardVillagersConfig.armorerRepairGuardEntityArmor)
            this.goalSelector.addGoal(6, new ArmorerRepairGuardArmorGoal(this));
        this.goalSelector.addGoal(4, new WalkBackToCheckPointGoal(this, 0.5D));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, AbstractVillager.class, 8.0F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new GuardLookAtAndStopMovingWhenBeingTheInteractionTarget(this));
        this.targetSelector.addGoal(5, new GuardEntity.DefendVillageGuardEntityGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Ravager.class, true));
        this.targetSelector.addGoal(2, (new HurtByTargetGoal(this, GuardEntity.class, IronGolem.class)).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Witch.class, true));
        this.targetSelector.addGoal(3, new HeroHurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new HeroHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Raider.class, true));
        if (GuardVillagersConfig.attackAllMobs) {
            this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, true,
                    GuardTargeting::isProactiveHuntTarget));
        }
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::isAngryAt));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Zombie.class, true));
        this.targetSelector.addGoal(4, new ResetUniversalAngerTargetGoal<>(this, false));
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float pullProgress) {
        this.shieldCoolDown = 8;

        if (this.getMainHandItem().getItem() instanceof CrossbowItem crossbowItem) {
            ItemStack crossbow = this.getMainHandItem();

            if (!CrossbowItem.isCharged(crossbow)) {
                ItemStack ammo = this.getProjectile(crossbow);
                if (ammo.isEmpty()) {
                    ammo = new ItemStack(Items.ARROW);
                }

                crossbow.set(
                        DataComponents.CHARGED_PROJECTILES,
                        ChargedProjectiles.of(List.of(ammo.copyWithCount(1)))
                );
            }

            crossbowItem.performShooting(
                    this.level(),
                    this,
                    InteractionHand.MAIN_HAND,
                    crossbow,
                    3.15F,
                    1.0F,
                    target
            );
            return;
        }

        if (!(this.getMainHandItem().getItem() instanceof BowItem)) return;

        InteractionHand hand = null;
        ItemStack weapon = ItemStack.EMPTY;

        for (InteractionHand h : InteractionHand.values()) {
            ItemStack stack = this.getItemInHand(h);
            if (stack.getItem() instanceof BowItem) {
                hand = h;
                weapon = stack;
                break;
            }
        }

        if (hand == null || !(weapon.getItem() instanceof BowItem)) return;

        ItemStack arrow = this.getProjectile(weapon);
        if (arrow.isEmpty()) {
            arrow = new ItemStack(Items.ARROW);
        }

        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(weapon);
        AbstractArrow projectile = ProjectileUtil.getMobArrow(this, arrow, pullProgress, weapon);

        GuardDebugManager.broadcast(this,
                "🎯 Created projectile: " + projectile.getClass().getSimpleName() + " (id=" + projectile.getId() + ")",
                ChatFormatting.GRAY);

        double rangedDamage = 0.0;
        Optional<Holder.Reference<Attribute>> rangedAttrEntryOpt = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("ranged_weapon", "damage"));

        if (rangedAttrEntryOpt.isPresent()) {
            Holder<Attribute> rangedAttrEntry = rangedAttrEntryOpt.get();
            if (this.getAttributes().hasAttribute(rangedAttrEntry)) {
                rangedDamage = this.getAttributeValue(rangedAttrEntry);
            }
        }

        HolderLookup.RegistryLookup<Enchantment> registry = this.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        int powerLevel = enchantments.getLevel(registry.getOrThrow(Enchantments.POWER));
        if (powerLevel > 0) {
            projectile.setBaseDamage(projectile.getBaseDamage() + powerLevel * 0.5D + 0.5D);
        }

        projectile.setBaseDamage(projectile.getBaseDamage() + rangedDamage / 3);

        if (enchantments.getLevel(registry.getOrThrow(Enchantments.FLAME)) > 0) {
            projectile.setRemainingFireTicks(100);
        }

        this.magic().onArrowShot(projectile);

        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333D) - projectile.getY();
        double dz = target.getZ() - this.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);

        projectile.shoot(dx, dy + dist * 0.2D, dz, 1.6F, 14 - this.level().getDifficulty().getId() * 4);

        GuardDebugManager.broadcast(this,
                "🚀 Arrow velocity set: dx=" + String.format("%.2f", dx) + ", dy=" + String.format("%.2f", dy) + ", dz=" + String.format("%.2f", dz),
                ChatFormatting.GRAY);

        this.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        this.level().addFreshEntity(projectile);

        GuardDebugManager.broadcast(this,
                "🌍 Arrow spawned in world at " + projectile.blockPosition(),
                ChatFormatting.GRAY);

        weapon.hurtAndBreak(1, this, EquipmentSlot.MAINHAND);

        GuardDebugManager.broadcast(this, "🏹 Arrow launched!", ChatFormatting.GREEN);
    }

    @Override
    public void setItemSlot(EquipmentSlot slotIn, ItemStack stack) {
        super.setItemSlot(slotIn, stack);
        switch (slotIn) {
            case HEAD -> {
                if (this.guardInventory.getItem(0).isEmpty())
                    this.guardInventory.setItem(0, stack);
            }
            case CHEST -> {
                if (this.guardInventory.getItem(1).isEmpty())
                    this.guardInventory.setItem(1, stack);
            }
            case LEGS -> {
                if (this.guardInventory.getItem(2).isEmpty())
                    this.guardInventory.setItem(2, stack);
            }
            case FEET -> {
                if (this.guardInventory.getItem(3).isEmpty())
                    this.guardInventory.setItem(3, stack);
            }
            case OFFHAND -> this.guardInventory.setItem(4, stack);
            case MAINHAND -> {
                this.guardInventory.setItem(MAINHAND_INVENTORY_SLOT, stack);
                magic().refresh();
            }
            default -> {}
        }
    }

    public int getGuardVariant() {
        return this.entityData.get(GUARD_VARIANT);
    }

    @Override
    public ItemStack getProjectile(ItemStack shootable) {
        if (shootable.getItem() instanceof ProjectileWeaponItem) {
            Predicate<ItemStack> predicate = ((ProjectileWeaponItem) shootable.getItem()).getSupportedHeldProjectiles();
            ItemStack itemstack = ProjectileWeaponItem.getHeldProjectile(this, predicate);
            return itemstack.isEmpty() ? new ItemStack(Items.ARROW) : itemstack;
        } else {
            return ItemStack.EMPTY;
        }
    }

    public int getKickTicks() {
        return this.kickTicks;
    }

    public boolean isFollowing() {
        return this.entityData.get(FOLLOWING);
    }

    public void setFollowing(boolean following) {
        this.entityData.set(FOLLOWING, following && this.isFollowable());
    }

    public boolean isFollowable() {
        return this.entityData.get(FOLLOWABLE);
    }

    public void setFollowable(boolean followable) {
        this.entityData.set(FOLLOWABLE, followable);
        if (!followable) {
            this.entityData.set(FOLLOWING, false);
        }
    }

    public boolean isHired() {
        return isTame();
    }

    public void setHired(boolean hired) {
        setTame(hired, false);
        if (hired) {
            this.protectHiredEquipment();
        }
    }

    public void releaseGuard() {
        setTame(false, false);
        setOwnerUUID(null);
        hotvFollowerId = null;
        setFollowing(false);
        this.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
        this.setDropChance(EquipmentSlot.OFFHAND, 1.0F);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel world, AgeableMob entity) {
        return null;
    }

    public void registerSpellSummon(LivingEntity entity) {
        if (entity != null) {
            spellSummons.add(entity.getUUID());
            entity.addTag("guardvillagers:spell_summon");
            entity.addTag("guardvillagers:summon_of:" + getStringUUID());
        }
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return super.isAlliedTo(other) || magic().treatsAsAlly(other);
    }

    public boolean isSpellSummon(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        if (magic().ownsSummon(entity)) {
            return true;
        }
        pruneSpellSummons();
        return spellSummons.contains(entity.getUUID())
                || entity.getTags().contains("guardvillagers:summon_of:" + getStringUUID());
    }

    private void pruneSpellSummons() {
        spellSummons.removeIf(id -> {
            if (!(level() instanceof ServerLevel serverWorld)) {
                return false;
            }
            Entity entity = serverWorld.getEntity(id);
            return entity == null || !entity.isAlive();
        });
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return GuardTargeting.passesGuardFilters(this, target) && super.canAttack(target);
    }

    @Override
    public void rideTick() {
        super.rideTick();
        if (this.getVehicle() instanceof PathfinderMob creatureentity) {
            this.yBodyRot = creatureentity.yBodyRot;
        }
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    @Override
    public void setTarget(LivingEntity entity) {
        if (entity instanceof GuardEntity || entity instanceof Villager || entity instanceof IronGolem)
            return;
        super.setTarget(entity);
    }

    public void gossip(Villager villager, long gameTime) {
        if ((gameTime < this.lastGossipTime || gameTime >= this.lastGossipTime + 1200L) && (gameTime < ((VillagerAccessor) villager).guardvillagers$getLastGossipTime() || gameTime >= ((VillagerAccessor) villager).guardvillagers$getLastGossipTime() + 1200L)) {
            this.gossips.transferFrom(villager.getGossips(), this.random, 10);
            this.lastGossipTime = gameTime;
            ((VillagerAccessor) villager).guardvillagers$setLastGossipTime(gameTime);
        }
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        this.setChargingCrossbowGuard(charging);
    }

    @Override
    public void blockedByShield(LivingEntity entityIn) {
        if (this.isKicking()) {
            this.setKicking(false);
        }
        super.blockedByShield(entityIn);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack heldStack = player.getItemInHand(hand);

        if (GuardHiring.canBeHired(this) && !player.isSecondaryUseActive()) {
            List<String> hiringEntries = GuardHiring.entriesFor(this);
            int cost = GuardHiring.costFor(this);
            if (GuardHiring.matches(heldStack, hiringEntries)) {
                if (!this.level().isClientSide()) {
                    if (heldStack.getCount() >= cost) {
                        if (!player.getAbilities().instabuild) {
                            heldStack.shrink(cost);
                        }
                        this.hireBy(player);
                    } else {
                        player.displayClientMessage(Component.translatable("guardvillagers.hiring.not_enough",
                                cost, Component.translatable(heldStack.getItem().getDescriptionId())), true);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (!this.level().isClientSide() && hand == InteractionHand.MAIN_HAND) {
                player.displayClientMessage(Component.translatable(HIRING_HINT_KEY, cost, GuardHiring.describe(hiringEntries)), true);
            }
        }

        if (this.isHired()) {
            if (!this.isOwnedBy(player)) {
                if (!this.level().isClientSide()) {
                    player.displayClientMessage(Component.translatable("guardvillagers.hiring.already_hired"), true);
                }
                return InteractionResult.CONSUME;
            }
        }

        boolean sneaking = player.isSecondaryUseActive();
        if (!sneaking || GuardCompat.isRpgDialogueLoaded()) {
            if (this.canPlayerManage(player) && player instanceof ServerPlayer serverPlayer) {
                this.openGui(serverPlayer);
                return InteractionResult.SUCCESS;
            }
            if (!sneaking) {
                return InteractionResult.CONSUME;
            }
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void onReputationEventFrom(ReputationEventType interaction, Entity entity) {

    }

    @Override
    public void containerChanged(Container sender) {
        if (!this.level().isClientSide()) {
            this.syncWornBanner();
            magic().refresh();
        }
    }

    @Override
    public void hurtArmor(DamageSource damageSource, float damage) {
        if (this.isHired() || this.immutableEquipment) {
            return;
        }
        if (damage >= 0.0F) {
            damage = damage / 4.0F;
            if (damage < 1.0F) {
                damage = 1.0F;
            }
            var list = Arrays.stream(EquipmentSlot.values()).filter(EquipmentSlot::isArmor).toList();
            for (int i = 0; i < this.guardInventory.getContainerSize(); ++i) {
                if (i >= list.size()) break;
                ItemStack itemstack = this.guardInventory.getItem(i);

                if ((!damageSource.is(DamageTypes.ON_FIRE) || !itemstack.getItem().components().has(DataComponents.FIRE_RESISTANT)) && itemstack.getItem() instanceof ArmorItem) {
                    itemstack.hurtAndBreak((int) damage, this, list.get(i));
                }
            }
        }
    }

    @Override
    public void thunderHit(ServerLevel world, LightningBolt lightning) {
        if (!GuardVillagersConfig.lightningConvertsGuardToWitch) {
            super.thunderHit(world, lightning);
            return;
        }
        if (world.getDifficulty() != Difficulty.PEACEFUL) {
            Witch witchentity = EntityType.WITCH.create(world);
            if (witchentity == null) return;
            witchentity.copyPosition(this);
            witchentity.finalizeSpawn(world, world.getCurrentDifficultyAt(witchentity.blockPosition()), MobSpawnType.CONVERSION, null);
            witchentity.setNoAi(this.isNoAi());
            witchentity.setCustomName(this.getCustomName());
            witchentity.setCustomNameVisible(this.isCustomNameVisible());
            witchentity.setPersistenceRequired();
            world.tryAddFreshEntityWithPassengers(witchentity);
            this.discard();
        } else {
            super.thunderHit(world, lightning);
        }
    }

    @Override
    public UUID getPersistentAngerTarget() {
        return this.persistentAngerTarget;
    }

    @Override
    public void setPersistentAngerTarget(UUID arg0) {
        this.persistentAngerTarget = arg0;
    }

    @Override
    public int getRemainingPersistentAngerTime() {
        return this.remainingPersistentAngerTime;
    }

    @Override
    public void setRemainingPersistentAngerTime(int arg0) {
        this.remainingPersistentAngerTime = arg0;
    }

    @Override
    public void startPersistentAngerTimer() {
        this.setRemainingPersistentAngerTime(angerTime.sample(random));
    }

    public boolean canPlayerManage(Player player) {
        boolean hasHeroAccess = playerHasHeroInteractionAccess(player);
        boolean configValues = hasHeroAccess && GuardEffectiveConfig.giveGuardStuffHotv(this)
                || hasHeroAccess && GuardEffectiveConfig.setGuardPatrolHotv(this)
                || hasHeroAccess && GuardEffectiveConfig.giveGuardStuffHotv(this) && GuardEffectiveConfig.setGuardPatrolHotv(this)
                || hasHeroAccess && this.getPlayerEntityReputation(player) >= GuardEffectiveConfig.reputationRequirement(this)
                || hasHeroAccess && !GuardEffectiveConfig.giveGuardStuffHotv(this) && !GuardEffectiveConfig.setGuardPatrolHotv(this)
                || this.isOwnedBy(player);
        return this.getTarget() != player && this.isEffectiveAi() && configValues && this.canPlayerOpenGui(player);
    }

    public boolean isOwnedBy(Player player) {
        return this.getOwnerId() != null && this.getOwnerId().equals(player.getUUID());
    }

    public void hireBy(Player player) {
        this.setOwnerUUID(player.getUUID());
        this.setTame(true, false);
        this.hotvFollowerId = null;
        this.setFollowing(true);
        this.protectHiredEquipment();
        player.displayClientMessage(Component.translatable(HIRED_KEY), true);
    }

    public boolean dismissBy(Player player) {
        if (!this.isHired() || !this.isOwnedBy(player)) {
            return false;
        }
        if (this.isSummoned()) {
            this.departSummoned();
            return true;
        }
        this.releaseGuard();
        player.displayClientMessage(Component.translatable(RELEASED_KEY), true);
        return true;
    }

    public void markSummoned(UUID owner, UUID contract, long expiresAt) {
        this.summonOwner = owner;
        this.summonContract = contract;
        this.summonExpiresAt = expiresAt;
        this.setLockEquipment(true);
        this.setFollowable(true);
        this.setFollowing(true);
        this.setPersistenceRequired();
    }

    public boolean isSummoned() {
        return this.summonOwner != null && this.summonContract != null;
    }

    public void departSummoned() {
        if (!(this.level() instanceof ServerLevel serverWorld) || this.isRemoved()) {
            return;
        }
        serverWorld.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(DEPART_PARTICLE_HEIGHT), this.getZ(),
                DEPART_PARTICLE_COUNT, DEPART_PARTICLE_SPREAD, DEPART_PARTICLE_SPREAD, DEPART_PARTICLE_SPREAD, DEPART_PARTICLE_SPEED);
        serverWorld.playSound(null, this.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        SummonedGuardState.get(serverWorld.getServer()).remove(this.getUUID());
        ServerPlayer owner = serverWorld.getServer().getPlayerList().getPlayer(this.summonOwner);
        if (owner != null) {
            owner.displayClientMessage(Component.translatable(DEPARTED_KEY, this.getDisplayName()), false);
        }
        this.discard();
    }

    public void openGui(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        this.interacting = true;
        if (!this.level().isClientSide()) {
            MenuRegistry.openExtendedMenu(player, new GuardScreenHandlerFactory());
        }
    }

    public void setGuardVariant(int i) {
        this.entityData.set(GUARD_VARIANT, i);
    }

    private class GuardScreenHandlerFactory implements ExtendedMenuProvider {
        private GuardEntity guard() {
            return GuardEntity.this;
        }

        @Override
        public Component getDisplayName() {
            return this.guard().getDisplayName();
        }

        @Override
        public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player player) {
            var guardInv = this.guard().guardInventory;
            return new GuardVillagerScreenHandler(syncId, inv, guardInv, this.guard(), GuardMagic.engine().id());
        }

        @Override
        public void saveExtraData(FriendlyByteBuf buf) {
            GuardData.PACKET_CODEC.encode(buf, new GuardData(guard().getId(), GuardMagic.engine().id()));
        }
    }

    public boolean isEating() {
        return GuardEatFoodGoal.isConsumable(this.getUseItem()) && this.isUsingItem();
    }

    public boolean isPatrolling() {
        return this.entityData.get(PATROLLING);
    }

    public void setPatrolling(boolean patrolling) {
        this.entityData.set(PATROLLING, patrolling);
    }

    public GuardVillagersConfig.SupportBuffPriority getBuffPriority() {
        return buffPriority;
    }

    public void setBuffPriority(GuardVillagersConfig.SupportBuffPriority priority) {
        this.buffPriority = priority;
    }

    public void cycleBuffPriority() {
        GuardVillagersConfig.SupportBuffPriority[] values = GuardVillagersConfig.SupportBuffPriority.values();
        this.buffPriority = values[(this.buffPriority.ordinal() + 1) % values.length];
    }

    public GuardVillagersConfig.FollowFormation getFollowFormation() {
        return followFormation;
    }

    public void setFollowFormation(GuardVillagersConfig.FollowFormation formation) {
        this.followFormation = formation;
    }

    public void cycleFollowFormation() {
        GuardVillagersConfig.FollowFormation[] values = GuardVillagersConfig.FollowFormation.values();
        this.followFormation = values[(this.followFormation.ordinal() + 1) % values.length];
    }

    @Override
    public boolean canFireProjectileWeapon(ProjectileWeaponItem item) {
        return item instanceof BowItem
                || item instanceof CrossbowItem
                || GuardItemTags.isRangedDamageWeapon(new ItemStack(item))
                || super.canFireProjectileWeapon(item);
    }

    public static class GuardEntityData implements SpawnGroupData {
        public final int variantData;

        public GuardEntityData(int type) {
            this.variantData = type;
        }
    }

    public static class DefendVillageGuardEntityGoal extends TargetGoal {
        private final GuardEntity guard;
        private LivingEntity villageAggressorTarget;

        public DefendVillageGuardEntityGoal(GuardEntity guardIn) {
            super(guardIn, false, true);
            this.guard = guardIn;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET, Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            AABB box = this.guard.getBoundingBox().inflate(10.0D, 8.0D, 10.0D);
            List<Villager> list = guard.level().getEntitiesOfClass(Villager.class, box);
            List<Player> list1 = guard.level().getEntitiesOfClass(Player.class, box);
            for (Villager villager : list) {
                for (Player player : list1) {
                    int i = villager.getPlayerReputation(player);
                    if (i <= GuardEffectiveConfig.reputationRequirementToBeAttacked(this.guard)) {
                        this.villageAggressorTarget = player;
                    }
                }
            }
            return villageAggressorTarget != null && !villageAggressorTarget.hasEffect(MobEffects.HERO_OF_THE_VILLAGE) && !this.villageAggressorTarget.isSpectator() && !((Player) this.villageAggressorTarget).isCreative();
        }

        @Override
        public void start() {
            this.guard.setTarget(this.villageAggressorTarget);
            super.start();
        }
    }

    public static class FollowHeroGoal extends Goal {
        private static final double CLOSE_RANGE = 3.0D;
        private static final double HIRED_TELEPORT_RANGE = 12.0D;

        public final GuardEntity guard;

        public FollowHeroGoal(GuardEntity mob) {
            this.guard = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public void tick() {
            LivingEntity owner = guard.getOwner();
            if (owner == null) {
                guard.getNavigation().stop();
                return;
            }

            double distance = guard.distanceTo(owner);
            if (guard.isHired() && distance > HIRED_TELEPORT_RANGE) {
                guard.getNavigation().stop();
                Vec3 safeTeleportPos = findSafeTeleportNear(guard, owner);
                if (safeTeleportPos == null) return;
                guard.moveTo(safeTeleportPos.x, safeTeleportPos.y, safeTeleportPos.z, owner.getYRot(), owner.getXRot());
                guard.setDeltaMovement(Vec3.ZERO);
                guard.getLookControl().setLookAt(owner, 30.0F, 30.0F);
                return;
            }

            if (distance > CLOSE_RANGE) {
                guard.getNavigation().moveTo(owner, 0.7D);
                guard.getLookControl().setLookAt(owner, 30.0F, 30.0F);
            } else {
                guard.getNavigation().stop();
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public boolean canUse() {
            if (!guard.isFollowing() || guard.getOwner() == null) return false;
            LivingEntity target = guard.getTarget();
            return target == null || !target.isAlive();
        }

        @Override
        public void stop() {
            this.guard.getNavigation().stop();
        }
    }

    private static Vec3 findSafeTeleportNear(GuardEntity guard, LivingEntity owner) {
        Level world = guard.level();
        if (!(world instanceof ServerLevel serverWorld)) return null;

        RandomSource rng = guard.getRandom();
        BlockPos ownerPos = owner.blockPosition();

        for (int attempt = 0; attempt < 10; attempt++) {
            int dx = rng.nextIntBetweenInclusive(-3, 3);
            int dz = rng.nextIntBetweenInclusive(-3, 3);
            int x = ownerPos.getX() + dx;
            int z = ownerPos.getZ() + dz;
            int surfaceY = serverWorld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos teleportPos = new BlockPos(x, surfaceY, z);
            if (world.getBlockState(teleportPos).isAir()
                    && world.getBlockState(teleportPos.above()).isAir()) {
                return Vec3.atBottomCenterOf(teleportPos);
            }
        }
        return null;
    }

    public boolean isHoldingHolyFocus() {
        return magic().hasHealingSpells() || magic().hasSupportSpells();
    }

    public boolean isPriest() {
        return GuardCombatRole.resolve(this)
                == GuardCombatRole.SupportRole.PRIEST;
    }

    public boolean hasFoodInOffhand() {
        ItemStack off = this.getOffhandItem();
        if (off.isEmpty()) return false;

        FoodProperties food = off.get(DataComponents.FOOD);
        if (food != null) return true;

        return off.getUseAnimation() == UseAnim.EAT;
    }

    

    public boolean isShield(ItemStack stack) {
        if (stack.isEmpty()) return false;
        
        if (stack.getItem() instanceof ShieldItem) return true;
        
        return stack.getUseAnimation() == UseAnim.BLOCK;
    }

    

    public boolean hasShield() {
        return isShield(this.getOffhandItem());
    }
}