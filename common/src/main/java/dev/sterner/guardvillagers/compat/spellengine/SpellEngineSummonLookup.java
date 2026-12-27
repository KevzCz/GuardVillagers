package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.magic.SummonLookup;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.spell_engine.api.spell.summon.SpellSummoned;
import org.jetbrains.annotations.Nullable;

public final class SpellEngineSummonLookup implements SummonLookup {

    @Override
    public boolean isSummon(Entity entity) {
        return entity instanceof SpellSummoned;
    }

    @Nullable
    @Override
    public LivingEntity summonerOf(Entity entity) {
        return isSummon(entity) && entity instanceof OwnableEntity owned ? owned.getOwner() : null;
    }
}
