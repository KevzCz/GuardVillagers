package dev.sterner.guardvillagers.common.network;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.architectury.networking.NetworkManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;

public record GuardBuffPriorityPacket(int guardId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GuardBuffPriorityPacket> ID = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GuardVillagers.MODID, "guard_buff_priority"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GuardBuffPriorityPacket> PACKET_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,
            GuardBuffPriorityPacket::guardId,
            GuardBuffPriorityPacket::new
    );

    public void handle(NetworkManager.PacketContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        Entity entity = player.level().getEntity(guardId);
        if (entity instanceof GuardEntity guardEntity) {
            if (!guardEntity.isHired()) return;
            if (guardEntity.getOwnerId() == null || !guardEntity.getOwnerId().equals(player.getUUID())) return;
            guardEntity.cycleBuffPriority();
            guardEntity.playSound(SoundEvents.VILLAGER_YES, 1, 1);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
