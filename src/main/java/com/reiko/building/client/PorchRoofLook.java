package com.reiko.building.client;

import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.client.RoofLook.Beam;
import com.reiko.building.client.RoofLook.Low;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.porch.Posts;
import com.reiko.building.roof.RoofShape;
import com.reiko.building.roof.RoofShape.Edge;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Works out the look of a low porch roof, see {@link RoofLook}. */
final class PorchRoofLook {
    private PorchRoofLook() {
    }

    static RoofLook.Placed of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        RoofLayer cover = state.getValue(PorchRoofBlock.COVER);
        RoofShape shape = PorchRoofs.shape(level, pos, state);
        int height = PorchRoofs.height(pos, state);
        long sides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Edge edge = RoofShape.edge(shape.slopes(), side);
            if (edge != Edge.LOW) {
                sides |= RoofLook.at(side, side(level, pos, state, shape, height, side, edge));
            }
        }
        int variant = cover == RoofLayer.RAFTERS ? 0 : Math.floorMod((int) (state.getSeed(pos) >> 16), 3);
        Low low = new Low(state.getValue(PorchRoofBlock.STEP), beams(level, pos, state, shape.slopes()));
        return new RoofLook.Placed(new RoofLook(cover, state.getValue(PorchRoofBlock.SOFFIT), shape, false, sides, 0, variant, 0, low), Collections.emptyMap());
    }

    private static int side(BlockAndTintGetter level, BlockPos pos, BlockState state, RoofShape shape, int height, Direction side, Edge edge) {
        BlockPos beside = pos.relative(side);
        BlockState neighbor = PorchRoofs.roof(level, beside, height);
        int slopes = neighbor == null ? 0 : PorchRoofs.slopes(level, PorchRoofs.place(beside, height), neighbor);
        BlockState next = level.getBlockState(beside);
        boolean against = !PorchRoofs.isRoof(next) && RoofLook.isAgainst(level, beside, next, side);
        int flashing = state.getValue(PorchRoofBlock.COVER).stage() == 3 ? RoofLook.FLASHING : 0;
        if (edge == Edge.SLOPED) {
            return neighbor != null && RoofShape.meet(shape.slopes(), side, slopes) ? 0 : against ? flashing : RoofLook.RAKE;
        }
        if (neighbor != null && RoofShape.edge(slopes, side.getOpposite()) == Edge.HIGH) {
            return RoofLook.RIDGE;
        }
        if (PorchRoofs.carriesOn(level, pos, height, side)) {
            return 0;
        }
        if (PorchRoofs.isUnderEave(level, pos, state, side)) {
            return RoofLook.TUCKED | RoofLook.LEDGER;
        }
        return against ? RoofLook.LEDGER | flashing : RoofLook.TOP;
    }

    private static List<Beam> beams(BlockAndTintGetter level, BlockPos pos, BlockState state, int slopes) {
        List<Beam> beams = new ArrayList<>(2);
        int step = state.getValue(PorchRoofBlock.STEP);
        for (Posts.Beam beam : PorchRoofs.beams(level, pos, state)) {
            double along = PorchRoofs.alongSlope(slopes, beam.axis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X, beam.across());
            Timber.cross(beams, new Beam(beam.wood(), beam.axis(), beam.across().at(), beam.from(), beam.to(), Mth.clamp(PorchRoofs.beamBottom(step, along), -16, 16),
                    PorchRoofs.beamTop(step, along), beam.from() > 0, beam.to() < 16));
        }
        return List.copyOf(beams);
    }
}
