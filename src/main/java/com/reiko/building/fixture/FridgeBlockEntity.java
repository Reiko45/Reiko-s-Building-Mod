package com.reiko.building.fixture;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.FridgeBlock;
import com.reiko.building.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;

/** What is in a fridge. The upper half has the shelves behind the doors, the lower one the freezer drawer. */
public class FridgeBlockEntity extends StorageBlockEntity {
    private static final int SHELVES = 4;
    private static final int FREEZER = 2;

    public FridgeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FRIDGE.get(), pos, state, 9 * (FridgeBlock.isUpper(state) ? SHELVES : FREEZER));
    }

    @Override
    protected SoundEvent doorSound(boolean open) {
        return open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE;
    }

    @Override
    protected Component getDefaultName() {
        return FridgeBlock.isUpper(getBlockState()) ? super.getDefaultName() : Component.translatable("container." + BuildingMod.MODID + ".freezer");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return FridgeBlock.isUpper(getBlockState()) ? new ChestMenu(MenuType.GENERIC_9x4, id, inventory, this, SHELVES)
                : new ChestMenu(MenuType.GENERIC_9x2, id, inventory, this, FREEZER);
    }
}
