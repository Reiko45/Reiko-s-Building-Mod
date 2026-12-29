package com.reiko.building.climate;

import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.block.DuctBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.registry.ModItems;
import com.reiko.building.roughin.RoughIn;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Putting ducts and vents into frames, taking them out, and opening and shutting them. */
public final class DuctWork {
    /** Half of what a vent measures, across and up. In a floor or ceiling the first is along the joists. */
    public static final double WALL_ACROSS = 6;
    public static final double WALL_UP = 3.5;
    public static final double FLOOR_ALONG = 6;
    public static final double FLOOR_ACROSS = 2.75;
    public static final double CEILING = 5.5;

    private static final DustParticleOptions WARM = new DustParticleOptions(new Vector3f(1, 0.78F, 0.55F), 0.45F);
    private static final DustParticleOptions COOL = new DustParticleOptions(new Vector3f(0.72F, 0.88F, 1), 0.45F);

    private DuctWork() {
    }

    // ---------------------------------------------------------------- in frames

    public static void run(Level level, BlockPos pos, BlockState frame) {
        RoughIn roughIn = RoughIn.getOrAdd(level, pos, frame);
        roughIn.ducting().setDuct(true);
        finish(roughIn);
    }

    public static void mount(Level level, BlockPos pos, int side, VentFinish finish) {
        RoughIn frame = RoughIn.at(level, pos);
        frame.ducting().setVent(side, finish);
        finish(frame);
    }

    public static VentFinish unmount(Level level, BlockPos pos, int side) {
        RoughIn frame = RoughIn.at(level, pos);
        VentFinish removed = frame.ducting().vent(side);
        frame.ducting().setVent(side, VentFinish.NONE);
        finish(frame);
        return removed;
    }

    /** Takes out the duct, along with a vent that may be left on the far side. */
    public static List<ItemStack> pullDuct(Level level, BlockPos pos) {
        RoughIn frame = RoughIn.at(level, pos);
        List<ItemStack> salvaged = new ArrayList<>();
        addDrops(frame.ducting(), salvaged);
        for (int side = 0; side < Ducting.SIDES; side++) {
            frame.ducting().setVent(side, VentFinish.NONE);
        }
        frame.ducting().setDuct(false);
        finish(frame);
        return salvaged;
    }

    public static void addDrops(Ducting ducting, List<ItemStack> drops) {
        if (ducting.hasDuct()) {
            drops.add(new ItemStack(ModItems.DUCT.get()));
        }
        for (int side = 0; side < Ducting.SIDES; side++) {
            if (ducting.hasVent(side)) {
                drops.add(new ItemStack(ModItems.VENTS.get(ducting.vent(side)).get()));
            }
        }
    }

    private static void finish(RoughIn frame) {
        frame.changed();
        AirDucts.recheck(frame.asBlockEntity().getLevel(), frame.asBlockEntity().getBlockPos());
    }

    // ---------------------------------------------------------------- using a vent

    /** Whether a click on that side of a block landed on the vent there. */
    public static boolean isOnVent(BlockState state, BlockGetter level, BlockPos pos, Direction face, Vec3 location) {
        if (AirDucts.ventAt(level, pos, state, face) == null) {
            return false;
        }
        Vec3 offset = location.subtract(Vec3.atCenterOf(pos)).scale(16);
        if (state.getBlock() instanceof DuctBlock) {
            return true;
        }
        if (face.getAxis().isHorizontal()) {
            double across = face.getAxis() == Direction.Axis.X ? offset.z : offset.x;
            return Math.abs(across) <= WALL_ACROSS && Math.abs(offset.y) <= WALL_UP;
        }
        if (face == Direction.DOWN) {
            return Math.max(Math.abs(offset.x), Math.abs(offset.z)) <= CEILING;
        }
        boolean alongX = state.getValue(FloorFrameBlock.AXIS) == Direction.Axis.X;
        return Math.abs(alongX ? offset.x : offset.z) <= FLOOR_ALONG && Math.abs(alongX ? offset.z : offset.x) <= FLOOR_ACROSS;
    }

    /** Opens or shuts the vent that was clicked. */
    public static boolean toggleVent(BlockState state, Level level, BlockPos pos, Direction face, Vec3 location) {
        if (!isOnVent(state, level, pos, face, location)) {
            return false;
        }
        if (!level.isClientSide) {
            boolean open;
            if (state.getBlock() instanceof DuctBlock) {
                open = !state.getValue(DuctBlock.OPEN);
                level.setBlockAndUpdate(pos, state.setValue(DuctBlock.OPEN, open));
            } else {
                RoughIn frame = RoughIn.at(level, pos);
                int side = Ducting.sideAt(state, face);
                frame.ducting().toggle(side);
                open = frame.ducting().isOpen(side);
                frame.changed();
            }
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.3F, open ? 1.5F : 1.2F);
        }
        return true;
    }

    // ---------------------------------------------------------------- the draft

    /** A few specks of dust in the air that comes out of the vents of a block. */
    public static void showDraft(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getBlock() instanceof DuctBlock) {
            Direction side = state.getValue(DuctBlock.SIDE);
            if (DuctBlock.hasVent(state, side) && state.getValue(DuctBlock.OPEN)) {
                showDraft(state.getValue(DuctBlock.AIR), side, level, pos, random, DuctBlock.VENT_FACE / 16.0);
            }
            return;
        }
        RoughIn frame = state.getBlock() instanceof CavityFrameBlock ? RoughIn.at(level, pos) : null;
        if (frame == null || !frame.ducting().air().moves()) {
            return;
        }
        for (Direction side : Direction.values()) {
            int number = Ducting.sideAt(state, side);
            if (frame.ducting().hasVent(number) && frame.ducting().isOpen(number)) {
                showDraft(frame.ducting().air(), side, level, pos, random, 0.5);
            }
        }
    }

    private static void showDraft(Air air, Direction side, Level level, BlockPos pos, RandomSource random, double face) {
        if (!air.moves()) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            double out = face + 0.06 + random.nextDouble() * 0.5;
            double x = pos.getX() + 0.5 + side.getStepX() * out + (side.getAxis() == Direction.Axis.X ? 0 : (random.nextDouble() - 0.5) * 0.6);
            double y = pos.getY() + 0.5 + side.getStepY() * out + (side.getAxis() == Direction.Axis.Y ? 0 : (random.nextDouble() - 0.5) * 0.35);
            double z = pos.getZ() + 0.5 + side.getStepZ() * out + (side.getAxis() == Direction.Axis.Z ? 0 : (random.nextDouble() - 0.5) * 0.6);
            // Dust hardly moves by itself: warm air rises a little, and cool air sinks.
            level.addParticle(air == Air.WARM ? WARM : COOL, x, y, z, side.getStepX() * 0.6, side.getStepY() * 0.6 + (air == Air.WARM ? 0.25 : -0.25), side.getStepZ() * 0.6);
        }
    }
}
