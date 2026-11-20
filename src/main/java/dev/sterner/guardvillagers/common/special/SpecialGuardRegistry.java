package dev.sterner.guardvillagers.common.special;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;
import org.jetbrains.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public final class SpecialGuardRegistry implements SimpleSynchronousResourceReloadListener {

    public static final SpecialGuardRegistry INSTANCE = new SpecialGuardRegistry();
    private static final String FOLDER = "guardvillagers/special_guards";
    private static final String KEY_DISABLED = "disabled";
    private static final int STRUCTURE_PROBE_STEP = 16;
    private static final long SEED_MIX = 0x9E3779B97F4A7C15L;

    private final Map<Identifier, SpecialGuardDefinition> definitions = new LinkedHashMap<>();

    private SpecialGuardRegistry() {}

    @Override
    public Identifier getFabricId() {
        return GuardVillagers.id("special_guards");
    }

    @Override
    public void reload(ResourceManager manager) {
        definitions.clear();
        manager.findResources(FOLDER, path -> path.getPath().endsWith(".json")).forEach((id, resource) -> {
            try {
                Identifier definitionId = fileIdToDefinitionId(id);
                if (definitionId == null) {
                    return;
                }
                JsonObject root = JsonParser.parseReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))
                        .getAsJsonObject();
                if (isDisabled(root)) {
                    return;
                }
                if (!isRequiredModLoaded(root)) {
                    GuardVillagers.LOGGER.debug(
                            "Skipping special guard {} (required mod '{}' not loaded)",
                            definitionId,
                            root.get("required_mod").getAsString()
                    );
                    return;
                }
                definitions.put(definitionId, SpecialGuardDefinition.parse(definitionId, root));
            } catch (Exception error) {
                GuardVillagers.LOGGER.error("Failed to load special guard {}", id, error);
            }
        });
        GuardVillagers.LOGGER.info("Loaded {} special guard definitions", definitions.size());
    }

    public static boolean isDisabled(JsonObject root) {
        return root.has(KEY_DISABLED) && root.get(KEY_DISABLED).isJsonPrimitive() && root.get(KEY_DISABLED).getAsBoolean();
    }

    private static boolean isRequiredModLoaded(JsonObject root) {
        if (!root.has("required_mod") || !root.get("required_mod").isJsonPrimitive()) {
            return true;
        }
        String modId = root.get("required_mod").getAsString().trim();
        if (modId.isEmpty()) {
            return true;
        }
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Nullable
    private static Identifier fileIdToDefinitionId(Identifier fileId) {
        String prefix = FOLDER + "/";
        String path = fileId.getPath();
        if (!path.startsWith(prefix) || !path.endsWith(".json")) {
            return null;
        }
        String name = path.substring(prefix.length(), path.length() - ".json".length());
        return Identifier.of(fileId.getNamespace(), name);
    }

    public Collection<SpecialGuardDefinition> all() {
        return definitions.values();
    }

    public Optional<SpecialGuardDefinition> get(Identifier id) {
        return Optional.ofNullable(definitions.get(id));
    }

    @Nullable
    public SpecialGuardDefinition pick(ServerWorld world, BlockPos pos, Random random) {
        List<SpecialGuardDefinition> matching = new ArrayList<>();
        for (SpecialGuardDefinition definition : definitions.values()) {
            if (!definition.natural()) {
                continue;
            }
            if (definition.spawnChance() == null && definition.spawnWeight() <= 0) {
                continue;
            }
            if (definition.spawnChance() != null && definition.spawnChance() <= 0f) {
                continue;
            }
            if (!matches(world, pos, definition)) {
                continue;
            }
            if (definition.maxPerVillage() != null) {
                int typeCount = SpecialGuardVillageTracker.countSpecialGuardsNear(world, pos, definition.id());
                if (typeCount >= definition.maxPerVillage()) {
                    continue;
                }
            }
            matching.add(definition);
        }
        if (matching.isEmpty()) {
            return null;
        }

        List<SpecialGuardDefinition> chanceHits = new ArrayList<>();
        List<SpecialGuardDefinition> weighted = new ArrayList<>();
        for (SpecialGuardDefinition definition : matching) {
            Float chance = definition.spawnChance();
            if (chance == null) {
                weighted.add(definition);
            } else if (villageWins(world, pos, definition, chance)) {
                chanceHits.add(definition);
            }
        }
        if (!chanceHits.isEmpty()) {
            return chanceHits.get(random.nextInt(chanceHits.size()));
        }
        if (weighted.isEmpty()) {
            return null;
        }

        int plainWeight = Math.max(0, GuardVillagersConfig.plainGuardWeight);
        int totalWeight = plainWeight;
        for (SpecialGuardDefinition definition : weighted) {
            totalWeight += definition.spawnWeight();
        }
        if (totalWeight <= 0) {
            return null;
        }

        int roll = random.nextInt(totalWeight);
        if (roll < plainWeight) {
            return null;
        }

        roll -= plainWeight;
        for (SpecialGuardDefinition definition : weighted) {
            roll -= definition.spawnWeight();
            if (roll < 0) {
                return definition;
            }
        }
        return weighted.getLast();
    }

    private static boolean villageWins(ServerWorld world, BlockPos pos, SpecialGuardDefinition definition, float chance) {
        long seed = world.getSeed() ^ villageKey(world, pos) ^ (long) definition.id().hashCode() * SEED_MIX;
        return Random.create(seed).nextFloat() < chance;
    }

    private static long villageKey(ServerWorld world, BlockPos pos) {
        Optional<BlockPos> bell = world.getPointOfInterestStorage().getNearestPosition(type -> type.matchesKey(PointOfInterestTypes.MEETING), pos,
                SpecialGuardVillageTracker.VILLAGE_GUARD_RADIUS, PointOfInterestStorage.OccupationStatus.ANY);
        if (bell.isPresent()) {
            return bell.get().asLong();
        }
        int cell = SpecialGuardVillageTracker.VILLAGE_GUARD_RADIUS * 2;
        return BlockPos.asLong(Math.floorDiv(pos.getX(), cell), 0, Math.floorDiv(pos.getZ(), cell));
    }

    private static boolean matches(ServerWorld world, BlockPos pos, SpecialGuardDefinition definition) {
        if (!definition.dimensionFilters().isEmpty()) {
            Identifier dimensionId = world.getRegistryKey().getValue();
            boolean matched = false;
            for (Identifier filter : definition.dimensionFilters()) {
                if (filter.equals(dimensionId)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return false;
            }
        }

        if (!definition.biomeFilters().isEmpty()) {
            RegistryEntry<Biome> biome = world.getBiome(pos);
            boolean matched = false;
            for (SpawnFilter filter : definition.biomeFilters()) {
                if (matchesBiomeFilter(biome, filter)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return false;
            }
        }

        if (!definition.structureFilters().isEmpty()) {
            boolean matched = false;
            for (SpawnFilter filter : definition.structureFilters()) {
                if (matchesStructureFilter(world, pos, filter, definition.structureSearchRadius())) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return false;
            }
        }

        return true;
    }

    private static boolean matchesStructureFilter(ServerWorld world, BlockPos pos, SpawnFilter filter, int searchRadius) {
        StructureAccessor accessor = world.getStructureAccessor();
        if (filter.tag()) {
            TagKey<Structure> tag = TagKey.of(RegistryKeys.STRUCTURE, filter.id());
            return anyPositionMatches(pos, searchRadius, probe ->
                    accessor.getStructureContaining(probe, tag) != StructureStart.DEFAULT);
        }

        Structure structure = world.getRegistryManager()
                .get(RegistryKeys.STRUCTURE)
                .get(filter.id());
        if (structure == null) {
            return false;
        }
        return anyPositionMatches(pos, searchRadius, probe ->
                accessor.getStructureAt(probe, structure) != StructureStart.DEFAULT);
    }

    private static boolean anyPositionMatches(BlockPos pos, int searchRadius, Predicate<BlockPos> test) {
        if (test.test(pos)) {
            return true;
        }
        if (searchRadius <= 0) {
            return false;
        }
        for (int offsetX = -searchRadius; offsetX <= searchRadius; offsetX += STRUCTURE_PROBE_STEP) {
            for (int offsetZ = -searchRadius; offsetZ <= searchRadius; offsetZ += STRUCTURE_PROBE_STEP) {
                if (offsetX == 0 && offsetZ == 0) {
                    continue;
                }
                if (test.test(pos.add(offsetX, 0, offsetZ))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesBiomeFilter(RegistryEntry<Biome> biome, SpawnFilter filter) {
        if (filter.tag()) {
            return biome.isIn(TagKey.of(RegistryKeys.BIOME, filter.id()));
        }
        return biome.matchesKey(RegistryKey.of(RegistryKeys.BIOME, filter.id()));
    }
}
