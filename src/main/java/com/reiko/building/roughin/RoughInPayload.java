package com.reiko.building.roughin;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.CavityFrameBlock;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Tells a client what runs through a frame. */
public record RoughInPayload(BlockPos pos, CompoundTag data) implements CustomPacketPayload {
    private static final Type<RoughInPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "rough_in"));
    private static final StreamCodec<ByteBuf, RoughInPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RoughInPayload::pos, ByteBufCodecs.TRUSTED_COMPOUND_TAG, RoughInPayload::data, RoughInPayload::new);

    static RoughInPayload of(RoughIn roughIn) {
        BlockEntity blockEntity = roughIn.asBlockEntity();
        return new RoughInPayload(blockEntity.getBlockPos(), roughIn.writeSync(blockEntity.getLevel().registryAccess()));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, RoughInPayload::receive);
    }

    private void receive(IPayloadContext context) {
        Level level = context.player().level();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CavityFrameBlock)) {
            return;
        }
        RoughIn.getOrAdd(level, pos, state).readSync(data, level.registryAccess());
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_IMMEDIATE);
    }

    @Override
    public Type<RoughInPayload> type() {
        return TYPE;
    }
}
