package com.reiko.building.plumbing;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Water in a fixture: what stands in the line right behind it, or what is in its basin. */
public class WaterLine extends FluidTank {
    private final BlockEntity owner;
    private final IFluidHandler inlet = new OneWayFlow(this, false);
    private final IFluidHandler spout = new OneWayFlow(this, true);

    public WaterLine(BlockEntity owner, int capacity) {
        super(capacity, fluid -> fluid.is(FluidTags.WATER));
        this.owner = owner;
    }

    @Override
    protected void onContentsChanged() {
        if (owner.getLevel() != null) {
            owner.getLevel().blockEntityChanged(owner.getBlockPos());
        }
    }

    /** For the pipe that fills it. */
    public IFluidHandler inlet() {
        return inlet;
    }

    /** For what is held under it. */
    public IFluidHandler spout() {
        return spout;
    }

    /** Lets water out. False, and nothing happens, if there is less than that. */
    public boolean use(int amount) {
        if (getFluidAmount() < amount) {
            return false;
        }
        drain(amount, FluidAction.EXECUTE);
        return true;
    }
}
