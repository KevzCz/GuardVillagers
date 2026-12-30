package dev.sterner.guardvillagers.neoforge;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.neoforge.client.GuardVillagersNeoForgeClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@Mod(GuardVillagers.MODID)
public final class GuardVillagersNeoForge {

    public GuardVillagersNeoForge(Dist dist) {
        GuardVillagers.init();
        NeoForge.EVENT_BUS.addListener(GuardVillagersNeoForge::onEntityJoinLevel);
        if (dist.isClient()) {
            GuardVillagersNeoForgeClient.init();
        }
    }

    private static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        GuardVillagers.rollVillageGuard(event.getEntity(), event.getLevel());
    }
}
