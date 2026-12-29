package com.reiko.building.roughin;

import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.climate.Ducting;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.registry.ModItems;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What runs through the hollow of a frame: cables, electrical boxes, ducts and plumbing. It is a block entity that a
 * frame only gets with its first cable, box, duct or pipe, because most frames in a house never hold any.
 */
public interface RoughIn {
    Wiring wiring();

    Ducting ducting();

    /** Everything that comes loose when the frame is broken. */
    void addDrops(List<ItemStack> drops);

    CompoundTag writeSync(HolderLookup.Provider registries);

    void readSync(CompoundTag tag, HolderLookup.Provider registries);

    default BlockEntity asBlockEntity() {
        return (BlockEntity) this;
    }

    @Nullable
    static RoughIn at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RoughIn roughIn ? roughIn : null;
    }

    /** The rough-in of a frame, new and empty if it had none. */
    static RoughIn getOrAdd(Level level, BlockPos pos, BlockState frame) {
        RoughIn existing = at(level, pos);
        if (existing != null) {
            return existing;
        }
        BlockEntity added = ModBlockEntities.FRAME.get().create(pos, frame);
        level.setBlockEntity(added);
        return (RoughIn) added;
    }

    /** Saves a change and shows it to everyone nearby, by way of getUpdatePacket. */
    default void changed() {
        BlockEntity self = asBlockEntity();
        self.setChanged();
        self.getLevel().sendBlockUpdated(self.getBlockPos(), self.getBlockState(), self.getBlockState(), Block.UPDATE_CLIENTS);
    }

    /**
     * For getUpdatePacket. The game sends that along with every change to the block, also when a command or another
     * mod puts a whole wall in place. The usual packet would be lost, because it cannot add a block entity.
     */
    @SuppressWarnings("unchecked")
    default Packet<ClientGamePacketListener> updatePacket() {
        return (Packet<ClientGamePacketListener>) (Packet<?>) RoughInPayload.of(this).toVanillaClientbound();
    }

    /** Saves the cables, boxes, ducts and vents. Frames without a duct are saved as they were before there were any. */
    static void save(RoughIn frame, CompoundTag tag) {
        tag.put("wiring", frame.wiring().save());
        if (!frame.ducting().isEmpty()) {
            tag.put("ducting", frame.ducting().save());
        }
    }

    static void load(RoughIn frame, CompoundTag tag) {
        frame.wiring().load(tag.getCompound("wiring"));
        frame.ducting().load(tag.getCompound("ducting"));
    }

    /** Adds the electrical parts to what a frame drops. */
    static void addWiringDrops(Wiring wiring, List<ItemStack> drops) {
        for (Cable cable : Cable.values()) {
            if (wiring.has(cable)) {
                drops.add(new ItemStack(ModItems.CABLES.get(cable).get()));
            }
        }
        for (int side = 0; side < Wiring.SIDES; side++) {
            Device device = wiring.device(side);
            if (device != Device.NONE) {
                drops.add(new ItemStack(ModItems.ELECTRICAL_BOX.get()));
            }
            if (device.needsBox()) {
                drops.add(new ItemStack(ModItems.deviceItem(device)));
            }
        }
    }

    /**
     * The game leaves out block entities that the client cannot make up by itself when it sends a chunk, and frames
     * do not have one by default. So they follow right behind it.
     */
    static void sendWithChunk(ChunkWatchEvent.Sent event) {
        ServerPlayer player = event.getPlayer();
        for (BlockEntity blockEntity : event.getChunk().getBlockEntities().values()) {
            if (blockEntity instanceof RoughIn roughIn && blockEntity.getBlockState().getBlock() instanceof CavityFrameBlock) {
                PacketDistributor.sendToPlayer(player, RoughInPayload.of(roughIn));
            }
        }
    }
}
