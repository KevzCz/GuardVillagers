package dev.sterner.guardvillagers.common.network;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.netty.buffer.ByteBuf;
import dev.architectury.networking.NetworkManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public record GuardPatrolPacket(int guardId, boolean pressed) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GuardPatrolPacket> ID = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GuardVillagers.MODID, "guard_patrol"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuardPatrolPacket> PACKET_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, GuardPatrolPacket::guardId,
            ByteBufCodecs.BOOL, GuardPatrolPacket::pressed,
            GuardPatrolPacket::new
    );

    public void handle(NetworkManager.PacketContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return;
        }

        Entity entity = player.level().getEntity(guardId);
        if (entity instanceof GuardEntity guardEntity) {
            if (!guardEntity.canPlayerUseHeroControls(player)) {
                return;
            }
            BlockPos pos = guardEntity.blockPosition();
            if (guardEntity.blockPosition() != null) {
                guardEntity.setPatrolPos(pos);
            }
            guardEntity.setPatrolling(pressed);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}