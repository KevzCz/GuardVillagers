package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.ai.SpellbladeCombatHelper;
import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardEntityLootTables;
import dev.sterner.guardvillagers.common.entity.GuardSpellManager;
import dev.sterner.guardvillagers.common.entity.GuardSpellScrollRoller;
import dev.sterner.guardvillagers.common.entity.goal.spell.MeleeSpellHandler;
import dev.sterner.guardvillagers.common.magic.GuardMagicBrain;
import dev.sterner.guardvillagers.common.magic.GuardRangedSpellWeaving;
import dev.sterner.guardvillagers.common.magic.RangedWeaponHandle;
import dev.sterner.guardvillagers.common.magic.RangedWeaponKind;
import dev.sterner.guardvillagers.compat.GuardCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.api.spell.summon.SpellSummoned;
import net.spell_engine.internals.cost.SpellCooldownManager;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.internals.delivery.arrow.ArrowExtension;
import net.spell_engine.internals.delivery.arrow.ArrowHelper;
import net.spell_engine.internals.delivery.arrow.ArrowShootContext;
import net.spell_engine.internals.delivery.melee.Melee;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class SpellEngineGuardBrain implements GuardMagicBrain {

    private static final String COOLDOWN_GROUP_NAMESPACE = "group";
    private static final String NO_CAST = "-";
    private static final String PASSIVE_LABEL = "PASSIVE";
    private static final String ACTIVE_LABEL = "ACTIVE";
    private static final String LISTING_SEPARATOR = "  ";
    private static final String ARROW_LABEL = "🏹 Arrow carries: ";
    private static final String TEXTURE_ID = "texture_id";
    private static final String COLOR_RGBA = "color_rgba";
    private static final String INNER_COLOR_RGBA = "inner_color_rgba";
    private static final String WIDTH = "width";
    private static final String FLOW = "flow";
    private static final String LUMINANCE = "luminance";

    private final GuardEntity guard;
    private final GuardSpellManager spellManager;
    private final MeleeSpellHandler meleeSpellHandler;
    private final GuardSpellTriggers triggers;
    private final SpellCooldownManager cooldownManager;
    private int channelTickIndex = 0;
    @Nullable
    private SpellCast.Process spellCastProcess = null;
    private ArrowShootContext arrowShootContext = ArrowShootContext.empty();
    @Nullable
    private Melee.ActiveAttack meleeSkillAttack = null;
    @Nullable
    private Holder<Spell> activeMeleeSkill = null;
    @Nullable
    private Spell.Target.Beam cachedBeam = null;

    public SpellEngineGuardBrain(GuardEntity guard) {
        this.guard = guard;
        this.spellManager = new GuardSpellManager(guard);
        this.meleeSpellHandler = new MeleeSpellHandler(guard);
        this.triggers = new GuardSpellTriggers(guard, this);
        this.cooldownManager = new SpellCooldownManager(guard);
    }

    public GuardSpellManager getSpellManager() {
        return spellManager;
    }

    public SpellCooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public MeleeSpellHandler getMeleeSpellHandler() {
        return meleeSpellHandler;
    }

    public GuardSpellTriggers triggers() {
        return triggers;
    }

    public void setChannelTickIndex(int index) {
        this.channelTickIndex = index;
    }

    public int getChannelTickIndex() {
        return this.channelTickIndex;
    }

    public void setSpellCastProcess(@Nullable SpellCast.Process process) {
        this.spellCastProcess = process;
    }

    @Nullable
    public SpellCast.Process getSpellCastProcess() {
        return this.spellCastProcess;
    }

    @Nullable
    public Spell getCurrentSpell() {
        if (this.spellCastProcess != null && this.spellCastProcess.spell() != null) {
            return this.spellCastProcess.spell().value();
        }
        return null;
    }

    public void markArrowSpell(Holder<Spell> entry) {
        this.arrowShootContext.firedBySpell = true;
        this.arrowShootContext.activeSpells.add(entry);
    }

    public ArrowShootContext getArrowShootContext() {
        return this.arrowShootContext;
    }

    public void setMeleeSkillAttack(@Nullable Melee.ActiveAttack attack) {
        this.meleeSkillAttack = attack;
    }

    public void setActiveMeleeSkill(@Nullable Holder<Spell> spell) {
        this.activeMeleeSkill = spell;
    }

    @Nullable
    public Holder<Spell> getActiveMeleeSkill() {
        return this.activeMeleeSkill;
    }

    public void setActiveBeam(@Nullable Spell.Target.Beam beam) {
        this.cachedBeam = beam;
        if (guard.level().isClientSide()) {
            return;
        }
        if (beam == null) {
            guard.setBeamData(false, new CompoundTag());
            return;
        }
        CompoundTag beamNbt = new CompoundTag();
        beamNbt.putString(TEXTURE_ID, beam.texture_id);
        beamNbt.putLong(COLOR_RGBA, beam.color_rgba);
        beamNbt.putLong(INNER_COLOR_RGBA, beam.inner_color_rgba);
        beamNbt.putFloat(WIDTH, beam.width);
        beamNbt.putFloat(FLOW, beam.flow);
        beamNbt.putString(LUMINANCE, beam.luminance.name());
        guard.setBeamData(true, beamNbt);
    }

    @Nullable
    public Spell.Target.Beam getBeam() {
        if (!guard.hasSyncedBeam()) {
            return null;
        }
        if (guard.level().isClientSide() && cachedBeam == null) {
            CompoundTag beamNbt = guard.getBeamData();
            if (!beamNbt.isEmpty()) {
                Spell.Target.Beam beam = new Spell.Target.Beam();
                beam.texture_id = beamNbt.getString(TEXTURE_ID);
                beam.color_rgba = beamNbt.getLong(COLOR_RGBA);
                beam.inner_color_rgba = beamNbt.getLong(INNER_COLOR_RGBA);
                beam.width = beamNbt.getFloat(WIDTH);
                beam.flow = beamNbt.getFloat(FLOW);
                beam.luminance = Spell.Target.Beam.Luminance.valueOf(beamNbt.getString(LUMINANCE));
                cachedBeam = beam;
            }
        }
        return cachedBeam;
    }

    public boolean isSpellOnCooldown(ResourceLocation spellId) {
        return SpellRegistry.from(guard.level())
                .getHolder(spellId)
                .map(cooldownManager::isCoolingDown)
                .orElseGet(() -> cooldownManager.spellsOnCooldown().contains(spellId));
    }

    public int getSpellCooldownTicks(ResourceLocation spellId) {
        return SpellRegistry.from(guard.level())
                .getHolder(spellId)
                .map(cooldownManager::getCooldownDuration)
                .orElse(0);
    }

    public void setSpellCooldown(ResourceLocation spellId, int ticks) {
        if (ticks <= 0) {
            this.clearSpellCooldown(spellId);
            return;
        }
        SpellRegistry.from(guard.level())
                .getHolder(spellId)
                .ifPresent(entry -> cooldownManager.set(entry, ticks, true));
    }

    public void clearSpellCooldown(ResourceLocation spellId) {
        cooldownManager.remove(spellId);
        SpellRegistry.from(guard.level())
                .getHolder(spellId)
                .ifPresent(entry -> {
                    Spell spell = entry.value();
                    if (spell.cost != null && spell.cost.cooldown != null && spell.cost.cooldown.group != null) {
                        cooldownManager.remove(ResourceLocation.fromNamespaceAndPath(COOLDOWN_GROUP_NAMESPACE, spell.cost.cooldown.group));
                    }
                });
    }

    public void clearAllSpellCooldowns() {
        cooldownManager.reset(null);
    }

    public Map<ResourceLocation, Integer> getSpellCooldowns() {
        Map<ResourceLocation, Integer> copy = new LinkedHashMap<>();
        for (GuardSpellManager.CategorizedSpell spell : this.spellManager.getAllActiveSpells()) {
            int ticks = this.getSpellCooldownTicks(spell.spellId());
            if (ticks > 0) {
                copy.put(spell.spellId(), ticks);
            }
        }
        for (GuardSpellManager.CategorizedSpell spell : this.spellManager.getAllPassiveSpells()) {
            int ticks = this.getSpellCooldownTicks(spell.spellId());
            if (ticks > 0) {
                copy.put(spell.spellId(), ticks);
            }
        }
        return copy;
    }

    @Override
    public void refresh() {
        spellManager.refresh();
    }

    @Override
    public void tick() {
        triggers.tick();
        if (this.meleeSkillAttack != null && this.meleeSkillAttack.isFinished(guard.tickCount)) {
            this.meleeSkillAttack = null;
        }
        if (!guard.level().isClientSide()) {
            cooldownManager.tickUpdate();
        }
    }

    @Override
    public boolean hasSpellSources() {
        return !spellManager.getAllActiveSpells().isEmpty() || !spellManager.getAllPassiveSpells().isEmpty();
    }

    @Override
    public boolean shouldUseProjectileCasting() {
        return spellManager.shouldUseProjectileCasting();
    }

    @Override
    public boolean hasCastablePhysicalMeleeSpell() {
        return spellManager.hasCastablePhysicalMeleeSpell();
    }

    @Override
    public boolean isMagicCastingWeapon() {
        return spellManager.isMagicCastingWeapon();
    }

    @Override
    public boolean hasSupportSpells() {
        return spellManager.hasSupportSpells();
    }

    @Override
    public boolean hasHealingSpells() {
        return spellManager.hasHealingSpells();
    }

    @Override
    public boolean hasSupportBuffSpells() {
        return spellManager.hasSupportBuffSpells();
    }

    @Override
    public boolean hasAllyBuffSong() {
        return spellManager.getBestCastableAllyBuffSong().isPresent();
    }

    @Override
    public float combatSongCastRange(LivingEntity target) {
        return spellManager.getBestCastableCombatSong(target)
                .map(song -> spellManager.effectiveCastRange(song.entry()))
                .orElse(0.0F);
    }

    @Override
    public boolean hasArcherySpells() {
        return spellManager.hasArcherySpells();
    }

    @Override
    public boolean hasProjectileSpells() {
        return spellManager.hasProjectileSpells();
    }

    @Override
    public boolean hasAnyCastableCombatMagic(@Nullable LivingEntity target) {
        return spellManager.hasAnyCastableCombatMagic(target);
    }

    @Override
    public boolean shouldCloseInToCast(LivingEntity target) {
        return false;
    }

    @Override
    public boolean isSpellbladeActive() {
        return SpellbladeCombatHelper.isActive(guard);
    }

    @Override
    public boolean isEngineCasting() {
        return spellCastProcess != null;
    }

    @Override
    public String castProgressLabel() {
        if (spellCastProcess == null) {
            return NO_CAST;
        }
        int soFar = spellCastProcess.spellCastTicksSoFar(guard.level().getGameTime());
        return soFar + "/" + spellCastProcess.length();
    }

    @Override
    public void interruptCast() {
        setMeleeSkillAttack(null);
        setActiveMeleeSkill(null);
        setSpellCastProcess(null);
        setActiveBeam(null);
    }

    @Override
    public void endCastProcess() {
        setSpellCastProcess(null);
    }

    @Override
    public void onMeleeHit(LivingEntity target) {
        triggers.fire(GuardTriggerEvent.meleeImpact(guard, target, GuardCompat.isComboFinisher(guard),
                GuardCompat.isOffhandSwing(guard), activeMeleeSkill));
        meleeSpellHandler.triggerOnHitSpells(target);
    }

    @Override
    public Vec3 adjustTravel(Vec3 movementInput) {
        if (this.meleeSkillAttack == null) {
            return movementInput;
        }
        float slip = this.meleeSkillAttack.attack.movement_slip();
        if (slip <= 0) {
            return movementInput;
        }
        Vec3 forward = guard.getLookAngle();
        return movementInput.add(forward.x * slip, 0.0, forward.z * slip);
    }

    @Override
    public void onArrowShot(AbstractArrow projectile) {
        ArrowExtension arrow = (ArrowExtension) projectile;
        triggers.fire(GuardTriggerEvent.arrowShot(guard, arrow, arrowShootContext.firedBySpell));
        Supplier<Collection<ServerPlayer>> trackers = triggers.trackers();
        for (Holder<Spell> entry : arrowShootContext.activeSpells) {
            ArrowHelper.onArrowShot(arrow, guard, entry, trackers);
        }
        arrowShootContext = ArrowShootContext.empty();
        GuardDebugManager.broadcast(guard,
                () -> ARROW_LABEL + arrow.getCarriedSpells().stream()
                        .map(entry -> SpellEngineGuards.idOf(entry).toString())
                        .collect(Collectors.joining(LISTING_SEPARATOR)),
                ChatFormatting.AQUA);
    }

    @Override
    public boolean ownsSummon(LivingEntity entity) {
        return entity instanceof SpellSummoned
                && entity instanceof OwnableEntity tameable
                && guard.getUUID().equals(tameable.getOwnerUUID());
    }

    @Override
    public boolean treatsAsAlly(Entity other) {
        return false;
    }

    @Override
    public void dismissSummons() {
    }

    @Override
    public ItemStack rollSpellSlotLoot(ServerLevel level) {
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(GuardEntityLootTables.GUARD_SPELL_SLOT);
        LootParams.Builder builder = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, guard);
        List<ItemStack> stacks = loot.getRandomItems(builder.create(GuardEntityLootTables.SLOT));
        if (!stacks.isEmpty()) {
            return stacks.getFirst();
        }
        ItemStack scroll = GuardSpellScrollRoller.tryRoll(guard, level);
        return scroll != null ? scroll : ItemStack.EMPTY;
    }

    @Override
    public ItemStack rollSpellPool(ServerLevel level, List<ResourceLocation> pools, int minTier, int maxTier) {
        ItemStack scroll = GuardSpellScrollRoller.rollFromPools(guard, level, pools, minTier, maxTier);
        return scroll != null ? scroll : ItemStack.EMPTY;
    }

    @Override
    public void fillSpellBook(ServerLevel level, ItemStack book, int spells, List<ResourceLocation> pools) {
        GuardSpellScrollRoller.fillBook(guard, level, book, spells, pools);
    }

    @Override
    public GuardRangedSpellWeaving rangedWeaving(RangedWeaponKind kind, RangedWeaponHandle handle) {
        return new SpellEngineRangedWeaving(guard, kind, handle);
    }

    @Override
    public Map<ResourceLocation, Integer> cooldowns() {
        return getSpellCooldowns();
    }

    @Override
    public void clearCooldowns() {
        clearAllSpellCooldowns();
    }

    @Override
    public void clearCooldown(ResourceLocation spellId) {
        clearSpellCooldown(spellId);
    }

    @Override
    public void setCooldown(ResourceLocation spellId, int ticks) {
        setSpellCooldown(spellId, ticks);
    }

    @Override
    public List<SpellListing> listSpells() {
        List<GuardSpellManager.CategorizedSpell> all = new ArrayList<>(spellManager.getAllActiveSpells());
        all.addAll(spellManager.getAllPassiveSpells());
        List<SpellListing> listings = new ArrayList<>();
        for (GuardSpellManager.CategorizedSpell spell : all) {
            String category = (spell.isPassive() ? PASSIVE_LABEL : ACTIVE_LABEL) + LISTING_SEPARATOR + spell.category();
            listings.add(new SpellListing(spell.spellId(), category, spell.source().name(),
                    spell.source() == GuardSpellManager.ItemSource.GRANTED));
        }
        return listings;
    }

    @Override
    public void readNbt(CompoundTag nbt) {
        cooldownManager.readCustomDataFromNbt(nbt);
    }

    @Override
    public void writeNbt(CompoundTag nbt) {
        cooldownManager.writeCustomDataToNbt(nbt);
    }
}
