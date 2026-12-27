package dev.sterner.guardvillagers.common.contract;

import dev.architectury.registry.registries.DeferredRegister;
import dev.sterner.guardvillagers.GuardVillagers;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;

public final class GuardContractComponents {

    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(GuardVillagers.MODID, Registries.DATA_COMPONENT_TYPE);

    public static final DataComponentType<ContractTerms> CONTRACT_TERMS =
            DataComponentType.<ContractTerms>builder().persistent(ContractTerms.CODEC).networkSynchronized(ContractTerms.PACKET_CODEC).build();

    public static final DataComponentType<ContractProgress> CONTRACT_PROGRESS =
            DataComponentType.<ContractProgress>builder().persistent(ContractProgress.CODEC).networkSynchronized(ContractProgress.PACKET_CODEC).build();

    private GuardContractComponents() {}

    public static void register() {
        COMPONENTS.register("contract", () -> CONTRACT_TERMS);
        COMPONENTS.register("contract_progress", () -> CONTRACT_PROGRESS);
        COMPONENTS.register();
    }
}
