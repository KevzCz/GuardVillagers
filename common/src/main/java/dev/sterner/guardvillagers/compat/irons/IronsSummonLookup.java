package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.magic.SummonLookup;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public final class IronsSummonLookup implements SummonLookup {

    @Override
    public boolean isSummon(Entity entity) {
        return entity instanceof IMagicSummon;
    }

    @Nullable
    @Override
    public LivingEntity summonerOf(Entity entity) {
        return entity instanceof IMagicSummon summon && summon.getSummoner() instanceof LivingEntity summoner ? summoner : null;
    }
}
