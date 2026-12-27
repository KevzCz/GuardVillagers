package dev.sterner.guardvillagers.client;

import dev.architectury.event.events.client.ClientLifecycleEvent;
import dev.architectury.registry.client.rendering.ColorHandlerRegistry;
import dev.architectury.registry.item.ItemPropertiesRegistry;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.contract.ContractState;
import dev.sterner.guardvillagers.common.contract.ContractTerms;
import dev.sterner.guardvillagers.common.contract.GuardContractComponents;
import net.minecraft.util.FastColor;

public final class ContractItemClient {

    private static final String STATE_PREDICATE = "contract_state";
    private static final int RIBBON_TINT_INDEX = 1;
    private static final int NO_TINT = -1;

    private ContractItemClient() {}

    public static void register() {
        ClientLifecycleEvent.CLIENT_SETUP.register(client -> ItemPropertiesRegistry.register(
                GuardVillagers.CONTRACT.get(),
                GuardVillagers.id(STATE_PREDICATE),
                (stack, world, entity, seed) -> ContractState.of(stack, world != null ? world : entity != null ? entity.level() : null).predicateValue()));
        ColorHandlerRegistry.registerItemColors((stack, tintIndex) -> {
            if (tintIndex != RIBBON_TINT_INDEX) {
                return NO_TINT;
            }
            ContractTerms terms = stack.get(GuardContractComponents.CONTRACT_TERMS);
            return FastColor.ARGB32.opaque(terms != null ? terms.ribbon() : ContractTerms.DEFAULT_RIBBON);
        }, GuardVillagers.CONTRACT);
    }
}
