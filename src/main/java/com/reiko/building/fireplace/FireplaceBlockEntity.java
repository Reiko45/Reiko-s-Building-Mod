package com.reiko.building.fireplace;

import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.layer.ChimneyCap;
import com.reiko.building.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The logs in a fireplace. Each burns for a whole day, or forever over a block on which any fire does. */
public class FireplaceBlockEntity extends BlockEntity {
    public static final int LOGS = 4;
    public static final int BURN_TIME = 24000;
    /** How often the smoke looks for its way out, in ticks. */
    private static final int SEARCH = 40;

    private final NonNullList<ItemStack> logs = NonNullList.withSize(LOGS, ItemStack.EMPTY);
    /** How long one of the logs still burns, or 0 if all are whole. */
    private int left;
    /** The blocks that the logs come from, for drawing them. It is replaced and never changed, as it is read from other threads. */
    private volatile List<BlockState> shown = List.of();
    @Nullable
    private BlockPos outlet;
    private int searched;

    public FireplaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FIREPLACE.get(), pos, state);
    }

    // ---------------------------------------------------------------- logs

    public List<BlockState> shownLogs() {
        return shown;
    }

    public boolean hasLogs() {
        return !logs.getFirst().isEmpty();
    }

    public boolean hasRoom() {
        return logs.getLast().isEmpty();
    }

    public void add(ItemStack log) {
        for (int i = 0; i < LOGS; i++) {
            if (logs.get(i).isEmpty()) {
                logs.set(i, log);
                break;
            }
        }
        changed();
    }

    /** Takes out a log. The last one falls to ashes if it has burnt for a while. */
    public ItemStack take() {
        ItemStack log = removeLast();
        if (left > 0 && !hasLogs()) {
            left = 0;
            log = ItemStack.EMPTY;
        }
        changed();
        return log;
    }

    private ItemStack removeLast() {
        for (int i = LOGS - 1; i >= 0; i--) {
            if (!logs.get(i).isEmpty()) {
                return logs.set(i, ItemStack.EMPTY);
            }
        }
        return ItemStack.EMPTY;
    }

    public void dropLogs() {
        if (left > 0) {
            removeLast();
        }
        if (level != null) {
            Containers.dropContents(level, worldPosition, logs);
        }
    }

    private void changed() {
        updateShown();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void updateShown() {
        List<BlockState> blocks = new ArrayList<>(LOGS);
        for (ItemStack log : logs) {
            if (log.getItem() instanceof BlockItem item) {
                blocks.add(item.getBlock().defaultBlockState());
            }
        }
        shown = List.copyOf(blocks);
    }

    // ---------------------------------------------------------------- burning

    public static void burn(Level level, BlockPos pos, BlockState state, FireplaceBlockEntity fireplace) {
        if (level.getBlockState(pos.below()).is(level.dimensionType().infiniburn())) {
            return;
        }
        if (fireplace.left == 0) {
            fireplace.left = BURN_TIME;
        }
        if (--fireplace.left > 0) {
            // It is only saved now and then, which costs at most a second of the log.
            if (fireplace.left % 20 == 0) {
                level.blockEntityChanged(pos);
            }
            return;
        }
        fireplace.removeLast();
        fireplace.changed();
        if (!fireplace.hasLogs()) {
            level.setBlockAndUpdate(pos, state.setValue(FireplaceBlock.LIT, false));
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 0.8F);
        }
    }

    /** Smoke comes out at the top of the chimney, or into the room if it finds no way out. */
    public static void smoke(Level level, BlockPos pos, BlockState state, FireplaceBlockEntity fireplace) {
        if (fireplace.searched-- <= 0) {
            fireplace.searched = SEARCH;
            fireplace.outlet = Flue.outlet(level, pos, FireplaceBlock.row(level, pos, state));
        }
        RandomSource random = level.random;
        BlockPos outlet = fireplace.outlet;
        if (outlet == null) {
            if (random.nextFloat() < 0.35F) {
                Vec3 at = FloorFixtureBlock.inWorld(state, pos, 3 + 10 * random.nextDouble(), FireplaceBlock.OPENING - 1, 16.5);
                level.addParticle(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 0, 0.02, 0);
            }
            return;
        }
        if (random.nextFloat() < 0.16F) {
            BlockState top = level.getBlockState(outlet);
            // A lid makes the smoke come out all around it.
            boolean lid = top.getBlock() instanceof ChimneyBlock && ChimneyBlock.hasCap(top) && top.getValue(ChimneyBlock.CAP) != ChimneyCap.CLAY_CHIMNEY_POT;
            double spread = lid ? 0.35 : 0.1;
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, outlet.getX() + 0.5 + spread * (2 * random.nextDouble() - 1), outlet.getY() + (lid ? 0.9 : 1),
                    outlet.getZ() + 0.5 + spread * (2 * random.nextDouble() - 1), 0, 0.07, 0);
        }
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, logs, registries);
        tag.putInt("left", left);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logs.clear();
        ContainerHelper.loadAllItems(tag, logs, registries);
        left = tag.getInt("left");
        updateShown();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The logs are part of the block's model, so it has to be drawn again. */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }
}
