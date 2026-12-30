package dev.sterner.guardvillagers.common.network;

import dev.architectury.networking.NetworkManager;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.contract.ContractCatalog;
import dev.sterner.guardvillagers.common.contract.ContractLootRegistry;
import dev.sterner.guardvillagers.common.contract.ContractTerms;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

public record ContractListPacket(List<ContractTerms> contracts) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ContractListPacket> ID = new CustomPacketPayload.Type<>(GuardVillagers.id("contract_list"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ContractListPacket> PACKET_CODEC = StreamCodec.composite(
            ContractTerms.PACKET_CODEC.apply(ByteBufCodecs.list()),
            ContractListPacket::contracts,
            ContractListPacket::new
    );

    public static ContractListPacket current() {
        return new ContractListPacket(ContractLootRegistry.INSTANCE.allContracts());
    }

    public void handle(NetworkManager.PacketContext context) {
        ContractCatalog.set(contracts);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
