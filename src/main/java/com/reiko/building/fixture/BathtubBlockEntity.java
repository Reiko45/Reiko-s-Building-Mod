package com.reiko.building.fixture;

import com.reiko.building.block.BathtubBlock;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.plumbing.WaterLine;
import com.reiko.building.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** The water in a tub and in the line behind it. Only the half with the taps uses it. */
public class BathtubBlockEntity extends BlockEntity {
    private static final int CAPACITY = 3 * FluidType.BUCKET_VOLUME;
    private static final int LEVELS = 4;
    /** Per tick. A full tub takes a quarter of a minute to fill, and half of that to drain. */
    private static final int FILL = 10;
    private static final int DRAIN = 20;
    /** How long the taps stay open without a drop, as a thin pipe does not always keep up. */
    private static final int PATIENCE = 40;

    private final WaterLine line = new WaterLine(this, FluidType.BUCKET_VOLUME);
    private final WaterLine basin = new WaterLine(this, CAPACITY);
    private boolean draining;
    private int dry;

    public BathtubBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BATHTUB.get(), pos, state);
    }

    public WaterLine line() {
        return line;
    }

    public WaterLine basin() {
        return basin;
    }

    public void turnTaps(Player player) {
        if (!getBlockState().getValue(BathtubBlock.RUNNING)) {
            if (basin.getSpace() == 0) {
                Taps.tell(player, "tub_full");
                return;
            }
            draining = false;
        }
        dry = 0;
        Taps.turn(getBlockState(), level, worldPosition, player, line);
    }

    public void pullPlug(Player player) {
        draining = !draining && !basin.isEmpty();
        if (draining && getBlockState().getValue(BathtubBlock.RUNNING)) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BathtubBlock.RUNNING, false));
        }
        Taps.tell(player, draining ? "tub_draining" : basin.isEmpty() ? "tub_empty" : "tub_plugged");
        level.playSound(null, worldPosition, draining ? SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT : SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, 0.9F);
        setChanged();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BathtubBlockEntity tub) {
        boolean running = state.getValue(BathtubBlock.RUNNING);
        if (running) {
            int poured = tub.basin.fill(tub.line.drain(Math.min(FILL, tub.basin.getSpace()), FluidAction.EXECUTE), FluidAction.EXECUTE);
            tub.dry = poured > 0 ? 0 : tub.dry + 1;
            running = tub.basin.getSpace() > 0 && tub.dry < PATIENCE;
        }
        if (tub.draining) {
            tub.basin.drain(DRAIN, FluidAction.EXECUTE);
            tub.draining = !tub.basin.isEmpty();
        }
        int water = (tub.basin.getFluidAmount() * LEVELS + CAPACITY - 1) / CAPACITY;
        if (water != state.getValue(BathtubBlock.WATER) || running != state.getValue(BathtubBlock.RUNNING)) {
            level.setBlockAndUpdate(pos, state.setValue(BathtubBlock.WATER, water).setValue(BathtubBlock.RUNNING, running));
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos next = pos.relative(side);
                BlockState half = level.getBlockState(next);
                if (half.is(state.getBlock()) && !half.getValue(BathtubBlock.TAPS) && BathtubBlock.tapsOf(half, next).equals(pos)) {
                    level.setBlockAndUpdate(next, half.setValue(BathtubBlock.WATER, water));
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        line.writeToNBT(registries, tag);
        tag.put("basin", basin.writeToNBT(registries, new CompoundTag()));
        tag.putBoolean("draining", draining);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        line.readFromNBT(registries, tag);
        basin.readFromNBT(registries, tag.getCompound("basin"));
        draining = tag.getBoolean("draining");
    }
}
