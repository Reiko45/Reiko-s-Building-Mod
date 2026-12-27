package com.reiko.building.fixture;

import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.plumbing.WaterLine;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The water behind a pedestal sink, or in the tank of a toilet. */
public class PlumbedBlockEntity extends BlockEntity {
    private final WaterLine line = new WaterLine(this, FluidType.BUCKET_VOLUME);

    public PlumbedBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLUMBED.get(), pos, state);
    }

    public WaterLine line() {
        return line;
    }

    /** The supply line comes out of the wall or up through the floor. */
    @Nullable
    public IFluidHandler inletAt(@Nullable Direction side) {
        return side == Direction.DOWN || side == getBlockState().getValue(FloorFixtureBlock.FACING).getOpposite() ? line.inlet() : null;
    }

    public static void runTap(Level level, BlockPos pos, BlockState state, PlumbedBlockEntity sink) {
        Taps.run(state, level, pos, sink.line);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        line.writeToNBT(registries, tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        line.readFromNBT(registries, tag);
    }
}
