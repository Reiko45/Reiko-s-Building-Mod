package com.reiko.building.compat.buildcraft;

import buildcraftreborn.api.core.EnumPipePart;
import buildcraftreborn.api.transport.pipe.IItemPipe;
import buildcraftreborn.api.transport.pipe.PipeApi;
import buildcraftreborn.lib.cap.BCCapabilities;
import buildcraftreborn.lib.misc.EntityUtil;
import buildcraftreborn.transport.block.BlockPipeHolder;
import com.reiko.building.BuildingMod;
import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.roughin.RoughIn;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Everything that com.reiko.building.compat.BuildCraft passes on. */
public final class PipesInFrames {
    private PipesInFrames() {
    }

    public static BlockEntity newFrame(BlockPos pos, BlockState state) {
        return new PlumbedFrameBlockEntity(pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (blockEntity instanceof PlumbedFrameBlockEntity frame) {
            frame.tickPipe();
        }
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        BCCapabilities.FORWARDED.forEach(capability -> forward(event, capability));
    }

    private static <T> void forward(RegisterCapabilitiesEvent event, BlockCapability<T, Direction> capability) {
        event.registerBlockEntity(capability, ModBlockEntities.FRAME.get(),
                (blockEntity, side) -> blockEntity instanceof PlumbedFrameBlockEntity frame ? frame.getCapability(capability, side) : null);
    }

    public static InteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(state.getBlock() instanceof CavityFrameBlock block) || !block.isCavityOpen(state)) {
            return InteractionResult.PASS;
        }
        PlumbedFrameBlockEntity frame = level.getBlockEntity(pos) instanceof PlumbedFrameBlockEntity existing ? existing : null;
        boolean hasPipe = hasPipe(frame);
        if (stack.getItem() instanceof IItemPipe item && item.getDefinition().flowType == PipeApi.flowFluids) {
            boolean hasDuct = frame != null && frame.ducting().hasDuct();
            if (hasPipe || hasDuct) {
                if (level.isClientSide) {
                    player.displayClientMessage(Component.translatable("message." + BuildingMod.MODID + (hasPipe ? ".pipe_present" : ".duct_in_the_way")), true);
                }
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide) {
                install((PlumbedFrameBlockEntity) RoughIn.getOrAdd(level, pos, state), stack, player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (hasPipe && (stack.isEmpty() || EntityUtil.isWrench(stack))) {
            Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
            // The studs are in the way of single sides, so a wrench works on the middle and goes through them in turn.
            return frame.getPipe().getBehaviour().onPipeActivate(player, hit, (float) local.x, (float) local.y, (float) local.z, EnumPipePart.CENTER)
                    ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    private static void install(PlumbedFrameBlockEntity frame, ItemStack pipe, Player player) {
        Level level = frame.getLevel();
        BlockPos pos = frame.getBlockPos();
        frame.onPlacedBy(player, pipe);
        frame.changed();
        level.updateNeighborsAt(pos, frame.getBlockState().getBlock());
        level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 1);
        pipe.consume(1, player);
    }

    public static void neighborChanged(Level level, BlockPos pos, Block neighbor, BlockPos neighborPos) {
        if (level.getBlockEntity(pos) instanceof PlumbedFrameBlockEntity frame) {
            frame.onNeighbourBlockChanged(neighbor, neighborPos);
        }
    }

    public static boolean hasPipe(@Nullable RoughIn roughIn) {
        return roughIn instanceof PlumbedFrameBlockEntity frame && frame.getPipe() != null;
    }

    public static List<ItemStack> removePipe(RoughIn roughIn) {
        PlumbedFrameBlockEntity frame = (PlumbedFrameBlockEntity) roughIn;
        NonNullList<ItemStack> salvaged = NonNullList.create();
        BlockPipeHolder.addDrops(frame, salvaged);
        frame.setPipe(null);
        frame.setChanged();
        frame.getLevel().updateNeighborsAt(frame.getBlockPos(), frame.getBlockState().getBlock());
        return salvaged;
    }

    /** For example "Cobblestone Fluid Pipe (Water)". */
    public static Component describe(RoughIn roughIn) {
        PlumbedFrameBlockEntity frame = (PlumbedFrameBlockEntity) roughIn;
        Component pipe = frame.getPipe().createItemStack().getHoverName();
        IFluidHandler middle = frame.getPipe().getCapability(Capabilities.FluidHandler.BLOCK, null);
        FluidStack fluid = middle == null ? FluidStack.EMPTY : middle.getFluidInTank(0);
        return Component.translatable("message." + BuildingMod.MODID + ".pipe", pipe,
                fluid.isEmpty() ? Component.translatable("message." + BuildingMod.MODID + ".pipe_dry") : fluid.getHoverName());
    }
}
