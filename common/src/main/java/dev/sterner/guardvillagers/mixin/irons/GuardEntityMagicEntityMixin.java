package dev.sterner.guardvillagers.mixin.irons;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.irons.IronsGuardBrain;
import dev.sterner.guardvillagers.compat.irons.IronsGuards;
import io.redspace.ironsspellbooks.api.entity.IMagicEntity;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(GuardEntity.class)
public abstract class GuardEntityMagicEntityMixin implements IMagicEntity {

    @Unique
    private MagicData guardvillagers$fallbackMagicData;
    @Unique
    private boolean guardvillagers$usedSingleAttack;

    @Unique
    private GuardEntity guardvillagers$self() {
        return (GuardEntity) (Object) this;
    }

    @Unique
    private MagicData guardvillagers$fallback() {
        if (guardvillagers$fallbackMagicData == null) {
            guardvillagers$fallbackMagicData = new MagicData(true);
            guardvillagers$fallbackMagicData.setSyncedData(new SyncedSpellData(guardvillagers$self()));
        }
        return guardvillagers$fallbackMagicData;
    }

    @Override
    public MagicData getMagicData() {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        return brain != null ? brain.magicData() : guardvillagers$fallback();
    }

    @Override
    public void setSyncedSpellData(SyncedSpellData syncedSpellData) {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        if (brain != null) {
            brain.acceptSyncedData(syncedSpellData);
        } else if (guardvillagers$self().level().isClientSide()) {
            guardvillagers$fallback().setSyncedData(syncedSpellData);
        }
    }

    @Override
    public boolean isCasting() {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        return brain != null && brain.isIronsCasting();
    }

    @Override
    public void initiateCastSpell(AbstractSpell spell, int spellLevel) {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        if (brain != null) {
            brain.castNow(spell, spellLevel, guardvillagers$self().getTarget());
        }
    }

    @Override
    public void cancelCast() {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        if (brain != null) {
            brain.cancelCast();
        }
    }

    @Override
    public void castComplete() {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        if (brain != null) {
            brain.completeCast();
        }
    }

    @Override
    public void notifyDangerousProjectile(Projectile projectile) {
    }

    @Override
    public boolean setTeleportLocationBehindTarget(int distance) {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        return brain != null && brain.teleportBehindTarget(distance);
    }

    @Override
    public void setBurningDashDirectionData() {
        IronsGuardBrain brain = IronsGuards.find(guardvillagers$self());
        if (brain != null) {
            brain.setBurningDashData();
        }
    }

    @Override
    public boolean isDrinkingPotion() {
        return false;
    }

    @Override
    public boolean getHasUsedSingleAttack() {
        return guardvillagers$usedSingleAttack;
    }

    @Override
    public void setHasUsedSingleAttack(boolean used) {
        guardvillagers$usedSingleAttack = used;
    }

    @Override
    public void startDrinkingPotion() {
    }
}
