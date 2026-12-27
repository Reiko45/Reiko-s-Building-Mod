package com.reiko.building.fixture;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Holds items that can be seen in it. Players nearby only hear about them when something looks different. */
public abstract class ShownStorageBlockEntity extends StorageBlockEntity {
    /** What players nearby were last shown of it. */
    private List<ItemStack> shown = List.of();
    private int shownState;

    protected ShownStorageBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state, slots);
    }

    /** The items that can be seen, always in the same order. How many there are of each does not show. */
    protected abstract List<ItemStack> shownItems();

    /** Anything else that can be seen, as a number. */
    protected abstract int shownState();

    @Override
    public void setChanged() {
        super.setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        List<ItemStack> now = shownItems().stream().map(ItemStack::copy).toList();
        boolean same = shownState() == shownState && shown.size() == now.size()
                && IntStream.range(0, now.size()).allMatch(i -> ItemStack.isSameItemSameComponents(shown.get(i), now.get(i)));
        if (!same) {
            shown = now;
            shownState = shownState();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
