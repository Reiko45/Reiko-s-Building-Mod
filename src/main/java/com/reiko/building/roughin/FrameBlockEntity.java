package com.reiko.building.roughin;

import com.reiko.building.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The rough-in of a frame in a game without BuildCraft Reborn: electrical work only. */
public class FrameBlockEntity extends BlockEntity implements RoughIn {
    private final Wiring wiring = new Wiring();
    /** A pipe from when BuildCraft Reborn was installed. It is kept, so that it is back when the mod is. */
    private CompoundTag pipe = new CompoundTag();

    public FrameBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FRAME.get(), pos, state);
    }

    @Override
    public Wiring wiring() {
        return wiring;
    }

    @Override
    public void addDrops(List<ItemStack> drops) {
        RoughIn.addWiringDrops(wiring, drops);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("wiring", wiring.save());
        if (!pipe.isEmpty()) {
            tag.put("pipe", pipe);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        wiring.load(tag.getCompound("wiring"));
        pipe = tag.getCompound("pipe");
    }

    @Override
    public CompoundTag writeSync(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("wiring", wiring.save());
        return tag;
    }

    @Override
    public void readSync(CompoundTag tag, HolderLookup.Provider registries) {
        wiring.load(tag.getCompound("wiring"));
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return updatePacket();
    }
}
