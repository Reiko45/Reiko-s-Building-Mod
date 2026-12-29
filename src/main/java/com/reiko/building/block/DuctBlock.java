package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.climate.Air;
import com.reiko.building.climate.AirDucts;
import com.reiko.building.climate.DuctWork;
import com.reiko.building.climate.VentFinish;
import com.reiko.building.item.FrameTool;
import com.reiko.building.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A duct out in the open, under a basement ceiling or in an attic. It joins the ducts and furnaces around it, and can have one vent. */
public class DuctBlock extends Block {
    public static final MapCodec<DuctBlock> CODEC = simpleCodec(DuctBlock::new);
    public static final EnumProperty<VentFinish> VENT = EnumProperty.create("vent", VentFinish.class);
    /** Where the vent is, if it has one. */
    public static final DirectionProperty SIDE = DirectionProperty.create("side", Direction.values());
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<Air> AIR = EnumProperty.create("air", Air.class);

    /** The duct reaches from here to as far from the other side. */
    public static final double NEAR = 3.5;
    public static final double FAR = 16 - NEAR;
    /** How far a vent stands out from the middle. */
    public static final double VENT_FACE = 6;

    /** By the sides that it goes on to, one bit each. */
    private static final VoxelShape[] SHAPES = new VoxelShape[1 << Direction.values().length];

    public DuctBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VENT, VentFinish.NONE).setValue(SIDE, Direction.DOWN).setValue(OPEN, true).setValue(AIR, Air.STILL));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VENT, SIDE, OPEN, AIR);
    }

    public static boolean hasVent(BlockState state, Direction side) {
        return state.getValue(VENT) != VentFinish.NONE && state.getValue(SIDE) == side;
    }

    public static BlockState withoutVent(BlockState state) {
        return state.setValue(VENT, VentFinish.NONE).setValue(OPEN, true).setValue(AIR, Air.STILL);
    }

    /** Whether there is room for a vent on that side. */
    public static boolean canOpen(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        return !AirDucts.leadsOn(level, pos, side);
    }

    // ---------------------------------------------------------------- shape

    /** The sides on which it goes on, one bit each. A side with a vent stays as it is. */
    public static int arms(BlockGetter level, BlockPos pos, BlockState state) {
        int arms = 0;
        for (Direction side : Direction.values()) {
            if (!hasVent(state, side) && AirDucts.leadsOn(level, pos, side)) {
                arms |= 1 << side.ordinal();
            }
        }
        return arms;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int arms = arms(level, pos, state);
        if (SHAPES[arms] == null) {
            VoxelShape shape = box(NEAR, NEAR, NEAR, FAR, FAR, FAR);
            for (Direction side : Direction.values()) {
                if ((arms & 1 << side.ordinal()) != 0) {
                    boolean x = side.getAxis() == Direction.Axis.X;
                    boolean y = side.getAxis() == Direction.Axis.Y;
                    boolean z = side.getAxis() == Direction.Axis.Z;
                    double from = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? FAR : 0;
                    double to = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : NEAR;
                    shape = Shapes.or(shape, box(x ? from : NEAR, y ? from : NEAR, z ? from : NEAR, x ? to : FAR, y ? to : FAR, z ? to : FAR));
                }
            }
            SHAPES[arms] = shape;
        }
        return SHAPES[arms];
    }

    /** The shape depends on what is around it, so the game must not ask for it to find out about daylight. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    // ---------------------------------------------------------------- vent

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof FrameTool ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return DuctWork.toggleVent(state, level, pos, hit.getDirection(), hit.getLocation()) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        DuctWork.showDraft(state, level, pos, random);
    }

    // ---------------------------------------------------------------- air

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this) || oldState.getValue(VENT) != state.getValue(VENT)) {
            AirDucts.recheck(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            AirDucts.recheck(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** The furnace may have stopped, or gone, while this was not loaded. */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AIR).moves();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        AirDucts.recheck(level, pos);
    }

    // ---------------------------------------------------------------- the rest

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty() && state.getValue(VENT) != VentFinish.NONE) {
            drops.add(new ItemStack(ModItems.VENTS.get(state.getValue(VENT)).get()));
        }
        return drops;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(SIDE, rotation.rotate(state.getValue(SIDE)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(SIDE, mirror.mirror(state.getValue(SIDE)));
    }
}
