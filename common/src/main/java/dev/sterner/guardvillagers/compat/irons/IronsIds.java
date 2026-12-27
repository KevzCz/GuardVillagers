package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.magic.GuardMagic;
import net.minecraft.resources.ResourceLocation;

public final class IronsIds {

    public static final ResourceLocation TELEPORT = id("teleport");
    public static final ResourceLocation FROST_STEP = id("frost_step");
    public static final ResourceLocation BLOOD_STEP = id("blood_step");
    public static final ResourceLocation RAY_OF_SIPHONING = id("ray_of_siphoning");
    public static final ResourceLocation SCROLL = id("scroll");
    public static final ResourceLocation COOLDOWN_REDUCTION = id("cooldown_reduction");

    private IronsIds() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(GuardMagic.IRONS_SPELLBOOKS_MOD, path);
    }
}
