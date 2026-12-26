package com.reiko.building.plumbing;

import com.reiko.building.block.WaterMainBlock;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Presses water into every pipe that reaches it, for as long as its valve is open. */
public class WaterMainBlockEntity extends BlockEntity {
    /** One bucket a second on each side, more than any house uses at once. */
    private static final int PRESSURE = 50;

    private final FluidTank supply = new FluidTank(FluidType.BUCKET_VOLUME);
    private final IFluidHandler outlet = new OneWayFlow(supply, true);

    public WaterMainBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_MAIN.get(), pos, state);
    }

    /** Pipes join on any side but the one with the valve. */
    @Nullable
    public IFluidHandler outletAt(@Nullable Direction side) {
        return side == getBlockState().getValue(WaterMainBlock.FACING) ? null : outlet;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, WaterMainBlockEntity main) {
        boolean open = state.getValue(WaterMainBlock.OPEN);
        main.supply.setFluid(open ? new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME) : FluidStack.EMPTY);
        if (!open) {
            return;
        }
        for (Direction side : Direction.values()) {
            IFluidHandler pipe = main.outletAt(side) == null ? null
                    : level.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(side), side.getOpposite());
            if (pipe != null) {
                FluidUtil.tryFluidTransfer(pipe, main.supply, PRESSURE, true);
            }
        }
    }
}
