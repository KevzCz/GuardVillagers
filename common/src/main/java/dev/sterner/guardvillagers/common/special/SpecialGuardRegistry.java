package dev.sterner.guardvillagers.common.special;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import dev.architectury.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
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

public final class SpecialGuardRegistry implements ResourceManagerReloadListener {

    public static final SpecialGuardRegistry INSTANCE = new SpecialGuardRegistry();
    private static final String FOLDER = "guardvillagers/special_guards";
    private static final String KEY_DISABLED = "disabled";
    private static final int STRUCTURE_PROBE_STEP = 16;
    private static final long SEED_MIX = 0x9E3779B97F4A7C15L;

    private final Map<ResourceLocation, SpecialGuardDefinition> definitions = new LinkedHashMap<>();

    private SpecialGuardRegistry() {}
    public ResourceLocation getId() {
        return GuardVillagers.id("special_guards");
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        definitions.clear();
        manager.listResources(FOLDER, path -> path.getPath().endsWith(".json")).forEach((id, resource) -> {
            try {
                ResourceLocation definitionId = fileIdToDefinitionId(id);
                if (definitionId == null) {
                    return;
                }
                JsonObject root = JsonParser.parseReader(new InputStreamReader(resource.open(), StandardCharsets.UTF_8))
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
        return Platform.isModLoaded(modId);
    }

    @Nullable
    private static ResourceLocation fileIdToDefinitionId(ResourceLocation fileId) {
        String prefix = FOLDER + "/";
        String path = fileId.getPath();
        if (!path.startsWith(prefix) || !path.endsWith(".json")) {
            return null;
        }
        String name = path.substring(prefix.length(), path.length() - ".json".length());
        return ResourceLocation.fromNamespaceAndPath(fileId.getNamespace(), name);
    }

    public Collection<SpecialGuardDefinition> all() {
        return definitions.values();
    }

    public Optional<SpecialGuardDefinition> get(ResourceLocation id) {
        return Optional.ofNullable(definitions.get(id));
    }

    @Nullable
    public SpecialGuardDefinition pick(ServerLevel world, BlockPos pos, RandomSource random) {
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

    private static boolean villageWins(ServerLevel world, BlockPos pos, SpecialGuardDefinition definition, float chance) {
        long seed = world.getSeed() ^ villageKey(world, pos) ^ (long) definition.id().hashCode() * SEED_MIX;
        return RandomSource.create(seed).nextFloat() < chance;
    }

    private static long villageKey(ServerLevel world, BlockPos pos) {
        Optional<BlockPos> bell = world.getPoiManager().findClosest(type -> type.is(PoiTypes.MEETING), pos,
                SpecialGuardVillageTracker.VILLAGE_GUARD_RADIUS, PoiManager.Occupancy.ANY);
        if (bell.isPresent()) {
            return bell.get().asLong();
        }
        int cell = SpecialGuardVillageTracker.VILLAGE_GUARD_RADIUS * 2;
        return BlockPos.asLong(Math.floorDiv(pos.getX(), cell), 0, Math.floorDiv(pos.getZ(), cell));
    }

    private static boolean matches(ServerLevel world, BlockPos pos, SpecialGuardDefinition definition) {
        if (!definition.dimensionFilters().isEmpty()) {
            ResourceLocation dimensionId = world.dimension().location();
            boolean matched = false;
            for (ResourceLocation filter : definition.dimensionFilters()) {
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
            Holder<Biome> biome = world.getBiome(pos);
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

    private static boolean matchesStructureFilter(ServerLevel world, BlockPos pos, SpawnFilter filter, int searchRadius) {
        StructureManager accessor = world.structureManager();
        if (filter.tag()) {
            TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, filter.id());
            return anyPositionMatches(pos, searchRadius, probe ->
                    accessor.getStructureWithPieceAt(probe, tag) != StructureStart.INVALID_START);
        }

        Structure structure = world.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .get(filter.id());
        if (structure == null) {
            return false;
        }
        return anyPositionMatches(pos, searchRadius, probe ->
                accessor.getStructureAt(probe, structure) != StructureStart.INVALID_START);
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
                if (test.test(pos.offset(offsetX, 0, offsetZ))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesBiomeFilter(Holder<Biome> biome, SpawnFilter filter) {
        if (filter.tag()) {
            return biome.is(TagKey.create(Registries.BIOME, filter.id()));
        }
        return biome.is(ResourceKey.create(Registries.BIOME, filter.id()));
    }
}
