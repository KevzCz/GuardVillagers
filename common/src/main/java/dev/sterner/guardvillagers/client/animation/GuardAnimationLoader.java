package dev.sterner.guardvillagers.client.animation;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;

import dev.sterner.guardvillagers.common.animation.GuardAnimationParsing;



import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import org.slf4j.Logger;

import org.slf4j.LoggerFactory;

import java.util.HashMap;

import java.util.Map;

public class GuardAnimationLoader implements ResourceManagerReloadListener {

    public static final GuardAnimationLoader INSTANCE = new GuardAnimationLoader();

    private static final Logger LOGGER = LoggerFactory.getLogger("guardvillagers/AnimLoader");

    private static final String LISTENER_ID = "guard_animations";

    private static final String FOLDER = "player_animations";

    private static final Map<String, KeyframeAnimation> ANIMATIONS = new HashMap<>();

    private GuardAnimationLoader() {}

    @Nullable

    public static KeyframeAnimation get(String animationId) {

        return ANIMATIONS.get(animationId);

    }

    public ResourceLocation getId() {

        return GuardVillagers.id(LISTENER_ID);

    }

    @Override

    public void onResourceManagerReload(ResourceManager manager) {

        ANIMATIONS.clear();

        manager.listResources(FOLDER, id -> id.getPath().endsWith(".json"))

            .forEach((id, resource) -> {

                String path = id.getPath();

                String name = path.substring(FOLDER.length() + 1, path.length() - ".json".length());

                String animId = id.getNamespace() + ":" + name;

                try (var is = resource.open()) {

                    KeyframeAnimation anim = GuardAnimationParsing.firstOrNull(GuardAnimationParsing.deserialize(is));

                    if (anim != null) {

                        ANIMATIONS.put(animId, anim);

                        LOGGER.debug("Loaded guard animation: {}", animId);

                    } else {

                        LOGGER.warn("Animation file produced no data: {}", animId);

                    }

                } catch (Exception e) {

                    LOGGER.warn("Failed to load guard animation '{}': {}", animId, e.getMessage());

                }

            });

        LOGGER.info("GuardVillagers: loaded {} player animations", ANIMATIONS.size());

    }

}
