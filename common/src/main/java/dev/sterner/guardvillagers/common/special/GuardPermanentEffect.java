package dev.sterner.guardvillagers.common.special;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public record GuardPermanentEffect(ResourceLocation effectId, int amplifier, boolean ambient, boolean showParticles) {

    private static final String KEY_ID = "Id";
    private static final String KEY_AMPLIFIER = "Amplifier";
    private static final String KEY_AMBIENT = "Ambient";
    private static final String KEY_SHOW_PARTICLES = "ShowParticles";

    public void ensureApplied(LivingEntity entity) {
        BuiltInRegistries.MOB_EFFECT.getHolder(effectId).ifPresent(effect -> {
            MobEffectInstance current = entity.getEffect(effect);
            if (current == null || current.getAmplifier() < amplifier || !current.isInfiniteDuration()) {
                entity.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, amplifier, ambient, showParticles));
            }
        });
    }

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        nbt.putString(KEY_ID, effectId.toString());
        nbt.putInt(KEY_AMPLIFIER, amplifier);
        nbt.putBoolean(KEY_AMBIENT, ambient);
        nbt.putBoolean(KEY_SHOW_PARTICLES, showParticles);
        return nbt;
    }

    @Nullable
    public static GuardPermanentEffect fromNbt(CompoundTag nbt) {
        ResourceLocation id = ResourceLocation.tryParse(nbt.getString(KEY_ID));
        if (id == null) {
            return null;
        }
        return new GuardPermanentEffect(id, nbt.getInt(KEY_AMPLIFIER), nbt.getBoolean(KEY_AMBIENT), nbt.getBoolean(KEY_SHOW_PARTICLES));
    }
}
