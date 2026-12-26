package com.reiko.building.plumbing;

import com.reiko.building.block.WaterFixtureBlock;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** The water that stands in the line right behind a faucet or shower head. */
public class WaterFixtureBlockEntity extends BlockEntity {
    /** Per tick. Even the slowest pipe carries twice that. */
    private static final int FLOW = 5;
    /** What raises the water in a cauldron by one of its three steps. */
    private static final int CAULDRON_STEP = 334;
    private static final int SHOWER_REACH = 3;

    private final FluidTank tank = new FluidTank(FluidType.BUCKET_VOLUME, fluid -> fluid.is(FluidTags.WATER)) {
        @Override
        protected void onContentsChanged() {
            level.blockEntityChanged(worldPosition);
        }
    };
    private final IFluidHandler inlet = new OneWayFlow(tank, false);
    private final IFluidHandler spout = new OneWayFlow(tank, true);
    /** Water that ran out of the faucet and has not yet been taken up by what stands below. */
    private int poured;

    public WaterFixtureBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_FIXTURE.get(), pos, state);
    }

    /** The supply line comes out of the wall. */
    @Nullable
    public IFluidHandler inletAt(@Nullable Direction side) {
        return side == getBlockState().getValue(WaterFixtureBlock.FACING).getOpposite() ? inlet : null;
    }

    public IFluidHandler spout() {
        return spout;
    }

    public boolean hasWater() {
        return tank.getFluidAmount() >= FLOW;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, WaterFixtureBlockEntity fixture) {
        if (!state.getValue(WaterFixtureBlock.RUNNING)) {
            return;
        }
        if (!fixture.hasWater()) {
            level.setBlockAndUpdate(pos, state.setValue(WaterFixtureBlock.RUNNING, false));
            return;
        }
        fixture.tank.drain(FLOW, FluidAction.EXECUTE);
        if (((WaterFixtureBlock) state.getBlock()).kind() == WaterFixtureBlock.Kind.FAUCET) {
            fixture.poured = fillBelow(level, pos.below(), fixture.poured + FLOW);
        } else {
            for (Entity entity : level.getEntities((Entity) null, new AABB(pos).expandTowards(0, -SHOWER_REACH, 0), Entity::isOnFire)) {
                entity.clearFire();
            }
        }
    }

    /** @return the water that is left over for later */
    private static int fillBelow(Level level, BlockPos below, int amount) {
        BlockState state = level.getBlockState(below);
        if (state.is(Blocks.CAULDRON) || state.is(Blocks.WATER_CAULDRON)) {
            if (amount < CAULDRON_STEP) {
                return amount;
            }
            if (state.is(Blocks.CAULDRON)) {
                level.setBlockAndUpdate(below, Blocks.WATER_CAULDRON.defaultBlockState());
            } else if (state.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL) {
                level.setBlockAndUpdate(below, state.cycle(LayeredCauldronBlock.LEVEL));
            }
            return 0;
        }
        IFluidHandler basin = level.getCapability(Capabilities.FluidHandler.BLOCK, below, Direction.UP);
        if (basin != null) {
            basin.fill(new FluidStack(Fluids.WATER, amount), FluidAction.EXECUTE);
        }
        return 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tank.writeToNBT(registries, tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag);
    }
}
