package dev.sterner.guardvillagers.neoforge;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.neoforge.client.GuardVillagersNeoForgeClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(GuardVillagers.MODID)
public final class GuardVillagersNeoForge {

    public GuardVillagersNeoForge(Dist dist) {
        GuardVillagers.init();
        if (dist.isClient()) {
            GuardVillagersNeoForgeClient.init();
        }
    }
}
