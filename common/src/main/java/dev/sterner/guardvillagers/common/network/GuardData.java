package dev.sterner.guardvillagers.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record GuardData(int guardId, String magicEngineId) {
    public static final StreamCodec<ByteBuf, GuardData> PACKET_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,
            GuardData::guardId,
            ByteBufCodecs.STRING_UTF8,
            GuardData::magicEngineId,
            GuardData::new
    );
}
