package com.reiko.building.fixture;

import com.reiko.building.block.CabinetBlock;
import com.reiko.building.block.SinkCabinetBlock;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.plumbing.WaterLine;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** What is stored in a cabinet, and the water for the sink on it if it has one. */
public class CabinetBlockEntity extends BaseContainerBlockEntity {
    private static final int SLOTS = 27;

    private final WaterLine line = new WaterLine(this, FluidType.BUCKET_VOLUME);
    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final ContainerOpenersCounter openers = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            swing(level, state, true, SoundEvents.BARREL_OPEN);
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            swing(level, state, false, SoundEvents.BARREL_CLOSE);
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int before, int now) {
        }

        @Override
        protected boolean isOwnContainer(Player player) {
            return player.containerMenu instanceof ChestMenu menu && menu.getContainer() == CabinetBlockEntity.this;
        }
    };

    public CabinetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CABINET.get(), pos, state);
    }

    private void swing(Level level, BlockState state, boolean open, SoundEvent sound) {
        level.setBlockAndUpdate(worldPosition, state.setValue(CabinetBlock.OPEN, open));
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.4F, 1.1F + level.random.nextFloat() * 0.1F);
    }

    // ---------------------------------------------------------------- water

    public WaterLine line() {
        return line;
    }

    /** The supply line comes out of the wall or up through the floor. */
    @Nullable
    public IFluidHandler inletAt(@Nullable Direction side) {
        BlockState state = getBlockState();
        return SinkCabinetBlock.hasSink(state) && (side == Direction.DOWN || side == state.getValue(CabinetBlock.FACING).getOpposite()) ? line.inlet() : null;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CabinetBlockEntity cabinet) {
        if (SinkCabinetBlock.hasSink(state)) {
            Taps.run(state, level, pos, cabinet.line);
        } else {
            level.setBlockAndUpdate(pos, state.setValue(SinkCabinetBlock.RUNNING, false));
        }
    }

    // ---------------------------------------------------------------- storage

    @Override
    public int getContainerSize() {
        return SLOTS;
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
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.threeRows(id, inventory, this);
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

    public void recheckOpen() {
        if (!remove) {
            openers.recheckOpeners(level, worldPosition, getBlockState());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        if (!line.isEmpty()) {
            line.writeToNBT(registries, tag);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        line.readFromNBT(registries, tag);
    }
}
