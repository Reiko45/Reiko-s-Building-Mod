package com.reiko.building.fixture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Holds items behind doors that are open while a player looks inside. */
public abstract class StorageBlockEntity extends BaseContainerBlockEntity {
    private final int slots;
    private NonNullList<ItemStack> items;
    private final ContainerOpenersCounter openers = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            swing(state, true);
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            swing(state, false);
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int before, int now) {
        }

        @Override
        protected boolean isOwnContainer(Player player) {
            return isShownIn(player.containerMenu);
        }
    };

    protected StorageBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        this.slots = slots;
        this.items = NonNullList.withSize(slots, ItemStack.EMPTY);
    }

    // ---------------------------------------------------------------- doors

    protected abstract SoundEvent doorSound(boolean open);

    protected boolean isShownIn(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu chest && chest.getContainer() == this;
    }

    private void swing(BlockState state, boolean open) {
        level.setBlockAndUpdate(worldPosition, state.setValue(BlockStateProperties.OPEN, open));
        level.playSound(null, worldPosition, doorSound(open), SoundSource.BLOCKS, 0.4F, 1.1F + level.random.nextFloat() * 0.1F);
    }

    @Override
    public void startOpen(Player player) {
        if (!remove && !player.isSpectator()) {
            openers.incrementOpeners(player, level, worldPosition, getBlockState());
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (!remove && !player.isSpectator()) {
            openers.decrementOpeners(player, level, worldPosition, getBlockState());
        }
    }

    /** Closes the doors behind a player who left without closing them. */
    public void recheckOpen() {
        if (!remove) {
            openers.recheckOpeners(level, worldPosition, getBlockState());
        }
    }

    // ---------------------------------------------------------------- items

    @Override
    public int getContainerSize() {
        return slots;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(slots, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
    }
}
