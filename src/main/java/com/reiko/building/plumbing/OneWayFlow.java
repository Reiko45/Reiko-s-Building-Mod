package com.reiko.building.plumbing;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** What a pipe gets to see of a tank that only gives water or only takes it. */
record OneWayFlow(IFluidHandler tank, boolean gives) implements IFluidHandler {
    @Override
    public int getTanks() {
        return tank.getTanks();
    }

    @Override
    public FluidStack getFluidInTank(int index) {
        return tank.getFluidInTank(index);
    }

    @Override
    public int getTankCapacity(int index) {
        return tank.getTankCapacity(index);
    }

    @Override
    public boolean isFluidValid(int index, FluidStack stack) {
        return !gives && tank.isFluidValid(index, stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return gives ? 0 : tank.fill(resource, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return gives ? tank.drain(resource, action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return gives ? tank.drain(maxDrain, action) : FluidStack.EMPTY;
    }
}
