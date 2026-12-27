package dev.sterner.guardvillagers.common.animation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.architectury.platform.Mod;
import dev.architectury.platform.Platform;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.sterner.guardvillagers.GuardVillagers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class GuardAnimationDurations implements ResourceManagerReloadListener {

    public static final GuardAnimationDurations INSTANCE = new GuardAnimationDurations();

    private static final String LISTENER_ID = "animation_durations";
    private static final int DEFAULT_TICKS = 20;
    private static final String FOLDER = "player_animations";
    private static final String EXTENSION = ".json";
    private static final String SEPARATOR = "/";
    private static final String UNREADABLE = "Could not read the length of animation {}";
    private static final Map<String, KeyframeAnimation> ANIMATIONS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> RETURN_TICKS = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> LOOPED = new ConcurrentHashMap<>();

    private GuardAnimationDurations() {}

    public static boolean hasAnimation(@Nullable String animationId) {
        return animationId != null && !animationId.isEmpty() && ANIMATIONS.containsKey(animationId);
    }

    public static int durationTicks(@Nullable String animationId, float speed) {
        return playLengthTicks(animationId, beginTick(animationId), endTick(animationId), speed);
    }

    public static boolean isLooped(@Nullable String animationId) {
        if (animationId == null || animationId.isEmpty()) {
            return false;
        }
        return Boolean.TRUE.equals(LOOPED.get(animationId));
    }

    public static int returnSyncTick(@Nullable String animationId) {
        if (animationId == null || animationId.isEmpty()) {
            return DEFAULT_TICKS;
        }
        Integer parsed = RETURN_TICKS.get(animationId);
        if (parsed != null && parsed >= 0) {
            return parsed;
        }
        return castSyncTick(animationId);
    }

    public static int castSyncTick(@Nullable String animationId) {
        KeyframeAnimation animation = get(animationId);
        if (animation == null) {
            return DEFAULT_TICKS;
        }
        int begin = animation.beginTick;
        int end = animation.endTick > begin ? animation.endTick : animation.stopTick;
        if (end > begin) {
            return end;
        }
        return Math.max(DEFAULT_TICKS, animation.stopTick - begin);
    }

    public static int beginTick(@Nullable String animationId) {
        KeyframeAnimation animation = get(animationId);
        return animation != null ? animation.beginTick : 0;
    }

    public static int endTick(@Nullable String animationId) {
        KeyframeAnimation animation = get(animationId);
        if (animation == null) {
            return DEFAULT_TICKS;
        }
        int begin = animation.beginTick;
        int stop = animation.stopTick > 0 ? animation.stopTick : animation.endTick;
        return stop > begin ? stop : begin + DEFAULT_TICKS;
    }

    private static int playLengthTicks(@Nullable String animationId, int begin, int stop, float speed) {
        if (animationId == null || animationId.isEmpty()) {
            return DEFAULT_TICKS;
        }
        if (stop <= begin) {
            return DEFAULT_TICKS;
        }
        return Math.max(1, Math.round((stop - begin) / Math.max(speed, 0.1f)));
    }

    @Nullable
    private static KeyframeAnimation get(@Nullable String animationId) {
        if (animationId == null || animationId.isEmpty()) {
            return null;
        }
        return ANIMATIONS.get(animationId);
    }

    public ResourceLocation getId() {
        return GuardVillagers.id(LISTENER_ID);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        ANIMATIONS.clear();
        RETURN_TICKS.clear();
        LOOPED.clear();
        manager.listResources(FOLDER, id -> id.getPath().endsWith(EXTENSION))
                .forEach((id, resource) -> {
                    String path = id.getPath();
                    String name = path.substring(FOLDER.length() + 1, path.length() - EXTENSION.length());
                    try (InputStream is = resource.open()) {
                        load(id.getNamespace() + ResourceLocation.NAMESPACE_SEPARATOR + name, is.readAllBytes());
                    } catch (IOException | RuntimeException error) {
                        GuardVillagers.LOGGER.debug(UNREADABLE, id, error);
                    }
                });
    }

    public static void loadFromMods() {
        for (Mod mod : Platform.getMods()) {
            mod.findResource(PackType.CLIENT_RESOURCES.getDirectory()).ifPresent(GuardAnimationDurations::loadAssets);
        }
    }

    private static void loadAssets(Path assets) {
        try (Stream<Path> namespaces = Files.list(assets)) {
            for (Path namespace : namespaces.toList()) {
                Path folder = namespace.resolve(FOLDER);
                if (Files.isDirectory(folder)) {
                    loadFolder(namespace.getFileName().toString().replace(SEPARATOR, ""), folder);
                }
            }
        } catch (IOException error) {
            GuardVillagers.LOGGER.warn(UNREADABLE, assets, error);
        }
    }

    private static void loadFolder(String namespace, Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(EXTENSION)).toList()) {
                String path = folder.relativize(file).toString().replace(File.separator, SEPARATOR);
                String animationId = namespace + ResourceLocation.NAMESPACE_SEPARATOR
                        + path.substring(0, path.length() - EXTENSION.length());
                if (!ANIMATIONS.containsKey(animationId)) {
                    loadFile(animationId, file);
                }
            }
        }
    }

    private static void loadFile(String animationId, Path file) {
        try {
            load(animationId, Files.readAllBytes(file));
        } catch (IOException | RuntimeException error) {
            GuardVillagers.LOGGER.debug(UNREADABLE, file, error);
        }
    }

    private static void load(String animationId, byte[] bytes) throws IOException {
        KeyframeAnimation animation = GuardAnimationParsing.firstOrNull(GuardAnimationParsing.deserialize(bytes));
        if (animation != null) {
            ANIMATIONS.put(animationId, animation);
        }
        parseMetadata(animationId, bytes);
    }

    private static void parseMetadata(String animId, byte[] bytes) {
        try {
            JsonObject root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject animation = metadataBlock(root);
            if (animation == null) {
                return;
            }
            if (animation.has("returnTick")) {
                RETURN_TICKS.put(animId, animation.get("returnTick").getAsInt());
            }
            if (animation.has("isLoop")) {
                LOOPED.put(animId, parseLoopFlag(animation.get("isLoop")));
            }
        } catch (Exception ignored) {
        }
    }

    @Nullable
    private static JsonObject metadataBlock(JsonObject root) {
        if (root.has("animation")) {
            return root.getAsJsonObject("animation");
        }
        if (root.has("emote")) {
            return root.getAsJsonObject("emote");
        }
        return null;
    }

    private static boolean parseLoopFlag(JsonElement value) {
        if (value.isJsonPrimitive()) {
            if (value.getAsJsonPrimitive().isBoolean()) {
                return value.getAsBoolean();
            }
            String text = value.getAsString();
            return "true".equalsIgnoreCase(text) || "1".equals(text);
        }
        return false;
    }
}
