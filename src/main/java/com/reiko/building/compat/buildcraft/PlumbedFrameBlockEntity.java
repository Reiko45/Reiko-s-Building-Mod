package com.reiko.building.compat.buildcraft;

import buildcraftreborn.transport.block.BlockPipeHolder;
import buildcraftreborn.transport.tile.TilePipeHolder;
import com.reiko.building.climate.DuctWork;
import com.reiko.building.climate.Ducting;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.roughin.RoughIn;
import com.reiko.building.roughin.Wiring;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The rough-in of a frame in a game with BuildCraft Reborn. It is one of that mod's own pipe holders, so the pipe in a
 * wall is a real one: it joins, carries and shows fluids like any other, with or without a wall around it.
 */
public class PlumbedFrameBlockEntity extends TilePipeHolder implements RoughIn {
    private final Wiring wiring = new Wiring();
    private final Ducting ducting = new Ducting();
    private boolean hadPipe;

    public PlumbedFrameBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    /** The holder asks for BuildCraft's type, which belongs to its pipe block alone. */
    @Override
    public BlockEntityType<?> getType() {
        return ModBlockEntities.FRAME.get();
    }

    @Override
    public Wiring wiring() {
        return wiring;
    }

    @Override
    public Ducting ducting() {
        return ducting;
    }

    /** One more tick after a pipe is gone lets the holder tell its neighbors. Frames with only cables stay idle. */
    void tickPipe() {
        boolean hasPipe = getPipe() != null;
        if (hasPipe || hadPipe) {
            update();
        }
        hadPipe = hasPipe;
    }

    @Override
    public void addDrops(List<ItemStack> drops) {
        RoughIn.addWiringDrops(wiring, drops);
        DuctWork.addDrops(ducting, drops);
        NonNullList<ItemStack> plumbing = NonNullList.create();
        BlockPipeHolder.addDrops(this, plumbing);
        drops.addAll(plumbing);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        RoughIn.save(this, tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        RoughIn.load(this, tag);
    }

    @Override
    public CompoundTag writeSync(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        RoughIn.save(this, tag);
        return tag;
    }

    @Override
    public void readSync(CompoundTag tag, HolderLookup.Provider registries) {
        RoughIn.load(this, tag);
        handleUpdateTag(tag, registries);
    }

    /** A chunk leaves this out for frames, see RoughIn.sendWithChunk. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return new CompoundTag();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return updatePacket();
    }
}
