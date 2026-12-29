package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.garage.GarageOpenerBlockEntity;
import com.reiko.building.item.FrameTool;
import com.reiko.building.item.LayerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The button for a garage opener. It works the nearest one by itself, and its lamp while sneaking. */
public class GarageButtonBlock extends WallMountedBlock {
    public static final MapCodec<GarageButtonBlock> CODEC = simpleCodec(GarageButtonBlock::new);
    public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");

    private static final int REACH = 16;
    private static final int REACH_UP = 6;
    private static final int PRESS_TICKS = 8;

    public GarageButtonBlock(BlockBehaviour.Properties properties) {
        super(box(5.75, 5, 14.8, 10.25, 12, 16), properties);
        registerDefaultState(defaultBlockState().setValue(PRESSED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PRESSED);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof FrameTool ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && !state.getValue(PRESSED)) {
            level.setBlockAndUpdate(pos, state.setValue(PRESSED, true));
            level.scheduleTick(pos, this, PRESS_TICKS);
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.2F);
            GarageOpenerBlockEntity opener = GarageOpenerBlockEntity.near(level, pos, REACH, REACH_UP);
            if (opener == null) {
                player.displayClientMessage(LayerItem.message("button_without_opener", REACH), true);
            } else if (player.isSecondaryUseActive()) {
                opener.switchLamp(player);
            } else {
                opener.press(player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PRESSED)) {
            level.setBlockAndUpdate(pos, state.setValue(PRESSED, false));
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.3F, 1.2F);
        }
    }
}
