package dev.sterner.guardvillagers.compat.irons;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.special.SpecialGuardRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class IronsSpellRoles implements ResourceManagerReloadListener {

    public static final IronsSpellRoles INSTANCE = new IronsSpellRoles();

    private static final String FOLDER = "guardvillagers/irons_spell_roles";
    private static final String LISTENER_ID = "irons_spell_roles";
    private static final String JSON_SUFFIX = ".json";
    private static final String KEY_SPELLS = "spells";
    private static final String TOKEN_SEPARATOR = "_";

    private static final List<Map.Entry<IronsSpellRole, Set<String>>> GUESS_TOKENS = List.of(
            Map.entry(IronsSpellRole.IGNORE, Set.of("recall", "portal", "dimension", "chest", "dig", "sight",
                    "horse", "mount", "telekinesis", "wing", "wings", "invisibility", "throw", "gluttony")),
            Map.entry(IronsSpellRole.COUNTER, Set.of("counterspell", "counter", "dispel", "nullify", "antimagic")),
            Map.entry(IronsSpellRole.LAST_RESORT, Set.of("tomb", "cocoon", "stasis")),
            Map.entry(IronsSpellRole.SACRIFICE, Set.of("sacrifice")),
            Map.entry(IronsSpellRole.ALLY_SUPPORT, Set.of("circle", "cloud", "aura", "cleanse", "sanctuary")),
            Map.entry(IronsSpellRole.HEAL, Set.of("heal", "healing", "regen", "regeneration", "mend", "cure", "restore", "life")),
            Map.entry(IronsSpellRole.SUMMON, Set.of("summon", "raise", "conjure", "familiar", "minion", "minions")),
            Map.entry(IronsSpellRole.DASH_ATTACK, Set.of("dash", "lunge")),
            Map.entry(IronsSpellRole.MOVEMENT, Set.of("step", "teleport", "blink", "warp", "leap")),
            Map.entry(IronsSpellRole.SELF_BUFF, Set.of("shield", "ward", "skin", "armor", "barrier", "aspect", "haste",
                    "charge", "empower", "shroud", "evasion", "fortify", "blessing", "rage", "frenzy")),
            Map.entry(IronsSpellRole.CLOSE_ATTACK, Set.of("strike", "slash", "stomp", "smite", "swirl", "slam", "cleave",
                    "breath", "wave", "nova", "surge", "quake", "earthquake", "shockwave", "cone"))
    );

    private final Map<ResourceLocation, IronsSpellRole> roles = new HashMap<>();

    private IronsSpellRoles() {}

    public ResourceLocation getId() {
        return GuardVillagers.id(LISTENER_ID);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        roles.clear();
        manager.listResources(FOLDER, path -> path.getPath().endsWith(JSON_SUFFIX)).forEach((id, resource) -> {
            try (InputStreamReader reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (SpecialGuardRegistry.isDisabled(root) || !root.has(KEY_SPELLS)) {
                    return;
                }
                for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject(KEY_SPELLS).entrySet()) {
                    ResourceLocation spellId = ResourceLocation.tryParse(entry.getKey());
                    if (spellId == null || !entry.getValue().isJsonPrimitive()) {
                        GuardVillagers.LOGGER.warn("Skipping bad Iron's spell role entry {} in {}", entry.getKey(), id);
                        continue;
                    }
                    IronsSpellRole.bySerializedName(entry.getValue().getAsString())
                            .ifPresentOrElse(role -> roles.put(spellId, role),
                                    () -> GuardVillagers.LOGGER.warn("Unknown Iron's spell role {} for {} in {}",
                                            entry.getValue().getAsString(), spellId, id));
                }
            } catch (Exception error) {
                GuardVillagers.LOGGER.error("Failed to load Iron's spell roles {}", id, error);
            }
        });
        GuardVillagers.LOGGER.info("Loaded {} Iron's spell roles", roles.size());
    }

    public IronsSpellRole roleOf(AbstractSpell spell) {
        IronsSpellRole listed = roles.get(spell.getSpellResource());
        return listed != null ? listed : guess(spell);
    }

    public boolean isListed(AbstractSpell spell) {
        return roles.containsKey(spell.getSpellResource());
    }

    private static IronsSpellRole guess(AbstractSpell spell) {
        String[] tokens = spell.getSpellResource().getPath().split(TOKEN_SEPARATOR);
        for (Map.Entry<IronsSpellRole, Set<String>> rule : GUESS_TOKENS) {
            for (String token : tokens) {
                if (rule.getValue().contains(token)) {
                    return rule.getKey();
                }
            }
        }
        return spell.getCastType() == CastType.NONE ? IronsSpellRole.IGNORE : IronsSpellRole.ATTACK;
    }
}
