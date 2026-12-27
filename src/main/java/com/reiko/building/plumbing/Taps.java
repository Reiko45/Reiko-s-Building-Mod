package com.reiko.building.plumbing;

import com.reiko.building.BuildingMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** What all faucets have in common. */
public final class Taps {
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    /** Per tick. Even the slowest pipe carries twice that. */
    public static final int FLOW = 5;
    private static final int BOTTLE = 250;

    private Taps() {
    }

    /** Opens or closes a tap. It stays closed without water. */
    public static void turn(BlockState state, Level level, BlockPos pos, Player player, WaterLine line) {
        boolean run = !state.getValue(RUNNING);
        if (run && line.getFluidAmount() < FLOW) {
            tell(player, "no_water");
        } else {
            level.setBlockAndUpdate(pos, state.setValue(RUNNING, run));
        }
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 0.8F);
    }

    /** One tick of a tap, which closes when its line runs dry. Returns whether water came out. */
    public static boolean run(BlockState state, Level level, BlockPos pos, WaterLine line) {
        if (!state.getValue(RUNNING)) {
            return false;
        }
        boolean flows = line.use(FLOW);
        if (!flows) {
            level.setBlockAndUpdate(pos, state.setValue(RUNNING, false));
        }
        return flows;
    }

    public static boolean canFill(ItemStack stack) {
        return stack.is(Items.GLASS_BOTTLE) || FluidUtil.getFluidHandler(stack.copyWithCount(1)).isPresent();
    }

    /** Fills a bottle or anything that takes a bucket of water. */
    public static ItemInteractionResult fill(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand, IFluidHandler water) {
        if (!level.isClientSide) {
            boolean filled = stack.is(Items.GLASS_BOTTLE) ? fillBottle(stack, level, pos, player, hand, water) : FluidUtil.interactWithFluidHandler(player, hand, water);
            if (!filled) {
                tell(player, "not_enough_water");
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean fillBottle(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand, IFluidHandler water) {
        if (water.drain(BOTTLE, IFluidHandler.FluidAction.SIMULATE).getAmount() < BOTTLE) {
            return false;
        }
        water.drain(BOTTLE, IFluidHandler.FluidAction.EXECUTE);
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, PotionContents.createItemStack(Items.POTION, Potions.WATER)));
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
        return true;
    }

    public static void tell(Player player, String message) {
        player.displayClientMessage(Component.translatable("message." + BuildingMod.MODID + "." + message), true);
    }

    /** Splashes where the water of a faucet on a wall lands, and the sound of it. */
    public static void showRunning(Level level, BlockPos pos, Vec3 landing) {
        if (level.random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SPLASH, landing.x, landing.y, landing.z, 0, 0, 0);
        }
        playRunning(level, pos);
    }

    /** Only the sound. In a small basin, splashes would jump right over the faucet. */
    public static void playRunning(Level level, BlockPos pos) {
        if (level.getGameTime() % 24 == 0) {
            level.playLocalSound(pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.2F, 1.6F, false);
        }
    }
}
