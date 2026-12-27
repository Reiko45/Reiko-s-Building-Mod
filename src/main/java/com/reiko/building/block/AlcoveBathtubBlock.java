package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.item.FrameTool;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.TubLayer;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A tub built in between walls. Its front and the rim around it can be tiled, one half at a time like a wall. */
public class AlcoveBathtubBlock extends BathtubBlock implements Assembly {
    public static final MapCodec<AlcoveBathtubBlock> CODEC = simpleCodec(AlcoveBathtubBlock::new);
    public static final EnumProperty<TubLayer> TILE = EnumProperty.create("tile", TubLayer.class);

    private static final List<EnumProperty<?>> SURFACES = List.of(TILE);

    public AlcoveBathtubBlock(BlockBehaviour.Properties properties) {
        super(0, 0, 9.6, properties);
        registerDefaultState(defaultBlockState().setValue(TILE, TubLayer.NONE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TILE);
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return TILE;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof TubLayer ? TILE : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof FrameTool ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Only the half with the taps drops the tub, but each half its own tile. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        addLayerDrops(state, drops);
        return drops;
    }
}
