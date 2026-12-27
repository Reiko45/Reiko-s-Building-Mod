package com.reiko.building.fixture;

import com.reiko.building.block.CabinetBlock;
import com.reiko.building.block.SinkCabinetBlock;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.plumbing.WaterLine;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** What is stored in a cabinet, and the water for the sink on it if it has one. */
public class CabinetBlockEntity extends StorageBlockEntity {
    private static final int SLOTS = 27;

    private final WaterLine line = new WaterLine(this, FluidType.BUCKET_VOLUME);

    public CabinetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CABINET.get(), pos, state, SLOTS);
    }

    @Override
    protected SoundEvent doorSound(boolean open) {
        return open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.threeRows(id, inventory, this);
    }

    // ---------------------------------------------------------------- water

    public WaterLine line() {
        return line;
    }

    /** The supply line comes out of the wall or up through the floor. */
    @Nullable
    public IFluidHandler inletAt(@Nullable Direction side) {
        BlockState state = getBlockState();
        return SinkCabinetBlock.hasSink(state) && (side == Direction.DOWN || side == state.getValue(CabinetBlock.FACING).getOpposite()) ? line.inlet() : null;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CabinetBlockEntity cabinet) {
        if (SinkCabinetBlock.hasSink(state)) {
            Taps.run(state, level, pos, cabinet.line);
        } else {
            level.setBlockAndUpdate(pos, state.setValue(SinkCabinetBlock.RUNNING, false));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!line.isEmpty()) {
            line.writeToNBT(registries, tag);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        line.readFromNBT(registries, tag);
    }
}
