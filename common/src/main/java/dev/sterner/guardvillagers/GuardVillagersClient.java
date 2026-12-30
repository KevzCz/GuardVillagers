package dev.sterner.guardvillagers;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.registry.client.level.entity.EntityModelLayerRegistry;
import dev.architectury.registry.client.level.entity.EntityRendererRegistry;
import dev.architectury.registry.menu.MenuRegistry;
import dev.sterner.guardvillagers.client.ContractItemClient;
import dev.sterner.guardvillagers.client.GuardLayerFactory;
import dev.sterner.guardvillagers.client.GuardLevelRenderHook;
import dev.sterner.guardvillagers.client.animation.GuardAnimationLoader;
import dev.sterner.guardvillagers.client.model.GuardArmorModel;
import dev.sterner.guardvillagers.client.model.GuardBannerMountModel;
import dev.sterner.guardvillagers.client.model.GuardBannerMountModel.HeadShape;
import dev.sterner.guardvillagers.client.model.GuardSteveModel;
import dev.sterner.guardvillagers.client.model.GuardVillagerModel;
import dev.sterner.guardvillagers.client.renderer.GuardRenderer;
import dev.sterner.guardvillagers.client.screen.GuardVillagerScreen;
import dev.sterner.guardvillagers.common.animation.GuardAnimationDurations;
import dev.sterner.guardvillagers.common.contract.ContractCatalog;
import dev.sterner.guardvillagers.common.network.ContractListPacket;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.server.packs.PackType;

import java.util.ArrayList;
import java.util.List;

public final class GuardVillagersClient {

    private static final String MAIN_LAYER = "main";

    public static final ModelLayerLocation GUARD = new ModelLayerLocation(GuardVillagers.id("guard"), MAIN_LAYER);
    public static final ModelLayerLocation GUARD_STEVE = new ModelLayerLocation(GuardVillagers.id("guard_steve"), MAIN_LAYER);
    public static final ModelLayerLocation GUARD_ARMOR_OUTER = new ModelLayerLocation(GuardVillagers.id("guard_armor_outer"), MAIN_LAYER);
    public static final ModelLayerLocation GUARD_ARMOR_INNER = new ModelLayerLocation(GuardVillagers.id("guard_armor_inner"), MAIN_LAYER);
    public static final ModelLayerLocation GUARD_OVERLAY = new ModelLayerLocation(GuardVillagers.id("guard_overlay"), MAIN_LAYER);
    public static final ModelLayerLocation GUARD_STEVE_OVERLAY = new ModelLayerLocation(GuardVillagers.id("guard_steve_overlay"), MAIN_LAYER);
    public static final ModelLayerLocation GUARD_BANNER_MOUNT = new ModelLayerLocation(GuardVillagers.id("guard_banner_mount"), MAIN_LAYER);
    public static final ModelLayerLocation GUARD_STEVE_BANNER_MOUNT = new ModelLayerLocation(GuardVillagers.id("guard_steve_banner_mount"), MAIN_LAYER);

    private static final List<GuardLevelRenderHook> LEVEL_RENDER_HOOKS = new ArrayList<>();
    private static final List<GuardLayerFactory> LAYER_FACTORIES = new ArrayList<>();

    private GuardVillagersClient() {}

    public static void init() {
        ContractItemClient.register();
        ReloadListenerRegistry.register(PackType.CLIENT_RESOURCES, GuardAnimationLoader.INSTANCE, GuardAnimationLoader.INSTANCE.getId());
        ReloadListenerRegistry.register(PackType.CLIENT_RESOURCES, GuardAnimationDurations.INSTANCE, GuardAnimationDurations.INSTANCE.getId());
        MenuRegistry.registerScreenFactory(GuardVillagers.GUARD_SCREEN_HANDLER, GuardVillagerScreen::new);
        EntityModelLayerRegistry.register(GUARD, GuardVillagerModel::createBodyLayer);
        EntityModelLayerRegistry.register(GUARD_STEVE, GuardSteveModel::createMesh);
        EntityModelLayerRegistry.register(GUARD_ARMOR_OUTER, GuardArmorModel::createOuterArmorLayer);
        EntityModelLayerRegistry.register(GUARD_ARMOR_INNER, GuardArmorModel::createInnerArmorLayer);
        EntityModelLayerRegistry.register(GUARD_OVERLAY, () -> GuardArmorModel.createOverlayLayer(HeadShape.GUARD));
        EntityModelLayerRegistry.register(GUARD_STEVE_OVERLAY, () -> GuardArmorModel.createOverlayLayer(HeadShape.PLAYER));
        EntityModelLayerRegistry.register(GUARD_BANNER_MOUNT, () -> GuardBannerMountModel.createLayer(HeadShape.GUARD));
        EntityModelLayerRegistry.register(GUARD_STEVE_BANNER_MOUNT, () -> GuardBannerMountModel.createLayer(HeadShape.PLAYER));
        EntityRendererRegistry.register(GuardVillagers.GUARD_VILLAGER, GuardRenderer::new);
        GuardMagic.engine().initClient();
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, ContractListPacket.ID, ContractListPacket.PACKET_CODEC,
                (payload, context) -> context.queue(() -> payload.handle(context)));
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> ContractCatalog.set(List.of()));
    }

    public static void addLevelRenderHook(GuardLevelRenderHook hook) {
        LEVEL_RENDER_HOOKS.add(hook);
    }

    public static void addLayerFactory(GuardLayerFactory factory) {
        LAYER_FACTORIES.add(factory);
    }

    public static List<GuardLayerFactory> layerFactories() {
        return List.copyOf(LAYER_FACTORIES);
    }

    public static void renderLevel(PoseStack poseStack, Camera camera, float partialTick) {
        if (LEVEL_RENDER_HOOKS.isEmpty()) {
            return;
        }
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (GuardLevelRenderHook hook : LEVEL_RENDER_HOOKS) {
            hook.render(poseStack, buffers, camera, LightTexture.FULL_BRIGHT, partialTick);
        }
    }
}
