package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.delivery.arrow.ArrowHelper;
import net.spell_engine.mixin.item.RangedWeaponAccessor;
import net.spell_engine.utils.WorldScheduler;

import java.util.List;

public final class GuardSpellArrowDelivery {

    private static final int FIRST_SHOT = 0;

    private GuardSpellArrowDelivery() {}

    public static void shoot(SpellContext context) {
        LivingEntity caster = context.caster();
        if (caster.level().isClientSide()) {
            return;
        }
        ItemStack weapon = caster.getMainHandItem();
        if (weapon.getItem() instanceof BowItem) {
            ArrowHelper.shootArrow(caster.level(), caster, context.entry(), context.impactContext());
            return;
        }
        if (weapon.getItem() instanceof CrossbowItem && caster instanceof GuardEntity guard) {
            shootWithCrossbow(guard, context, FIRST_SHOT);
            return;
        }
        throw new IllegalStateException(
                "SHOOT_ARROW requires a bow or crossbow in main hand, got "
                        + weapon.getItem().getDescription().getString());
    }

    private static void shootWithCrossbow(GuardEntity guard, SpellContext context, int sequence) {
        ItemStack crossbow = guard.getMainHandItem();
        if (!(crossbow.getItem() instanceof CrossbowItem)) {
            return;
        }
        ensureCrossbowCharged(guard, crossbow);
        List<ItemStack> projectiles =
                RangedWeaponAccessor.load_SpellEngine(crossbow, new ItemStack(Items.ARROW), guard);
        if (projectiles.isEmpty()) {
            return;
        }

        ServerLevel level = (ServerLevel) guard.level();
        Spell.Delivery.ShootArrow shootArrow = context.spell().deliver.shoot_arrow;
        Spell.LaunchProperties launch = SpellEngineGuards.modifyLaunch(
                guard, context.entry(), shootArrow.launch_properties.copy());
        SpellEngineGuards.of(guard).markArrowSpell(context.entry());
        ((RangedWeaponAccessor) crossbow.getItem()).shootAll_SpellEngine(
                level,
                guard,
                InteractionHand.MAIN_HAND,
                crossbow,
                projectiles,
                shootArrow.launch_properties.velocity,
                sequence == FIRST_SHOT ? 0f : shootArrow.divergence,
                shootArrow.arrow_critical_strike,
                context.target()
        );
        level.playSound(
                null,
                guard.getX(),
                guard.getY(),
                guard.getZ(),
                SoundEvents.CROSSBOW_SHOOT,
                SoundSource.PLAYERS,
                1.0F,
                1.0F
        );
        if (sequence == FIRST_SHOT) {
            scheduleExtraLaunches(guard, context, launch);
        }
    }

    private static void ensureCrossbowCharged(GuardEntity guard, ItemStack crossbow) {
        if (CrossbowItem.isCharged(crossbow)) {
            return;
        }
        ItemStack ammo = guard.getProjectile(crossbow);
        if (ammo.isEmpty()) {
            ammo = new ItemStack(Items.ARROW);
        }
        crossbow.set(
                DataComponents.CHARGED_PROJECTILES,
                ChargedProjectiles.of(List.of(ammo.copyWithCount(1)))
        );
    }

    private static void scheduleExtraLaunches(GuardEntity guard, SpellContext context, Spell.LaunchProperties launch) {
        WorldScheduler scheduler = (WorldScheduler) guard.level();
        for (int shot = 1; shot <= launch.extra_launch_count; shot++) {
            int sequence = shot;
            scheduler.schedule(shot * Math.max(1, launch.extra_launch_delay), () -> {
                if (guard.isAlive()) {
                    shootWithCrossbow(guard, context, sequence);
                }
            });
        }
    }
}
