package com.reiko.building.client;

import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.client.RoofLook.Beam;
import com.reiko.building.client.RoofLook.Low;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.porch.Posts;
import com.reiko.building.porch.Row;
import com.reiko.building.roof.RoofShape;
import com.reiko.building.roof.RoofShape.Base;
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
        Row row = Row.of(pos, state);
        BlockState above = level.getBlockState(pos.above());
        RoofShape eave = RoofShape.isRoof(above) ? RoofShape.of(level, pos.above(), above) : null;
        boolean under = eave != null && eave.base() == Base.BOXED;
        int closed = 0;
        long sides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Edge edge = RoofShape.edge(shape.slopes(), side);
            if (edge != Edge.LOW) {
                int look = side(level, pos, state, shape, row, side, edge);
                // Below an eave there is no room for the flashing, and no need.
                sides |= RoofLook.at(side, under ? look & ~RoofLook.FLASHING : look);
            } else if (cover.stage() == 3 && Flue.isMasonry(level.getBlockState(pos.relative(side)))) {
                sides |= RoofLook.at(side, RoofLook.FLASHING);
            }
            if (under && edge != Edge.HIGH) {
                closed |= closed(level, pos, eave, side, edge);
            }
        }
        int variant = cover == RoofLayer.RAFTERS ? 0 : Math.floorMod((int) (state.getSeed(pos) >> 16), 3);
        Low low = new Low(row.step(), row.pitch(), beams(level, pos, state, shape.slopes()), closed);
        return new RoofLook.Placed(new RoofLook(cover, state.getValue(PorchRoofBlock.SOFFIT), shape, false, sides, 0, variant, 0, low), Collections.emptyMap());
    }

    /** Whether the gap up to the eave of a steep roof right above is open on one side, see {@link Low}. */
    private static int closed(BlockAndTintGetter level, BlockPos pos, RoofShape eave, Direction side, Edge edge) {
        int bit = 1 << side.get2DDataValue();
        if ((eave.eaves() >> side.getOpposite().get2DDataValue() & 1) != 0 && RoofShape.edge(eave.slopes(), side) == Edge.LOW) {
            return bit << 4;
        }
        BlockPos beside = pos.relative(side);
        BlockState next = level.getBlockState(beside);
        if (edge == Edge.LOW || RoofLook.isAgainst(level, beside, next, side)) {
            return 0;
        }
        return PorchRoofs.isRoof(next) && RoofShape.isRoof(level.getBlockState(beside.above())) ? 0 : bit;
    }

    private static int side(BlockAndTintGetter level, BlockPos pos, BlockState state, RoofShape shape, Row row, Direction side, Edge edge) {
        BlockPos beside = pos.relative(side);
        BlockState neighbor = PorchRoofs.roof(level, beside, row);
        int slopes = neighbor == null ? 0 : PorchRoofs.slopes(level, row.in(beside), neighbor);
        BlockState next = level.getBlockState(beside);
        boolean against = !PorchRoofs.isRoof(next) && RoofLook.isAgainst(level, beside, next, side);
        int flashing = state.getValue(PorchRoofBlock.COVER).stage() == 3 ? RoofLook.FLASHING : 0;
        if (edge == Edge.SLOPED) {
            return neighbor != null && RoofShape.meet(shape.slopes(), side, slopes) ? 0 : against ? flashing : RoofLook.RAKE;
        }
        if (neighbor != null && RoofShape.edge(slopes, side.getOpposite()) == Edge.HIGH) {
            return RoofLook.RIDGE;
        }
        if (PorchRoofs.carriesOn(level, pos, row, side)) {
            return 0;
        }
        if (PorchRoofs.isUnderEave(level, pos, state, side)) {
            return RoofLook.TUCKED | RoofLook.LEDGER;
        }
        return against ? RoofLook.LEDGER | flashing : RoofLook.TOP;
    }

    private static List<Beam> beams(BlockAndTintGetter level, BlockPos pos, BlockState state, int slopes) {
        List<Beam> beams = new ArrayList<>(2);
        for (Posts.Beam beam : PorchRoofs.beams(level, pos, state)) {
            double along = PorchRoofs.alongSlope(slopes, beam.axis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X, beam.across());
            Timber.cross(beams, new Beam(beam.wood(), beam.axis(), beam.across().at(), beam.from(), beam.to(), Mth.clamp(PorchRoofs.beamBottom(state, along), -16, 16),
                    PorchRoofs.beamTop(state, along), beam.from() > 0, beam.to() < 16));
        }
        return List.copyOf(beams);
    }
}
