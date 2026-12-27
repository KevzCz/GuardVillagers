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

public interface GuardMagicBrain {

    void refresh();

    void tick();

    boolean hasSpellSources();

    boolean shouldUseProjectileCasting();

    boolean hasCastablePhysicalMeleeSpell();

    boolean isMagicCastingWeapon();

    boolean hasSupportSpells();

    boolean hasHealingSpells();

    boolean hasSupportBuffSpells();

    boolean hasAllyBuffSong();

    float combatSongCastRange(LivingEntity target);

    boolean hasArcherySpells();

    boolean hasProjectileSpells();

    boolean hasAnyCastableCombatMagic(@Nullable LivingEntity target);

    boolean shouldCloseInToCast(LivingEntity target);

    boolean isSpellbladeActive();

    boolean isEngineCasting();

    String castProgressLabel();

    void interruptCast();

    void endCastProcess();

    void onMeleeHit(LivingEntity target);

    Vec3 adjustTravel(Vec3 movementInput);

    void onArrowShot(AbstractArrow projectile);

    boolean ownsSummon(LivingEntity entity);

    boolean treatsAsAlly(Entity other);

    void dismissSummons();

    ItemStack rollSpellSlotLoot(ServerLevel level);

    ItemStack rollSpellPool(ServerLevel level, List<ResourceLocation> pools, int minTier, int maxTier);

    void fillSpellBook(ServerLevel level, ItemStack book, int spells, List<ResourceLocation> pools);

    GuardRangedSpellWeaving rangedWeaving(RangedWeaponKind kind, RangedWeaponHandle handle);

    Map<ResourceLocation, Integer> cooldowns();

    void clearCooldowns();

    void clearCooldown(ResourceLocation spellId);

    void setCooldown(ResourceLocation spellId, int ticks);

    List<SpellListing> listSpells();

    void readNbt(CompoundTag nbt);

    void writeNbt(CompoundTag nbt);

    record SpellListing(ResourceLocation spellId, String category, String source, boolean granted) {}
}
