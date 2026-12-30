package dev.sterner.guardvillagers.common.contract;

import dev.sterner.guardvillagers.mixin.accessor.CreativeModeTabsAccessor;

import java.util.List;

public final class ContractCatalog {

    private static volatile List<ContractTerms> contracts = List.of();

    private ContractCatalog() {}

    public static List<ContractTerms> get() {
        return contracts;
    }

    public static void set(List<ContractTerms> list) {
        contracts = List.copyOf(list);
        CreativeModeTabsAccessor.guardvillagers$setCachedParameters(null);
    }
}
