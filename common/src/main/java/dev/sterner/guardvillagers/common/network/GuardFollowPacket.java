package dev.sterner.guardvillagers.common.network;

import dev.sterner.guardvillagers.GuardVillagers;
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

public record GuardFollowPacket(int guardId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GuardFollowPacket> ID = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GuardVillagers.MODID, "guard_follow"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GuardFollowPacket> PACKET_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,
            GuardFollowPacket::guardId,
            GuardFollowPacket::new
    );

    public void handle(NetworkManager.PacketContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        Entity entity = player.level().getEntity(guardId);
        if (entity instanceof GuardEntity guardEntity) {
            if (!guardEntity.isFollowable() || !guardEntity.canPlayerUseHeroControls(player)) {
                return;
            }
            guardEntity.setFollowing(!guardEntity.isFollowing());
            guardEntity.setOwnerId(player.getUUID());
            guardEntity.playSound(SoundEvents.VILLAGER_YES, 1, 1);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
