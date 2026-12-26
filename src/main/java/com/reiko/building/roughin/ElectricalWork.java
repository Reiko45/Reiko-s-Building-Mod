package com.reiko.building.roughin;

import com.reiko.building.block.WallFrameBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Putting electrical parts into frames, taking them out, and using them. */
public final class ElectricalWork {
    /** How far from the middle of a wall a click still counts as one on the wall plate there. */
    private static final double PLATE_REACH = 5 / 16.0;

    private ElectricalWork() {
    }

    /** The number of a side that can hold a device, or -1. Corners are full of studs, and floors take none. */
    public static int sideAt(BlockState state, Direction face) {
        if (!(state.getBlock() instanceof WallFrameBlock wall) || wall.kind().isCorner()) {
            return -1;
        }
        Direction facing = state.getValue(WallFrameBlock.FACING);
        return face == facing ? 0 : face == facing.getOpposite() ? 1 : -1;
    }

    public static Device deviceOn(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        int side = sideAt(state, face);
        RoughIn frame = side < 0 ? null : RoughIn.at(level, pos);
        return frame == null ? Device.NONE : frame.wiring().device(side);
    }

    public static boolean isLiveOutlet(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return deviceOn(state, level, pos, face) == Device.OUTLET && RoughIn.at(level, pos).wiring().feedsOutlets();
    }

    public static boolean isOnPlate(BlockPos pos, Direction face, Vec3 location) {
        Vec3 offset = location.subtract(Vec3.atCenterOf(pos));
        double across = face.getAxis() == Direction.Axis.X ? offset.z : offset.x;
        return Math.abs(across) < PLATE_REACH && Math.abs(offset.y) < PLATE_REACH;
    }

    /** The side whose switch was clicked, or -1 if the click went past it. */
    public static int switchAt(BlockState state, BlockGetter level, BlockPos pos, Direction face, Vec3 location) {
        return deviceOn(state, level, pos, face) == Device.SWITCH && isOnPlate(pos, face, location) ? sideAt(state, face) : -1;
    }

    public static boolean flipSwitch(BlockState state, Level level, BlockPos pos, BlockHitResult hit) {
        int side = switchAt(state, level, pos, hit.getDirection(), hit.getLocation());
        if (side < 0) {
            return false;
        }
        if (!level.isClientSide) {
            RoughIn frame = RoughIn.at(level, pos);
            frame.wiring().flip(side);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, frame.wiring().isOn(side) ? 0.6F : 0.5F);
            finish(frame);
        }
        return true;
    }

    public static void runCable(Level level, BlockPos pos, BlockState state, Cable cable) {
        RoughIn frame = RoughIn.getOrAdd(level, pos, state);
        frame.wiring().add(cable);
        finish(frame);
    }

    /** Puts a switch in charge of a cable that runs past it. */
    public static void control(Level level, BlockPos pos, int side, Cable cable) {
        RoughIn frame = RoughIn.at(level, pos);
        frame.wiring().control(side, cable);
        finish(frame);
    }

    public static void mount(Level level, BlockPos pos, BlockState state, int side, Device device) {
        RoughIn frame = RoughIn.getOrAdd(level, pos, state);
        frame.wiring().setDevice(side, device);
        finish(frame);
    }

    /** Takes the outlet or switch off a box, or else the empty box out of the wall. */
    public static Device unmount(Level level, BlockPos pos, int side) {
        RoughIn frame = RoughIn.at(level, pos);
        Device removed = frame.wiring().device(side);
        frame.wiring().setDevice(side, removed.needsBox() ? Device.BOX : Device.NONE);
        finish(frame);
        return removed;
    }

    @Nullable
    public static Cable pullCable(Level level, BlockPos pos) {
        RoughIn frame = RoughIn.at(level, pos);
        Cable cable = frame.wiring().last();
        if (cable != null) {
            frame.wiring().remove(cable);
            finish(frame);
        }
        return cable;
    }

    private static void finish(RoughIn frame) {
        Level level = frame.asBlockEntity().getLevel();
        BlockPos pos = frame.asBlockEntity().getBlockPos();
        frame.changed();
        // Outlets that were added or removed change what redstone finds here.
        level.updateNeighborsAt(pos, frame.asBlockEntity().getBlockState().getBlock());
        Circuits.recheck(level, pos);
    }
}
