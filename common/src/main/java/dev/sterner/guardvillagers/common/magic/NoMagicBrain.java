package dev.sterner.guardvillagers.common.magic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public final class NoMagicBrain implements GuardMagicBrain {

    public static final NoMagicBrain INSTANCE = new NoMagicBrain();
    private static final String NO_CAST = "-";

    private NoMagicBrain() {}

    @Override
    public void refresh() {
    }

    @Override
    public void tick() {
    }

    @Override
    public boolean hasSpellSources() {
        return false;
    }

    @Override
    public boolean shouldUseProjectileCasting() {
        return false;
    }

    @Override
    public boolean hasCastablePhysicalMeleeSpell() {
        return false;
    }

    @Override
    public boolean isMagicCastingWeapon() {
        return false;
    }

    @Override
    public boolean hasSupportSpells() {
        return false;
    }

    @Override
    public boolean hasHealingSpells() {
        return false;
    }

    @Override
    public boolean hasSupportBuffSpells() {
        return false;
    }

    @Override
    public boolean hasAllyBuffSong() {
        return false;
    }

    @Override
    public float combatSongCastRange(LivingEntity target) {
        return 0.0F;
    }

    @Override
    public boolean hasArcherySpells() {
        return false;
    }

    @Override
    public boolean hasProjectileSpells() {
        return false;
    }

    @Override
    public boolean hasAnyCastableCombatMagic(@Nullable LivingEntity target) {
        return false;
    }

    @Override
    public boolean shouldCloseInToCast(LivingEntity target) {
        return false;
    }

    @Override
    public boolean isSpellbladeActive() {
        return false;
    }

    @Override
    public boolean isEngineCasting() {
        return false;
    }

    @Override
    public String castProgressLabel() {
        return NO_CAST;
    }

    @Override
    public void interruptCast() {
    }

    @Override
    public void endCastProcess() {
    }

    @Override
    public void onMeleeHit(LivingEntity target) {
    }

    @Override
    public Vec3 adjustTravel(Vec3 movementInput) {
        return movementInput;
    }

    @Override
    public void onArrowShot(AbstractArrow projectile) {
    }

    @Override
    public boolean ownsSummon(LivingEntity entity) {
        return false;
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
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack rollSpellPool(ServerLevel level, List<ResourceLocation> pools, int minTier, int maxTier) {
        return ItemStack.EMPTY;
    }

    @Override
    public void fillSpellBook(ServerLevel level, ItemStack book, int spells, List<ResourceLocation> pools) {
    }

    @Override
    public GuardRangedSpellWeaving rangedWeaving(RangedWeaponKind kind, RangedWeaponHandle handle) {
        return GuardRangedSpellWeaving.NONE;
    }

    @Override
    public Map<ResourceLocation, Integer> cooldowns() {
        return Map.of();
    }

    @Override
    public void clearCooldowns() {
    }

    @Override
    public void clearCooldown(ResourceLocation spellId) {
    }

    @Override
    public void setCooldown(ResourceLocation spellId, int ticks) {
    }

    @Override
    public List<SpellListing> listSpells() {
        return List.of();
    }

    @Override
    public void readNbt(CompoundTag nbt) {
    }

    @Override
    public void writeNbt(CompoundTag nbt) {
    }
}
