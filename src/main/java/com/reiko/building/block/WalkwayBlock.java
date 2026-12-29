package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.BuildingMod;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;

/** A path of concrete, narrower than a block, with the ground it was dug into on both sides. It curves around corners. */
public class WalkwayBlock extends Block implements Paving {
    /** What is beside the path, and comes back when that is dug up. */
    public enum Ground implements StringRepresentable {
        GRASS(Blocks.GRASS_BLOCK),
        DIRT(Blocks.DIRT),
        SAND(Blocks.SAND),
        RED_SAND(Blocks.RED_SAND),
        GRAVEL(Blocks.GRAVEL);

        private final Block block;

        Ground(Block block) {
            this.block = block;
        }

        public BlockState state() {
            return block.defaultBlockState();
        }

        /** Null for anything else than ground. */
        @Nullable
        public static Ground of(BlockState state) {
            for (Ground ground : values()) {
                if (state.is(ground.block)) {
                    return ground;
                }
            }
            return state.is(Paving.GROUND) ? DIRT : null;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<WalkwayBlock> CODEC = simpleCodec(WalkwayBlock::new);
    public static final EnumProperty<Ground> GROUND = EnumProperty.create("ground", Ground.class);

    public WalkwayBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GROUND, Ground.GRASS));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GROUND);
    }

    @Override
    public boolean isLevel(BlockState state) {
        return true;
    }

    /** Whether the path goes on to the next block: to more paving, or to a house, its steps or its porch. */
    public static boolean leadsTo(BlockGetter level, BlockPos next) {
        BlockState state = level.getBlockState(next);
        if (state.getBlock() instanceof Paving || isBuilding(state) && state.isFaceSturdy(level, next, Direction.UP)) {
            return true;
        }
        BlockState above = level.getBlockState(next.above());
        return above.getBlock() instanceof DrivewaySlopeBlock || above.getBlock() instanceof StairFrameBlock || above.getBlock() instanceof CasedDoorBlock || above.getBlock() instanceof DeckFrameBlock;
    }

    private static boolean isBuilding(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(BuildingMod.MODID);
    }

    /** Only the concrete is broken out. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        playerWillDestroy(level, pos, state, player);
        return level.setBlock(pos, state.getValue(GROUND).state(), level.isClientSide ? Block.UPDATE_ALL_IMMEDIATE : Block.UPDATE_ALL);
    }
}
