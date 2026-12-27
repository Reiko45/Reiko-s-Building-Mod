package com.reiko.building.plumbing;

import com.reiko.building.block.WaterFixtureBlock;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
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

/** The water that stands in the line right behind a faucet or shower head. */
public class WaterFixtureBlockEntity extends BlockEntity {
    /** What raises the water in a cauldron by one of its three steps. */
    private static final int CAULDRON_STEP = 334;
    private static final int SHOWER_REACH = 3;

    private final WaterLine line = new WaterLine(this, FluidType.BUCKET_VOLUME);
    /** Water that ran out of the faucet and has not yet been taken up by what stands below. */
    private int poured;

    public WaterFixtureBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_FIXTURE.get(), pos, state);
    }

    /** The supply line comes out of the wall. */
    @Nullable
    public IFluidHandler inletAt(@Nullable Direction side) {
        return side == getBlockState().getValue(WaterFixtureBlock.FACING).getOpposite() ? line.inlet() : null;
    }

    public WaterLine line() {
        return line;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, WaterFixtureBlockEntity fixture) {
        if (!Taps.run(state, level, pos, fixture.line)) {
            return;
        }
        if (((WaterFixtureBlock) state.getBlock()).kind() == WaterFixtureBlock.Kind.FAUCET) {
            fixture.poured = fillBelow(level, pos.below(), fixture.poured + Taps.FLOW);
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
        line.writeToNBT(registries, tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        line.readFromNBT(registries, tag);
    }
}
