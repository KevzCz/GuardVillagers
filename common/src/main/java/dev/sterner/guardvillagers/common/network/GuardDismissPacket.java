package dev.sterner.guardvillagers.common.network;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.architectury.networking.NetworkManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;

public record GuardDismissPacket(int guardId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GuardDismissPacket> ID = new CustomPacketPayload.Type<>(GuardVillagers.id("guard_dismiss"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GuardDismissPacket> PACKET_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,
            GuardDismissPacket::guardId,
            GuardDismissPacket::new
    );

    public void handle(NetworkManager.PacketContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        Entity entity = player.level().getEntity(guardId);
        if (entity instanceof GuardEntity guardEntity && guardEntity.dismissBy(player)) {
            player.closeContainer();
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
