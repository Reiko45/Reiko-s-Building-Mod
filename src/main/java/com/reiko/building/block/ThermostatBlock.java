package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.climate.ThermostatBlockEntity;
import com.reiko.building.item.FrameTool;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A thermostat on a wall. The two buttons on its right make it warmer and cooler, and its screen goes through what it may do. */
public class ThermostatBlock extends WallMountedBlock implements EntityBlock {
    public static final MapCodec<ThermostatBlock> CODEC = simpleCodec(ThermostatBlock::new);

    /** Its outline, and where the buttons begin, from the left as seen from the room. */
    public static final double LEFT = 3.5;
    public static final double LOW = 5;
    public static final double HIGH = 11;
    public static final double FRONT = 1.2;
    public static final double BUTTONS = 9.6;

    public ThermostatBlock(BlockBehaviour.Properties properties) {
        super(box(LEFT, LOW, 16 - FRONT, 16 - LEFT, HIGH, 16), properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThermostatBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : ModBlockEntities.ticker(type, ModBlockEntities.THERMOSTAT.get(), ThermostatBlockEntity::tick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof FrameTool ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ThermostatBlockEntity thermostat) {
            Vec3 at = FloorFixtureBlock.onFixture(state, pos, hit.getLocation());
            if (player.isSecondaryUseActive()) {
                thermostat.switchUnit();
            } else if (at.x > BUTTONS) {
                thermostat.turn(at.y > (LOW + HIGH) / 2 ? 1 : -1);
            } else {
                thermostat.nextMode();
            }
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.25F, 1.6F);
            player.displayClientMessage(thermostat.report(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
