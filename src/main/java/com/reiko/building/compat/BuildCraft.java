package com.reiko.building.compat;

import com.reiko.building.compat.buildcraft.PipesInFrames;
import com.reiko.building.roughin.FrameBlockEntity;
import com.reiko.building.roughin.RoughIn;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * The doorway to BuildCraft Reborn, whose fluid pipes are this mod's plumbing. It may not be installed, so nothing
 * outside compat.buildcraft touches its classes, and that package is only entered from here.
 */
public final class BuildCraft {
    public static final boolean LOADED = ModList.get().isLoaded("buildcraftreborn");

    private BuildCraft() {
    }

    public static BlockEntity newFrame(BlockPos pos, BlockState state) {
        return LOADED ? PipesInFrames.newFrame(pos, state) : new FrameBlockEntity(pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (LOADED) {
            PipesInFrames.registerCapabilities(event);
        }
    }

    @Nullable
    public static <T extends BlockEntity> BlockEntityTicker<T> pipeTicker() {
        return LOADED ? PipesInFrames::tick : null;
    }

    /** Puts the pipe in a player's hand into an open frame, or uses a wrench or an empty hand on the pipe in it. */
    public static InteractionResult usePipeOrWrench(ItemStack stack, BlockState frame, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return LOADED ? PipesInFrames.use(stack, frame, level, pos, player, hit) : InteractionResult.PASS;
    }

    public static void neighborChanged(Level level, BlockPos pos, Block neighbor, BlockPos neighborPos) {
        if (LOADED) {
            PipesInFrames.neighborChanged(level, pos, neighbor, neighborPos);
        }
    }

    public static boolean hasPipe(@Nullable RoughIn frame) {
        return LOADED && PipesInFrames.hasPipe(frame);
    }

    public static List<ItemStack> removePipe(RoughIn frame) {
        return PipesInFrames.removePipe(frame);
    }

    public static Component describePipe(RoughIn frame) {
        return PipesInFrames.describe(frame);
    }
}
