package com.reiko.building.block;

import com.reiko.building.item.FrameTool;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A fixture or cabinet with its back to a wall. FACING points into the room. Places on it are measured in sixteenths
 * of a block across from the left, as seen from the room, up, and out from the wall.
 */
public abstract class FloorFixtureBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    protected FloorFixtureBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** The way "across" grows: to the right for someone who looks at the front. */
    public static Direction across(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** Where on the fixture a click landed, as across, up and out. */
    public static Vec3 onFixture(BlockState state, BlockPos pos, Vec3 click) {
        Vec3 local = click.subtract(Vec3.atLowerCornerOf(pos)).scale(16);
        Direction facing = state.getValue(FACING);
        return new Vec3(along(across(facing), local), local.y, along(facing, local));
    }

    private static double along(Direction direction, Vec3 local) {
        double value = direction.getAxis() == Direction.Axis.X ? local.x : local.z;
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? value : 16 - value;
    }

    /** A place on the fixture as a point in the world. */
    public static Vec3 inWorld(BlockState state, BlockPos pos, double across, double up, double out) {
        Direction facing = state.getValue(FACING);
        Direction right = across(facing);
        double a = (across - 8) / 16;
        double f = (out - 8) / 16;
        return Vec3.atLowerCornerWithOffset(pos, 0.5 + right.getStepX() * a + facing.getStepX() * f, up / 16, 0.5 + right.getStepZ() * a + facing.getStepZ() * f);
    }

    protected static VoxelShape part(Direction facing, double a0, double y0, double f0, double a1, double y1, double f1) {
        return switch (facing) {
            case SOUTH -> box(a0, y0, f0, a1, y1, f1);
            case NORTH -> box(16 - a1, y0, 16 - f1, 16 - a0, y1, 16 - f0);
            case EAST -> box(f0, y0, 16 - a1, f1, y1, 16 - a0);
            default -> box(16 - f1, y0, a0, 16 - f0, y1, a1);
        };
    }

    /** @param boxes each as across, up and out from, and the same to */
    protected static Map<Direction, VoxelShape> shapes(double[]... boxes) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                shape = Shapes.or(shape, part(facing, b[0], b[1], b[2], b[3], b[4], b[5]));
            }
            shapes.put(facing, shape);
        }
        return shapes;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Whether this block lines up with the other one, if it is placed on its side. */
    protected boolean linesUpWith(BlockState other) {
        return isKitchen(this) && isKitchen(other.getBlock());
    }

    private static boolean isKitchen(Block block) {
        return block instanceof CabinetBlock || block instanceof ApplianceBlock;
    }

    /** Whether something is used on a cabinet or appliance to build, and not to open it. That way a row goes up without sneaking. */
    protected static boolean goesInRow(ItemStack stack) {
        return stack.getItem() instanceof FrameTool || stack.getItem() instanceof BlockItem item && isKitchen(item.getBlock());
    }

    /**
     * Removes the other half of something that is two blocks large, before a player in creative mode breaks this one.
     * Nothing drops there. The half that was hit must not notice, or it would break and drop by itself.
     */
    protected static void takeAlong(Level level, BlockPos other, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockState half = level.getBlockState(other);
            level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, other, Block.getId(half));
        }
    }

    /**
     * Used on a wall it goes against that wall, and in a row it lines up with its neighbor. On top of a cabinet or
     * appliance it faces the same way, and otherwise it faces the player.
     */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        if (linesUpWith(against) && face.getAxis() == across(against.getValue(FACING)).getAxis() || face == Direction.UP && isKitchen(this) && isKitchen(against.getBlock())) {
            return defaultBlockState().setValue(FACING, against.getValue(FACING));
        }
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
